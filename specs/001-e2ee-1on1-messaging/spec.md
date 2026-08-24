# Feature Specification: Real-time E2EE 1-on-1 Messaging

**Feature Branch**: `001-e2ee-1on1-messaging`

**Created**: 2026-08-20

**Status**: Draft

**Version**: 0.1 (DRAFT) | **Owner**: @your-name

---

## Clarifications

### Session 2026-08-20

- Q: Sau bao lâu thì relay server được phép xoá một encrypted payload trong hàng đợi nếu người nhận chưa kết nối lại? → A: 7 ngày — payload không được nhận sau 7 ngày sẽ bị xoá vĩnh viễn.
- Q: Khi người dùng xoá một tin nhắn, hành vi đó có áp dụng cho cả hai phía hay chỉ cục bộ? → A: Chỉ xoá cục bộ (local-only) — chỉ thiết bị người thực hiện thấy tin nhắn biến mất; server và phía kia không bị ảnh hưởng.
- Q: Hệ thống có yêu cầu người dùng xác minh danh tính của nhau (safety number) để phát hiện tấn công Man-in-the-Middle không? → A: Bắt buộc — người dùng phải so sánh và xác nhận safety number trước khi gửi tin nhắn đầu tiên trong một cuộc trò chuyện mới.
- Q: Khi một payload mã hoá bị nhận trùng lặp (do retry mạng), hệ thống xử lý như thế nào để tránh tin nhắn hiển thị 2 lần? → A: Client-side de-duplication dựa vào sequence number nhúng trong mỗi payload, loại bỏ trước khi decrypt.
- Q: Hệ thống cần ghi lại những tín hiệu vận hành nào để phát hiện sự cố mà không vi phạm Zero-Knowledge? → A: Infrastructure metrics + aggregate messaging metrics ẩn danh (tỷ lệ delivery thành công, tỷ lệ decrypt failure, queue depth, P95 latency) — không log sender/receiver ID hay nội dung tin nhắn.

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 — First-Time Secure Conversation Setup with Safety Number Verification (Priority: P1)

Alice opens a conversation with Bob for the first time. The system silently fetches Bob's public key material and establishes a cryptographic session. Before Alice can send any message, the system presents both parties with a unique safety number (key fingerprint) for their conversation that they must compare out-of-band and explicitly confirm. Once both parties confirm, Alice types a message, presses Send, and sees it delivered in the chat window. Bob receives the message on his device and reads the decrypted content — neither the server nor any observer can read the message in transit.

**Why this priority**: This is the foundational flow. Without a working key-exchange + safety-number confirmation + send + receive cycle there is no product. All other stories depend on this being stable.

**Independent Test**: Can be fully tested by running two client instances side-by-side, confirming the same safety number on both sides, sending a single text message, and asserting that (a) the message appears decrypted on the receiver side and (b) the server-side database contains only ciphertext.

**Acceptance Scenarios**:

1. **Given** Alice and Bob both have registered accounts with published key bundles, **When** Alice opens a new conversation with Bob, **Then** the system displays a safety number and blocks the message input field until Alice confirms it.
2. **Given** Alice has confirmed the safety number and sends "Hello!", **Then** Bob's client receives and displays "Hello!" and the server log contains only an opaque ciphertext blob.
3. **Given** Alice initiates a conversation, **When** the system downloads Bob's key bundle, **Then** the download completes silently with no user-visible prompt, then the safety number confirmation screen is shown.
4. **Given** Alice sends a message after safety number confirmation, **When** the server relays it to Bob, **Then** Alice's client receives a delivery acknowledgement within 200 ms (both clients online, normal network conditions).
5. **Given** Bob reinstalls his app and his key changes, **When** Alice's client detects a safety number mismatch, **Then** Alice's client blocks sending and prompts Alice to re-verify the new safety number with Bob.

---

### User Story 2 — Receiving Messages While Offline (Priority: P2)

