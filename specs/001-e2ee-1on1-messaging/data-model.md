# Data Model: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-21
**Source**: spec.md §Key Entities + research.md decisions R-001 through R-011

---

## Overview

The data model is split into two storage domains:

| Storage | Entities stored | Who owns it |
|---|---|---|
| **MongoDB** (server-side) | User (public keys only), PrekeyBundle, DeliveryQueueEntry | Relay server |
| **Client-side** (IndexedDB) | ConversationSession, RatchetState, ProcessedSequenceSet, LocalMessage | Device only |
| **In-transit only** (STOMP frame) | EncryptedMessagePayload, ReceiptSignal | Never persisted on server |

> **Zero-Knowledge rule**: MongoDB NEVER stores plaintext content, sender/receiver identity in linkable form, or any derived message content.

---

## MongoDB Collections

### 1. `users`

Stores the public cryptographic identity and prekey bundle for each registered user.
Private keys are **never** stored here — they live only on the user's device.

```
Collection: users
```

| Field | Type | Description |
|---|---|---|
| `_id` | ObjectId | MongoDB internal identifier |
| `userId` | String (UUID) | Stable, opaque user identifier. Used as routing key. |
| `identityPublicKey` | Binary (Base64) | Long-term identity public key (Curve25519). Published once at registration. |
| `signedPrekey` | Object | See `SignedPrekey` sub-document below |
| `signedPrekeySignature` | Binary (Base64) | Ed25519 signature over `signedPrekey` by `identityPublicKey`. Verified by session initiator. |
| `oneTimePrekeys` | Array\<OTPKey\> | Pool of one-time Curve25519 public keys. Each consumed once. |
| `prekeyPoolSize` | Integer | Cached count of remaining one-time prekeys. Used to trigger PREKEYS_LOW. |
| `createdAt` | DateTime | Account creation timestamp |
| `updatedAt` | DateTime | Last key bundle update timestamp |

**Sub-document: `SignedPrekey`**

| Field | Type | Description |
|---|---|---|
| `id` | Integer | Monotonically increasing signed prekey ID |
| `publicKey` | Binary (Base64) | Curve25519 public key |
| `createdAt` | DateTime | Rotation timestamp (rotated periodically, e.g. weekly) |

**Sub-document: `OTPKey`**

| Field | Type | Description |
|---|---|---|
| `id` | Integer | One-time prekey ID (unique per user) |
| `publicKey` | Binary (Base64) | Curve25519 public key. Deleted server-side after first consumption. |

**Indexes**:
```
{ userId: 1 }  — unique, sparse
{ "oneTimePrekeys.id": 1 }  — for efficient pop of a single OTP key
```

**State transitions**:
```
OTPKey lifecycle:
  AVAILABLE  →(session init fetch)→  CONSUMED (deleted from array)

prekeyPoolSize:
  N  →(each session init)→  N-1
  N-1 == 0  →  triggers PREKEYS_LOW signal to client
  0  →(client upload batch)→  100 (or configured batch size)
```

---

### 2. `delivery_queue`

Stores encrypted message payloads awaiting pickup by an offline recipient.
The server cannot read the payload — it is opaque binary.

```
Collection: delivery_queue
TTL Index: { enqueuedAt: 1 }, expireAfterSeconds: 604800  (7 days)
```

| Field | Type | Description |
|---|---|---|
| `_id` | ObjectId | MongoDB internal identifier |
| `entryId` | String (UUID) | Globally unique delivery queue entry identifier |
| `recipientId` | String (UUID) | Opaque user identifier of the offline recipient (routing only) |
| `senderId` | String (UUID) | Opaque user identifier of the sender (routing only, not linked to content) |
| `encryptedPayload` | Binary | The complete serialised `EncryptedMessagePayload` (ciphertext + envelope). Never readable by server. |
| `payloadSize` | Integer | Byte size of `encryptedPayload`. Used for queue depth metrics only. |
| `enqueuedAt` | DateTime | Timestamp of enqueue. **Used by TTL index** — document auto-deleted 7 days after this. |

**Indexes**:
```
{ recipientId: 1, enqueuedAt: 1 }  — for ordered flush on reconnect
{ enqueuedAt: 1 }  — TTL index (expireAfterSeconds: 604800)
```

**Notes**:
- Entries are deleted immediately upon confirmed delivery (not waiting for TTL).
- If Bob has been offline > 7 days, his entries are already gone; the server sends a `SESSION_EXPIRED` signal.
- `senderId` and `recipientId` are opaque UUIDs — they are routing handles, not linked to plaintext identity (FR-008).

---

## Client-Side Entities (IndexedDB, device-only)

These entities NEVER leave the device. They represent the cryptographic state of a conversation.

---

### 3. `ConversationSession` (IndexedDB)

The live cryptographic session between the local user and one other participant.

| Field | Type | Description |
|---|---|---|
| `sessionId` | String (UUID) | Unique identifier for this session instance |
| `localUserId` | String (UUID) | The device owner's user ID |
| `remoteUserId` | String (UUID) | The other participant's user ID |
| `safetyNumber` | String | 60-digit grouped fingerprint (SHA-512 of both identity public keys). Displayed for verification. |
| `safetyNumberConfirmedAt` | DateTime \| null | Timestamp of explicit confirmation. null = not yet confirmed → input blocked. |
| `ratchetState` | Binary (serialised) | Full Double Ratchet state (root key, chain keys, message keys). Stored encrypted by device key. |
| `lastSequenceNumberSeen` | Long | Highest sequence number received so far. Used for gap detection. |
| `establishedAt` | DateTime | When X3DH key agreement completed |
| `status` | Enum | `PENDING_VERIFICATION` \| `ACTIVE` \| `DESYNCED` \| `RECOVERING` |

