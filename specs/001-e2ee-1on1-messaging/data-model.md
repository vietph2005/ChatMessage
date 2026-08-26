# Data Model: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-26
**Source**: spec.md §Key Entities + research.md decisions R-001 through R-012

---

## Overview

The data model is split into two storage domains:

| Storage | Entities stored | Who owns it |
|---|---|---|
| **MongoDB** (server-side) | User (public keys only), PrekeyBundle, DeliveryQueueEntry | Relay server |
| **Client-side** (IndexedDB) | ConversationSession, RatchetState, ProcessedSequenceSet, LocalMessage | Device only |
| **In-transit only** (STOMP frame) | EncryptedMessagePayload, ReceiptSignal, UnsendSignal, TypingSignal | Never persisted on server in plaintext |

> **Zero-Knowledge rule**: MongoDB NEVER stores plaintext content, private keys, or linkable user messages.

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

---

## Client-Side Entities (IndexedDB, device-only)

These entities NEVER leave the device. They represent the cryptographic state and decrypted chat history.

---

### 3. `ConversationSession` (IndexedDB)

The live cryptographic session between the local user and one other participant.

| Field | Type | Description |
|---|---|---|
| `sessionId` | String (UUID) | Unique identifier for this session instance |
| `localUserId` | String (UUID) | The device owner's user ID |
| `remoteUserId` | String (UUID) | The other participant's user ID |
| `ratchetState` | Binary (serialised) | Full Double Ratchet state (root key, chain keys, message keys). Stored encrypted by device key. |
| `lastSequenceNumberSeen` | Long | Highest sequence number received so far. Used for gap detection. |
| `establishedAt` | DateTime | When X3DH key agreement completed |
| `status` | Enum | `ACTIVE` \| `DESYNCED` \| `RECOVERING` |

**Status transitions**:
```
X3DH completes
  → ACTIVE (ready for immediate messaging)

Decrypt failure detected
  → DESYNCED (placeholder shown, resync triggered)

New X3DH completes after resync
  → ACTIVE
```

---

### 4. `ProcessedSequenceSet` (IndexedDB)

Tracks sequence numbers that have already been processed to enable client-side de-duplication (FR-014).

| Field | Type | Description |
|---|---|---|
| `conversationKey` | String | Composite key: `localUserId:remoteUserId` |
| `processedSequences` | Set\<Long\> | Set of sequence numbers already processed. Checked before decryption. |
| `highWaterMark` | Long | Highest contiguous sequence number seen. |

---

### 5. `LocalMessage` (IndexedDB)

The decrypted message record stored locally on the device. Enables persistent history across refreshes without contacting server for plaintext (FR-015, SC-010).

| Field | Type | Description |
|---|---|---|
| `messageId` | String (UUID) | Matches `payloadId` from `EncryptedMessagePayload` |
| `conversationKey` | String | `localUserId:remoteUserId` |
| `direction` | Enum | `SENT` \| `RECEIVED` |
| `plaintextContent` | String | Decrypted UTF-8 text (max 5 000 chars) |
| `sequenceNumber` | Long | Sequence number of the original payload |
| `sentAt` | DateTime | Sender's timestamp |
| `receivedAt` | DateTime | Local device receive timestamp |
| `status` | Enum | `SENDING` \| `SENT` \| `DELIVERED` \| `READ` \| `UNSENT` |
| `isDeletedLocally` | Boolean | true = deleted strictly from this user's local UI/storage |

---

## In-Transit Structures (STOMP Frame Payloads)

### 6. `EncryptedMessagePayload` (STOMP frame body)

| Field | Type | Description |
|---|---|---|
| `payloadId` | String (UUID) | Globally unique payload identifier |
| `senderIdOpaque` | String (UUID) | Routing handle — opaque |
| `recipientIdOpaque` | String (UUID) | Routing handle — opaque |
| `ciphertext` | Binary (Base64) | AES-256-GCM encrypted message content |
| `nonce` | Binary (Base64) | 12-byte AES-GCM nonce (unique per message) |
| `ratchetPublicKey` | Binary (Base64) | Sender's current DH Ratchet public key |
| `sequenceNumber` | Long | Monotonically increasing per-conversation sequence number |
| `timestamp` | DateTime | Sender-side timestamp of encryption |
| `protocolVersion` | String | `"1.0"` |

---

### 7. `ReceiptSignal` (STOMP frame body)

| Field | Type | Description |
|---|---|---|
| `payloadId` | String (UUID) | References original message payload ID |
| `type` | Enum | `DELIVERED` \| `READ` |
| `timestamp` | DateTime | Event timestamp |

---

### 8. `UnsendSignal` (STOMP frame body)

| Field | Type | Description |
|---|---|---|
| `messageId` | String (UUID) | ID of message being unsent |
| `senderId` | String (UUID) | User initiating the unsend action |
| `recipientId` | String (UUID) | Other participant in the chat |
| `timestamp` | DateTime | Unsend timestamp |

---

### 9. `TypingSignal` (STOMP frame body)

| Field | Type | Description |
|---|---|---|
| `senderId` | String (UUID) | User who is typing |
| `recipientId` | String (UUID) | Target chat participant |
| `isTyping` | Boolean | `true` when actively typing, `false` when stopped |
| `timestamp` | DateTime | Signal timestamp |

---

## Validation Rules

| Rule | Entity | Constraint |
|---|---|---|
| Identity key immutability | `users.identityPublicKey` | Set once at registration |
| Signed prekey rotation | `users.signedPrekey` | Signature must verify against `identityPublicKey` |
| OTP key uniqueness | `users.oneTimePrekeys[].id` | Unique per user; consumed atomically |
| Payload size limit | `EncryptedMessagePayload.ciphertext` | Plaintext max 5 000 UTF-8 chars |
| Monotonic sequence | `EncryptedMessagePayload.sequenceNumber` | Increasing per conversation; duplicates discarded before decrypt |
| Nonce uniqueness | `EncryptedMessagePayload.nonce` | Unique 12-byte random per message |
| Local unsend status | `LocalMessage.status` | Set to `UNSENT` on both devices; replaces plaintext display |