Bob's phone has no network connection when Alice sends three messages. When Bob reconnects within 7 days, all three messages appear in the correct order — fully decrypted — without Alice needing to resend anything. If Bob does not reconnect within 7 days, the queued messages are permanently discarded.

**Why this priority**: Reliable offline delivery is a core promise of any messaging product; without it the feature is unusable in real-world mobile conditions.

**Independent Test**: Can be fully tested by: (1) taking Bob's client offline, (2) having Alice send multiple messages, (3) reconnecting Bob within 7 days — and asserting that all messages arrive decrypted and in sequence.

**Acceptance Scenarios**:

1. **Given** Bob is offline, **When** Alice sends two messages, **Then** the relay server stores the encrypted payloads in a delivery queue.
2. **Given** Bob's client reconnects within 7 days, **When** the server flushes the queued payloads, **Then** Bob's client decrypts and displays all pending messages in chronological order.
3. **Given** Bob uses a mobile device that is unreachable via WebSocket, **When** a message is queued, **Then** a silent push notification is sent to wake Bob's device so it reconnects and fetches the queued messages.
4. **Given** Bob remains offline for more than 7 days, **When** the TTL expires, **Then** the relay server permanently deletes the queued payloads; Bob is shown a notice that some messages have expired when he reconnects.

---

### User Story 3 — Continuous Forward Secrecy During Active Chat (Priority: P2)

Alice and Bob exchange 50 messages in a live conversation. If an attacker later obtains a snapshot of either device's current cryptographic state, the attacker cannot decrypt any of the previous messages.

**Why this priority**: Perfect Forward Secrecy is a core security promise of E2EE; without it, the encryption scheme provides weaker guarantees than expected by users.

**Independent Test**: Can be fully tested by capturing the ratchet key state after message N and verifying that it cannot decrypt message N-1.

**Acceptance Scenarios**:

1. **Given** an active conversation, **When** each message is sent, **Then** the encryption key used for that message is different from the key used for the previous message.
2. **Given** a compromised copy of the ratchet state at message N, **When** an adversary attempts to decrypt messages 1 through N-1, **Then** decryption fails for all prior messages.

---

### User Story 4 — Session Recovery After Key Desynchronisation (Priority: P3)

Bob reinstalls the app and loses his local session state. When Alice sends a message that Bob's new client cannot decrypt, both parties are notified gracefully and can establish a fresh session without losing future messages.

**Why this priority**: Loss of session state is a realistic failure mode on mobile devices; users must not be permanently stuck.

**Independent Test**: Can be fully tested by clearing Bob's client state, having Alice send a message, and asserting that Bob sees a recovery placeholder and can reinitiate the session.

**Acceptance Scenarios**:

1. **Given** Bob's client cannot decrypt an incoming message (due to lost ratchet state), **When** decryption fails, **Then** Bob's client displays "This message could not be decrypted" and triggers a key re-synchronisation request toward Alice's client.
2. **Given** a re-synchronisation request is received, **When** Alice's client processes it, **Then** a new cryptographic session is established and subsequent messages are delivered and decrypted successfully.
3. **Given** the key re-sync completes, **When** Alice sends a new message, **Then** Bob receives and decrypts it correctly with no further user intervention.

---

### User Story 5 — One-Time Prekey Replenishment (Priority: P3)

Alice's account is very popular and all her one-time prekeys on the server have been consumed. The system automatically warns her client to upload a fresh batch so that future conversation initiations continue to work.

**Why this priority**: Silent prekey exhaustion would silently degrade the security of new sessions; the system must proactively manage this.

**Independent Test**: Can be fully tested by exhausting a test account's prekey pool and verifying that a replenishment notification reaches the client within one message cycle.

**Acceptance Scenarios**:

1. **Given** a user's one-time prekey pool drops to zero, **When** the server relays the next incoming session initiation, **Then** the server sends a "low prekeys" signal to the target client.
2. **Given** the client receives a "low prekeys" signal, **When** the client is online, **Then** it automatically generates and uploads a new batch of one-time prekeys without user intervention.

