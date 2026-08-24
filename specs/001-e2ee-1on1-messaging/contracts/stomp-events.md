# STOMP Events Contract: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-21
**Transport**: WebSocket + STOMP (SockJS fallback enabled)
**Endpoint**: `ws://{host}/ws` (or `wss://` in production)
**Auth**: STOMP CONNECT frame must include `Authorization: Bearer <token>` in headers.

---

## Connection Lifecycle

```
Client                                    Server
  |                                          |
  |—— WebSocket Upgrade ——————————————————> |
  |<—— 101 Switching Protocols ——————————— |
  |                                          |
  |—— STOMP CONNECT ——————————————————————> |
  |   (Authorization: Bearer <token>)        |
  |<—— STOMP CONNECTED ———————————————————— |
  |                                          |
  |—— SUBSCRIBE /topic/messages.{userId} —> |
  |—— SUBSCRIBE /topic/receipts.{userId} —> |
  |—— SUBSCRIBE /topic/prekeys.low.{userId}>|
  |—— SUBSCRIBE /topic/session.resync.{uid}>|
  |                                          |
  |     [ messaging flows below ]            |
  |                                          |
  |<—— WebSocket Close / Error ———————————— |
  |—— Exponential back-off reconnect ——————>|
```

---

## Destinations Reference

| Direction | Destination | Description |
|---|---|---|
| Client → Server | `/app/message.send` | Send an encrypted message payload |
| Server → Client | `/topic/messages.{userId}` | Receive incoming encrypted messages |
| Server → Client | `/topic/receipts.{userId}` | Receive delivery/read receipts |
| Server → Client | `/topic/prekeys.low.{userId}` | One-time prekey pool is exhausted |
| Client → Server | `/app/session.resync` | Request key re-synchronisation after decrypt failure |
| Server → Client | `/topic/session.resync.{userId}` | Notify peer that a resync has been requested |
| Server → Client | `/topic/session.expired.{userId}` | Queued messages have expired (7-day TTL hit) |

---

## Event Definitions

---

### `message.send` — Client → Server

**Destination**: `/app/message.send`

**Purpose**: Send an end-to-end encrypted message payload. The server routes it to the recipient — if online via STOMP push, if offline via delivery queue.

**Frame**:
```
SEND
destination:/app/message.send
content-type:application/json

{
  "payloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "recipientId": "bob-user-uuid",
  "ciphertext": "<base64-aes-gcm-ciphertext>",
  "nonce": "<base64-12-byte-nonce>",
  "ratchetPublicKey": "<base64-curve25519-ratchet-public-key>",
  "sequenceNumber": 42,
  "timestamp": "2026-08-21T15:30:00.123Z",
  "protocolVersion": "1.0"
}
```

| Field | Type | Constraint |
|---|---|---|
| `payloadId` | UUID | Globally unique; used for de-duplication and receipts |
| `recipientId` | UUID | Opaque routing handle of recipient |
| `ciphertext` | String (Base64) | AES-256-GCM ciphertext of plaintext message |
| `nonce` | String (Base64) | 12-byte random nonce; unique per message |
| `ratchetPublicKey` | String (Base64) | Current DH Ratchet public key for recipient's ratchet advancement |
| `sequenceNumber` | Long | Monotonically increasing per conversation, starting at 1 |
| `timestamp` | ISO-8601 | Sender-side timestamp |
| `protocolVersion` | String | Must be `"1.0"` for this version |

**Server behaviour**:
1. Validates JWT, extracts `senderId`.
2. Validates payload structure and `protocolVersion`.
3. If recipient is online (active STOMP session): pushes to `/topic/messages.{recipientId}`.
4. If recipient is offline: writes to `delivery_queue` collection. Fires silent push notification.
5. Publishes delivery ACK to `/topic/receipts.{senderId}` with `type: DELIVERED` once relay confirmed.

**Server-side ERROR response** (published to `/topic/errors.{senderId}`):

```json
{
  "payloadId": "...",
  "errorCode": "RECIPIENT_NOT_FOUND",
  "message": "No user with the given recipientId"
}
```

| errorCode | Condition |
|---|---|
| `RECIPIENT_NOT_FOUND` | `recipientId` does not exist |
| `PAYLOAD_TOO_LARGE` | Serialised payload exceeds server-side size limit |
| `INVALID_PROTOCOL_VERSION` | `protocolVersion` is not supported |
| `RATE_LIMITED` | Sender is sending too fast (circuit-breaker) |

---

### `messages.{userId}` — Server → Client

**Destination**: `/topic/messages.{userId}`

**Purpose**: Deliver an incoming encrypted message payload to the subscriber.
This is the same payload body as sent via `/app/message.send`, forwarded by the relay.