**Status transitions**:
```
X3DH completes
  → PENDING_VERIFICATION (input blocked, safety number shown)

User confirms safety number
  → ACTIVE (input enabled)

Decrypt failure detected
  → DESYNCED (input blocked, placeholder shown, resync triggered)

New X3DH completes after resync
  → PENDING_VERIFICATION (safety number shown again — key changed)
```

---

### 4. `ProcessedSequenceSet` (IndexedDB)

Tracks sequence numbers that have already been processed to enable client-side de-duplication (FR-014).

| Field | Type | Description |
|---|---|---|
| `conversationKey` | String | Composite key: `localUserId:remoteUserId` |
| `processedSequences` | Set\<Long\> | Set of sequence numbers already processed. Checked before decryption. |
| `highWaterMark` | Long | Highest contiguous sequence number seen. Sequences below this can be pruned from set. |

---

### 5. `LocalMessage` (IndexedDB)

The decrypted message record stored locally on the device after successful decryption.
This entity is **never sent to the server** in plaintext.

| Field | Type | Description |
|---|---|---|
| `messageId` | String (UUID) | Matches `payloadId` from `EncryptedMessagePayload` for receipt correlation |
| `conversationKey` | String | `localUserId:remoteUserId` |
| `direction` | Enum | `SENT` \| `RECEIVED` |
| `plaintextContent` | String | Decrypted UTF-8 text (max 5 000 chars) |
| `sequenceNumber` | Long | Sequence number of the original payload |
| `sentAt` | DateTime | Sender's timestamp (from payload) |
| `receivedAt` | DateTime | When this device received and decrypted the payload |
| `deliveryStatus` | Enum | `SENDING` \| `SENT` \| `DELIVERED` \| `READ` |
| `isDeletedLocally` | Boolean | true = soft-deleted from local UI only (no server effect — per spec Assumption) |

---

## In-Transit Structures (STOMP Frame Payloads)

These structures exist only within STOMP frames in flight. They are **never persisted on the server** in this form.

---

### 6. `EncryptedMessagePayload` (STOMP frame body)

The unit of data transmitted through the relay server. Server sees only opaque bytes.

| Field | Type | Description |
|---|---|---|
| `payloadId` | String (UUID) | Globally unique payload identifier (used for receipt signals + dedup) |
| `senderIdOpaque` | String (UUID) | Routing handle — opaque, no link to content |
| `recipientIdOpaque` | String (UUID) | Routing handle — opaque |
| `ciphertext` | Binary (Base64) | AES-256-GCM encrypted message content |
| `nonce` | Binary (Base64) | 12-byte AES-GCM nonce (unique per message — never reused) |
| `ratchetPublicKey` | Binary (Base64) | Sender's current DH Ratchet public key (for recipient to advance ratchet) |
| `sequenceNumber` | Long | Monotonically increasing per-conversation sequence number (for ordering + dedup FR-014) |
| `timestamp` | DateTime | Sender-side timestamp of encryption (informational; client clock, not trusted) |
| `protocolVersion` | String | e.g. `"1.0"` — for future cross-version handling |

---

### 7. `ReceiptSignal` (STOMP frame body)

A lightweight acknowledgement. Contains **no** reference to message content (FR-012).

| Field | Type | Description |
|---|---|---|
| `payloadId` | String (UUID) | References the `EncryptedMessagePayload.payloadId` this receipt is for |
| `type` | Enum | `DELIVERED` \| `READ` |
| `timestamp` | DateTime | When the event occurred on the recipient's device |

---

## Entity Relationship Overview

```
[MongoDB: users]
  userId (PK)
  identityPublicKey
  signedPrekey
  oneTimePrekeys[]  →(consumed 1-per-session-init)→  [MongoDB: delivery_queue]
                                                           recipientId (FK→userId)
                                                           senderId (FK→userId)
                                                           encryptedPayload (opaque)
                                                           enqueuedAt (TTL)

[Client IndexedDB: ConversationSession]
  localUserId + remoteUserId (composite PK)
  ratchetState (encrypted)
  safetyNumber
  status

  ↓ on each received payload
[Client IndexedDB: ProcessedSequenceSet]
  conversationKey → processedSequences (Set<Long>)

  ↓ on successful decrypt
[Client IndexedDB: LocalMessage]
  messageId (= payloadId)
  plaintextContent
  deliveryStatus
```

---

## Validation Rules

| Rule | Entity | Constraint |
|---|---|---|
| Identity key immutability | `users.identityPublicKey` | Once set at registration, can only change via explicit re-registration (triggers safety number change flow) |
| Signed prekey rotation | `users.signedPrekey` | Must be rotated periodically; signature must verify against `identityPublicKey` before session initiation |
| OTP key uniqueness | `users.oneTimePrekeys[].id` | Unique per user; consumed and deleted atomically (compare-and-delete) |
| Payload size limit | `EncryptedMessagePayload.ciphertext` | Client MUST reject plaintext > 5 000 UTF-8 chars before encryption |
| Sequence number monotonicity | `EncryptedMessagePayload.sequenceNumber` | Strictly increasing per conversation; gaps allowed (out-of-order), reuse forbidden |
| Nonce uniqueness | `EncryptedMessagePayload.nonce` | Must be cryptographically random and unique per message (AES-GCM requirement) |
| Safety number confirmation | `ConversationSession.safetyNumberConfirmedAt` | Message input MUST remain blocked while null |
| Local-only delete | `LocalMessage.isDeletedLocally` | Server state is unaffected; only UI rendering changes |