---

### Edge Cases

- What happens when Bob's device receives the same encrypted payload twice (network retry)? → Resolved by FR-014: client discards duplicates silently using the payload sequence number before decryption.
- How does the system handle a message that exceeds the maximum text length limit (5 000 characters)?
- What happens when Alice's connection drops mid-send and the send is retried automatically?
- How does the system behave if Bob's prekey bundle is missing or corrupt on the server?
- What happens when the ratchet state on one device advances faster than the other (out-of-order delivery)?
- What happens when Bob reinstalls his app and his safety number changes — how is Alice notified and blocked from sending until re-verification?
- What happens when a queued payload expires (7-day TTL) and Bob reconnects — how is the expiry surfaced to both parties?

---

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST allow a registered user (Alice) to initiate a 1-on-1 encrypted conversation with another registered user (Bob) by automatically fetching Bob's public key bundle from the server — no manual key exchange step visible to the user.
- **FR-002**: The system MUST encrypt every outbound message on the sender's device before transmitting it. Plaintext MUST never leave the sender's device.
- **FR-003**: The system MUST deliver encrypted message payloads to the recipient via a persistent real-time connection when the recipient is online.
- **FR-004**: The system MUST queue undelivered encrypted payloads on the relay server when the recipient is offline and deliver them upon reconnection, preserving message order. Queued payloads that remain undelivered for more than 7 days MUST be permanently purged; the recipient MUST be shown an expiry notice upon reconnection.
- **FR-005**: The system MUST update the encryption session key after every single message exchanged, implementing Perfect Forward Secrecy (PFS) and Post-Compromise Security (PCS).
- **FR-006**: The system MUST decrypt received payloads exclusively on the recipient's device. The server MUST have zero ability to read message content at any point.
- **FR-007**: The system MUST store private cryptographic key material exclusively on the user's own device, using the platform's secure storage facility, and MUST NOT transmit private keys to the server.
- **FR-008**: The relay server MUST store only the minimum required metadata per message: an opaque sender identifier, an opaque recipient identifier, a timestamp, and the encrypted payload. No plaintext or derived content may be stored.
- **FR-009**: When a recipient's client cannot decrypt an incoming message, the system MUST display a non-disruptive placeholder ("This message could not be decrypted") and initiate an automatic key re-synchronisation flow.
- **FR-010**: The system MUST automatically attempt to re-establish a dropped real-time connection using an exponential back-off strategy, then synchronise any pending messages upon reconnection.
- **FR-011**: The relay server MUST notify a user's client when that user's pool of one-time prekeys is exhausted, prompting the client to upload a fresh batch automatically.
- **FR-012**: The system MUST send delivery and read receipts as separate, lightweight signals that do not expose message content.
- **FR-013**: The system MUST display a unique safety number (key fingerprint) for each new 1-on-1 conversation and MUST block the message input until the initiating user explicitly confirms the safety number. If the remote party's key changes at any point (e.g., after device reinstall), the system MUST immediately block sending and prompt the user to re-verify the new safety number before any further messages can be sent.
- **FR-014**: The client MUST use the sequence number embedded in each incoming payload to detect duplicate deliveries and MUST silently discard any payload whose sequence number has already been processed, before attempting decryption.

### Key Entities *(include if feature involves data)*