**Frame body** (identical to `message.send` payload):
```json
{
  "payloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "senderId": "alice-user-uuid",
  "ciphertext": "<base64>",
  "nonce": "<base64>",
  "ratchetPublicKey": "<base64>",
  "sequenceNumber": 42,
  "timestamp": "2026-08-21T15:30:00.123Z",
  "protocolVersion": "1.0"
}
```

**Client behaviour on receipt**:
1. Check `sequenceNumber` against `ProcessedSequenceSet` — if duplicate, **discard silently** (FR-014).
2. Advance Double Ratchet state using `ratchetPublicKey`.
3. Decrypt `ciphertext` using derived message key and `nonce`.
4. On success: render message, add `sequenceNumber` to `ProcessedSequenceSet`, send `READ` receipt.
5. On decrypt failure: display `"This message could not be decrypted"` placeholder, trigger `session.resync` (FR-009).

---

### `receipts.{userId}` — Server → Client

**Destination**: `/topic/receipts.{userId}`

**Purpose**: Deliver delivery and read receipt signals. Contains **no** message content (FR-012).

**Frame body**:
```json
{
  "payloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "type": "DELIVERED",
  "timestamp": "2026-08-21T15:30:00.456Z"
}
```

| Field | Type | Values |
|---|---|---|
| `payloadId` | UUID | Identifies the original message payload |
| `type` | Enum | `DELIVERED` — payload reached recipient's device; `READ` — recipient opened the conversation |
| `timestamp` | ISO-8601 | When the event occurred on the recipient's device |

**Timing expectation**: `DELIVERED` receipt arrives within 200 ms under normal network conditions (SC-001).

---

### `prekeys.low.{userId}` — Server → Client

**Destination**: `/topic/prekeys.low.{userId}`

**Purpose**: Notify the client that its OTP pool is exhausted and a new batch must be uploaded.

**Frame body**:
```json
{
  "event": "PREKEYS_LOW",
  "currentPoolSize": 0,
  "recommendedBatchSize": 100,
  "timestamp": "2026-08-21T15:30:00Z"
}
```

**Client behaviour on receipt**:
1. Generate `recommendedBatchSize` new Curve25519 OTP key pairs (in Web Worker).
2. Upload via `POST /api/v1/prekeys`.
3. Target: complete within 30 seconds of receiving this event (SC-008).

---

### `session.resync` — Client → Server

**Destination**: `/app/session.resync`

**Purpose**: Notify the server (and ultimately Alice) that Bob cannot decrypt a message and needs a session reset.

**Frame body**:
```json
{
  "requesterId": "bob-user-uuid",
  "targetUserId": "alice-user-uuid",
  "failedPayloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "timestamp": "2026-08-21T15:30:00Z"
}
```

**Server behaviour**: Forwards the event to `/topic/session.resync.{targetUserId}` (Alice's channel).

---

### `session.resync.{userId}` — Server → Client

**Destination**: `/topic/session.resync.{userId}`

**Purpose**: Notify Alice that Bob has requested a session reset (FR-009).

**Frame body**:
```json
{
  "requesterId": "bob-user-uuid",
  "failedPayloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "timestamp": "2026-08-21T15:30:00Z"
}
```

**Client behaviour on receipt** (Alice's client):
1. Fetch Bob's new prekey bundle via `GET /api/v1/prekeys/{bobId}`.
2. Perform new X3DH key agreement → new `ConversationSession`.
3. Set session `status = PENDING_VERIFICATION` → safety number screen shown.
4. After Alice confirms new safety number → `status = ACTIVE` → send fresh "session reset" signal message.

---

### `session.expired.{userId}` — Server → Client

**Destination**: `/topic/session.expired.{userId}`

**Purpose**: Inform Bob that some queued messages have been permanently purged because the 7-day TTL expired (FR-004).

**Frame body**:
```json
{
  "event": "SESSION_EXPIRED",
  "expiredCount": 5,
  "oldestExpiredAt": "2026-08-14T10:00:00Z",
  "timestamp": "2026-08-21T15:30:00Z"
}
```

> `expiredCount` is the number of purged entries. No content, sender IDs, or sequence numbers of expired messages are included (Zero-Knowledge).

**Client behaviour**: Display non-blocking notice: `"Some messages sent while you were offline have expired and could not be delivered."`

---

## STOMP Error Frame

For protocol-level errors (auth failure, malformed frame), the server sends a STOMP ERROR frame and closes the WebSocket:

```
ERROR
message:Authentication failed
content-type:application/json

{
  "errorCode": "AUTH_FAILED",
  "message": "JWT token is expired or invalid",
  "traceId": "abc-123"
}
```
