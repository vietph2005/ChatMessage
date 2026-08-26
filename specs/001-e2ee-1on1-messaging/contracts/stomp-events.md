# STOMP Events Contract: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-26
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
  |—— SUBSCRIBE /topic/typing.{userId} ———> |
  |—— SUBSCRIBE /topic/unsend.{userId} ———> |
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
| Client → Server | `/app/chat.typing` | Send typing indicator state |
| Server → Client | `/topic/typing.{userId}` | Receive peer typing indicator state |
| Client → Server | `/app/message.unsend` | Unsend a message for everyone |
| Server → Client | `/topic/unsend.{userId}` | Receive message unsend signal |
| Server → Client | `/topic/prekeys.low.{userId}` | One-time prekey pool is exhausted |
| Client → Server | `/app/session.resync` | Request key re-synchronisation after decrypt failure |
| Server → Client | `/topic/session.resync.{userId}` | Notify peer that a resync has been requested |
| Server → Client | `/topic/session.expired.{userId}` | Queued messages have expired (7-day TTL hit) |

---

## Event Definitions

---

### `message.send` — Client → Server

**Destination**: `/app/message.send`

```json
{
  "payloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "recipientId": "bob-user-uuid",
  "ciphertext": "<base64-aes-gcm-ciphertext>",
  "nonce": "<base64-12-byte-nonce>",
  "ratchetPublicKey": "<base64-curve25519-ratchet-public-key>",
  "sequenceNumber": 42,
  "timestamp": "2026-08-26T15:30:00.123Z",
  "protocolVersion": "1.0"
}
```

---

### `messages.{userId}` — Server → Client

**Destination**: `/topic/messages.{userId}`

```json
{
  "payloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "senderId": "alice-user-uuid",
  "ciphertext": "<base64>",
  "nonce": "<base64>",
  "ratchetPublicKey": "<base64>",
  "sequenceNumber": 42,
  "timestamp": "2026-08-26T15:30:00.123Z",
  "protocolVersion": "1.0"
}
```

**Client behaviour on receipt**:
1. Check `sequenceNumber` against `ProcessedSequenceSet` — if duplicate, discard silently (FR-014).
2. Advance Double Ratchet state using `ratchetPublicKey`.
3. Decrypt `ciphertext` using derived message key and `nonce`.
4. On success: persist decrypted record to IndexedDB (`LocalMessage`), render message bubble, play receive chime, send `READ` receipt.
5. On decrypt failure: display `"This message could not be decrypted"` placeholder, trigger `session.resync` (FR-009).

---

### `receipts.{userId}` — Server → Client

**Destination**: `/topic/receipts.{userId}`

```json
{
  "payloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "type": "DELIVERED",
  "timestamp": "2026-08-26T15:30:00.456Z"
}
```

---

### `chat.typing` — Client → Server

**Destination**: `/app/chat.typing`

```json
{
  "recipientId": "bob-user-uuid",
  "isTyping": true,
  "timestamp": "2026-08-26T15:30:00Z"
}
```

**Server behaviour**: Forwards to `/topic/typing.{recipientId}`.

---

### `typing.{userId}` — Server → Client

**Destination**: `/topic/typing.{userId}`

```json
{
  "senderId": "alice-user-uuid",
  "isTyping": true,
  "timestamp": "2026-08-26T15:30:00Z"
}
```

**Client behaviour**: Displays 3-dot animation bubble in active conversation with Alice. Auto-dismisses after 3 seconds of inactivity or when a message arrives.

---

### `message.unsend` — Client → Server

**Destination**: `/app/message.unsend`

```json
{
  "messageId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "recipientId": "bob-user-uuid",
  "timestamp": "2026-08-26T15:30:00Z"
}
```

**Server behaviour**:
1. Evicts `messageId` from `delivery_queue` if present.
2. Forwards unsend signal to `/topic/unsend.{recipientId}`.

---

### `unsend.{userId}` — Server → Client

**Destination**: `/topic/unsend.{userId}`

```json
{
  "messageId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "senderId": "alice-user-uuid",
  "timestamp": "2026-08-26T15:30:00Z"
}
```

**Client behaviour**: Updates local IndexedDB `LocalMessage.status = UNSENT`, renders "Tin nhắn đã được thu hồi".

---

### `prekeys.low.{userId}` — Server → Client

**Destination**: `/topic/prekeys.low.{userId}`

```json
{
  "event": "PREKEYS_LOW",
  "currentPoolSize": 0,
  "recommendedBatchSize": 100,
  "timestamp": "2026-08-26T15:30:00Z"
}
```

---

### `session.resync` & `session.resync.{userId}`

**Destination**: `/app/session.resync` → `/topic/session.resync.{userId}`

```json
{
  "requesterId": "bob-user-uuid",
  "targetUserId": "alice-user-uuid",
  "failedPayloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "timestamp": "2026-08-26T15:30:00Z"
}
```

**Client behaviour** (Alice's client):
1. Fetches Bob's new prekey bundle via `GET /api/v1/prekeys/{bobId}`.
2. Automatically performs new X3DH key agreement → resets session to `ACTIVE`.
3. Sends fresh reset signal message.

---

### `session.expired.{userId}` — Server → Client

**Destination**: `/topic/session.expired.{userId}`

```json
{
  "event": "SESSION_EXPIRED",
  "expiredCount": 5,
  "oldestExpiredAt": "2026-08-19T10:00:00Z",
  "timestamp": "2026-08-26T15:30:00Z"
}
```