- **User**: A registered participant. Has a stable long-term identity key pair and a replenishable pool of one-time prekeys. Private keys reside only on the user's device; public keys and prekey bundles are published to the server.
- **Prekey Bundle**: The set of public key material (identity public key, signed prekey, one-time prekey) belonging to a user, stored on the relay server and fetched by conversation initiators.
- **Conversation Session**: The ephemeral cryptographic state shared between two users on their respective devices. Established via the initial key agreement (after safety number confirmation) and continuously updated by the ratchet mechanism.
- **Safety Number**: A human-readable key fingerprint derived from both parties' identity public keys for a given conversation. Displayed to both users for out-of-band comparison; must be confirmed before the first message can be sent.
- **Encrypted Message Payload**: The unit of data transmitted through the relay server. Contains: ciphertext, nonce/IV, ratchet public key for the current step, and a monotonically increasing sequence number (used for ordering and de-duplication). Contains no plaintext.
- **Delivery Queue Entry**: A server-side record holding an encrypted payload awaiting pickup by an offline recipient. Automatically purged after 7 days. Deleted immediately upon confirmed delivery. Contains only the payload and routing metadata.
- **Receipt Signal**: A lightweight, server-relayed acknowledgement (delivery or read). Does not contain or reference message content.

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Two online users can exchange a text message and see it displayed (decrypted) on the recipient's screen within 200 ms of the sender pressing Send, under normal network conditions.
- **SC-002**: Message encryption and decryption on the client completes in under 15 ms for any text message up to 5 000 characters, measured on a mid-range device.
- **SC-003**: A message sent while the recipient is offline is delivered and displayed (decrypted) within 5 seconds of the recipient reconnecting, for any backlog of up to 100 queued messages (provided reconnection occurs within the 7-day TTL window).
- **SC-004**: The relay server can support at least 1 000 concurrent active connections without observable degradation in delivery latency.
- **SC-005**: Server-side storage for any given conversation contains zero occurrences of plaintext content, as verified by automated audit tooling scanning stored payloads.
- **SC-006**: After a key re-synchronisation event, both parties can exchange messages successfully within one additional round-trip, with no further manual action required.
- **SC-007**: 100% of messages arrive at the recipient in the same order they were sent by the sender, even under conditions of packet reordering or brief disconnection; duplicate payloads are silently discarded and never displayed.
- **SC-008**: A new one-time prekey batch is uploaded by the client automatically within 30 seconds of receiving a low-prekey notification from the server.
- **SC-009**: The system continuously exposes aggregate operational metrics — delivery success rate, decryption failure rate, delivery queue depth, and P95 end-to-end latency — with no sender identifiers, receiver identifiers, or message content recorded in any metric or log.

---

## Assumptions

- Users have already completed account registration and authentication via Google OAuth 2.0 (as defined in `002-google-oauth-authentication`) before initiating a conversation. Identity key generation is triggered by the authentication flow and is a prerequisite for this feature, not part of it.
- Both clients (sender and receiver) run an implementation of the same cryptographic protocol version; cross-version compatibility is out of scope for v1.
- The relay server operates in a trusted-network environment for routing purposes but is architecturally treated as an untrusted party for all content — it can see routing metadata but never plaintext.
- Platform-level secure storage (iOS Keychain / Android Keystore) is available on all supported devices for private key material.
- Push notification infrastructure (APNs / FCM) is available for silent wake-ups when the recipient's connection is lost; this infrastructure is maintained by the existing system.
- Text messages only (plaintext UTF-8 content up to 5 000 characters); binary attachments and media are out of scope for this version.
- Multi-device synchronisation (same user, multiple devices) is out of scope; each user operates from a single active device.
- Group conversations (3+ participants) are out of scope; this feature covers strictly 1-on-1 conversations.
- Cloud backup and cross-device message history restoration are out of scope for this version.
- Queued messages not collected within 7 days are permanently discarded; neither party receives retroactive notification of what content was lost, only that some messages have expired.
- Message deletion is local-only in v1: deleting a message removes it only from the deleting user's local device storage and has no effect on the other party's device or on the relay server.
- Safety number verification is performed out-of-band (e.g., in person, via phone call); the system provides the fingerprint display and confirmation UI but does not facilitate the out-of-band channel itself.
- The backend is implemented with Java 21 / Spring Boot and the frontend with React + TypeScript, consistent with the project constitution.
