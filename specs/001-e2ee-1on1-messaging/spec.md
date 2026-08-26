# Feature Specification: Real-time E2EE 1-on-1 Messaging

**Feature Branch**: `001-e2ee-1on1-messaging`

**Created**: 2026-08-20

**Last Updated**: 2026-08-26

**Status**: Draft (Refined for Message Confidentiality & Zero-Knowledge)

**Version**: 0.2 | **Owner**: @your-name

---

## Clarifications

### Session 2026-08-26

- Q: Hệ thống có yêu cầu người dùng so sánh/xác minh danh tính qua Safety Number (để chống Man-in-the-Middle) không? → A: **Bỏ qua (Out of Scope)** — Để tập trung hoàn toàn vào việc bảo đảm tính bảo mật của nội dung tin nhắn không bị lộ (Zero-Knowledge, E2EE, Forward Secrecy) và trải nghiệm gửi nhận tin nhắn mượt mà, tính năng so sánh mã an toàn (Safety Number) out-of-band được lược bỏ trong giai đoạn này.
- Q: Khi người dùng tải lại trang (refresh) hoặc mở lại ứng dụng, lịch sử tin nhắn đã giải mã (decrypted chat history) nên được quản lý và hiển thị như thế nào trên thiết bị client? → A: **Lưu trữ cục bộ (Local IndexedDB)** — Tin nhắn sau khi giải mã được lưu vào IndexedDB cục bộ trên trình duyệt của người dùng; tải lại trang vẫn giữ nguyên lịch sử chat trên thiết bị đó mà không gửi plaintext lên server.
- Q: Giao diện trò chuyện (UI/UX) và chỉ báo bảo mật nên được thiết kế theo phong cách nào? → A: **Phong cách Facebook Messenger (Messenger-like UI)** — Giao diện bóng bẩy hiện đại với bong bóng chat bo tròn (người gửi gradient xanh, người nhận xám), hiển thị trạng thái đã gửi/đã đọc, avatar người nhận, và một banner/biểu tượng ổ khóa nhỏ thông báo cuộc trò chuyện được mã hóa đầu cuối (E2EE).
- Q: Khi người dùng muốn xóa hoặc thu hồi tin nhắn trong cuộc trò chuyện, hệ thống nên hỗ trợ những hành vi nào? → A: **Hỗ trợ đầy đủ (Unsend for Everyone & Delete for Me)** — Hỗ trợ "Thu hồi cho mọi người" (gửi lightweight control signal qua WebSocket để cập nhật trạng thái tin nhắn thành "Tin nhắn đã được thu hồi" trên IndexedDB của cả 2 phía mà không làm lộ nội dung) và "Xóa ở phía tôi" (chỉ xóa trong IndexedDB của người thao tác).
- Q: Hệ thống có hỗ trợ hiển thị hiệu ứng "Đang soạn tin nhắn..." (Typing Indicator) không? → A: **Hỗ trợ Typing Indicator** — Hiển thị bong bóng 3 chấm chuyển động kiểu Messenger khi đối phương đang gõ phím, tự động biến mất sau 3 giây không gõ hoặc khi tin nhắn được gửi, truyền qua ephemeral WebSocket signal.
- Q: Ứng dụng có phát âm thanh thông báo (audio feedback) khi gửi/nhận tin nhắn không? → A: **Hỗ trợ âm thanh thông báo** — Phát tiếng pop nhẹ khi gửi thành công và tiếng chime êm dịu khi nhận tin mới, kèm nút toggle Bật/Tắt âm thanh trong giao diện.
- Q: Sau bao lâu thì relay server được phép xoá một encrypted payload trong hàng đợi nếu người nhận chưa kết nối lại? → A: 7 ngày — payload không được nhận sau 7 ngày sẽ bị xoá vĩnh viễn khỏi server.
- Q: Khi một payload mã hoá bị nhận trùng lặp (do retry mạng), hệ thống xử lý như thế nào để tránh tin nhắn hiển thị 2 lần? → A: Client-side de-duplication dựa vào sequence number nhúng trong mỗi payload, loại bỏ trước khi decrypt.
- Q: Hệ thống cần ghi lại những tín hiệu vận hành nào để phát hiện sự cố mà không vi phạm Zero-Knowledge? → A: Infrastructure metrics + aggregate messaging metrics ẩn danh (tỷ lệ delivery thành công, tỷ lệ decrypt failure, queue depth, P95 latency) — tuyệt đối không log sender/receiver ID hay nội dung tin nhắn.

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 — Seamless First-Time Secure Messaging with Messenger-Style UI (Priority: P1)

Alice opens a conversation with Bob for the first time. The system automatically and silently fetches Bob's public key material from the server and establishes an end-to-end cryptographic session in the background. The chat window renders with a modern Messenger-style interface (avatar, online presence indicator, subtle "End-to-End Encrypted" security banner). Alice immediately types a message, presses Send, and sees it delivered in the chat window with a distinct rounded blue message bubble without being blocked by manual verification modals.

Before leaving Alice's device, the message plaintext is encrypted into an opaque ciphertext payload. The relay server routes this ciphertext payload to Bob without having any capability to inspect, decrypt, or log the plaintext. Bob's device receives the ciphertext and decrypts it locally, displaying it in a rounded incoming chat bubble accompanied by a subtle receive chime sound.

**Why this priority**: This is the core foundation of private communication. Ensuring that message contents remain confidential between sender and receiver without any plaintext exposure on intermediate servers is the primary security guarantee.

**Independent Test**: Can be fully tested by running two client instances side-by-side (Alice and Bob), sending text messages back and forth, and verifying that:
1. Messages appear correctly decrypted in plaintext on both clients in Messenger-style chat bubbles.
2. The relay server's database (MongoDB) and logs contain strictly opaque ciphertext blobs and zero plaintext characters.

**Acceptance Scenarios**:

1. **Given** Alice and Bob have registered accounts with published key bundles, **When** Alice opens a chat with Bob, **Then** the client automatically downloads Bob's public key bundle and initializes the cryptographic session in the background, rendering a Messenger-style chat layout with an E2EE security indicator and immediate typing capability.
2. **Given** Alice types a message and clicks Send, **When** the payload is dispatched, **Then** Alice's client encrypts the message locally using ephemeral keys before network transmission and displays it as an outbound bubble with a delivery indicator.
3. **Given** the message travels across the network and relay server, **When** inspected on the server or database, **Then** only opaque encrypted payload bytes and routing metadata exist; no plaintext is ever present.
4. **Given** Bob's client receives the encrypted payload, **When** Bob's device processes it, **Then** the message is decrypted locally and displayed cleanly as an inbound chat bubble with audio feedback.
5. **Given** Alice sends a message, **When** the server relays it to Bob, **Then** Alice's client receives a lightweight delivery acknowledgement within 200 ms under normal network conditions.

---

## User Story 2 — Receiving Messages While Offline (Priority: P2)

Bob's device is disconnected from the network when Alice sends three messages. The relay server holds the encrypted payloads in an offline queue without being able to read their contents. When Bob reconnects within 7 days, all three messages are delivered in exact sequence and decrypted locally on Bob's device. If Bob does not reconnect within 7 days, the queued encrypted payloads are permanently purged.

**Why this priority**: Real-world mobile and web clients frequently drop connection. Offline queueing of encrypted payloads ensures message reliability while preserving zero-knowledge security.

**Independent Test**: Can be fully tested by: (1) disconnecting Bob's client, (2) sending messages from Alice, (3) verifying that server storage holds only ciphertext entries with TTL, (4) reconnecting Bob within 7 days, and (5) asserting that all messages are delivered in order and decrypted locally.

**Acceptance Scenarios**:

1. **Given** Bob is offline, **When** Alice sends messages to Bob, **Then** the relay server stores the encrypted ciphertext payloads in a temporary delivery queue.
2. **Given** Bob reconnects within the 7-day TTL window, **When** the server flushes the queue to Bob, **Then** Bob's client decrypts and displays all pending messages in chronological order.
3. **Given** Bob remains offline for more than 7 days, **When** the TTL expires, **Then** the relay server permanently deletes the queued ciphertext payloads; Bob is shown an expiry notice upon reconnection.

---

## User Story 3 — Continuous Forward Secrecy & Key Rotation (Priority: P2)

Alice and Bob exchange a sequence of messages in an ongoing conversation. With each message sent and received, the cryptographic ratchet advances, generating fresh ephemeral encryption keys and discarding old keys. If an attacker inspects the device storage at message N, they cannot decrypt messages 1 through N-1.

**Why this priority**: Perfect Forward Secrecy (PFS) ensures that past communications remain private even if a temporary session key is compromised in the future.

**Independent Test**: Can be fully tested by verifying that message key chains advance with each message transmission and that old message keys are immediately erased from memory.

**Acceptance Scenarios**:

1. **Given** an active conversation, **When** each message is transmitted, **Then** a new ephemeral ratchet key is used to encrypt the payload.
2. **Given** a session state snapshot taken at message N, **When** an adversary attempts to decrypt messages 1 through N-1, **Then** decryption fails because past ratchet keys have been securely deleted.

---

## User Story 4 — Session Recovery After Key Desynchronisation (Priority: P3)

If Bob clears his browser storage or reinstalls the client and loses the ongoing session keys, Alice's subsequent message cannot be decrypted. The system handles this gracefully by displaying a non-intrusive placeholder ("This message could not be decrypted") and automatically initiating a background key re-synchronisation flow to establish a fresh session for future messages.

**Why this priority**: Client state loss must not permanently break the ability to exchange confidential messages between two users.

**Independent Test**: Can be fully tested by wiping the recipient's local session cache, sending a message from the sender, verifying the placeholder display, and verifying that subsequent messages decrypt successfully after automatic re-sync.

**Acceptance Scenarios**:

1. **Given** Bob's client loses ratchet state and receives an encrypted payload, **When** local decryption fails, **Then** Bob's client renders "This message could not be decrypted" and sends an automatic key re-sync signal to Alice.
2. **Given** Alice's client receives the re-sync signal, **When** Alice's client processes it, **Then** a fresh cryptographic session is established and subsequent messages decrypt cleanly.

---

## User Story 5 — One-Time Prekey Replenishment (Priority: P3)

When Alice's pool of one-time prekeys stored on the server is depleted by incoming conversation initiations, the server notifies Alice's client. Alice's client automatically generates and uploads a new batch of prekeys in the background.

**Why this priority**: Ensures continuous availability for initial session agreements without weakening the initial key exchange.

**Independent Test**: Can be fully tested by depleting a user's prekeys and confirming that a new prekey batch is uploaded automatically within 30 seconds.

**Acceptance Scenarios**:

1. **Given** a user's one-time prekey pool drops below the threshold, **When** the server detects the low count, **Then** the server sends a low-prekey notification to the client.
2. **Given** the client receives the notification, **When** the client is online, **Then** it generates and uploads a new batch of signed prekeys automatically without user friction.

---

## Edge Cases

- **Duplicate Payloads (Network Retries)**: Handled by FR-014 — Client detects duplicate payloads using embedded sequence numbers and discards them before attempting decryption.
- **Corrupted Ciphertext / Tampered Payloads**: If an encrypted payload fails authentication tag verification (AEAD integrity check), the client discards the corrupted payload and displays a decryption error placeholder.
- **Temporary Network Disconnection**: If the WebSocket drops during transmission, the client queues outbound messages locally and reconnects with exponential backoff before resuming delivery.
- **Prekey Exhaustion**: If a recipient has zero one-time prekeys available on the server, the initiator falls back to using the recipient's signed prekey and identity key to establish the session.
- **Out-of-Order Message Arrival**: The Double Ratchet skipped-keys mechanism holds out-of-order keys temporarily to allow late-arriving encrypted payloads to be decrypted in correct sequence.
- **Unsend Signal for Queued Messages**: If Alice unsends a message that is currently pending in Bob's offline server queue, the server purges the queued ciphertext payload immediately upon receiving the unsend request.

---

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST allow a registered user (Alice) to initiate an encrypted 1-on-1 conversation with another user (Bob) by automatically retrieving Bob's public key bundle from the server and initializing the cryptographic session in the background without blocking the user.
- **FR-002**: The system MUST encrypt every outbound message payload on the sender's device before network transmission. Plaintext MUST NEVER leave the sender's device.
- **FR-003**: The system MUST deliver encrypted message payloads to the recipient via a persistent real-time WebSocket connection when the recipient is online.
- **FR-004**: The system MUST queue undelivered encrypted payloads on the relay server when the recipient is offline and deliver them upon reconnection, preserving original sequence. Queued payloads remaining undelivered after 7 days MUST be permanently purged.
- **FR-005**: The system MUST update ephemeral encryption keys after every single message exchanged, providing Perfect Forward Secrecy (PFS) and Post-Compromise Security (PCS).
- **FR-006**: The system MUST decrypt received payloads exclusively on the recipient's device. The relay server MUST have ZERO ability to read, decrypt, or inspect message content.
- **FR-007**: The system MUST store private cryptographic key material exclusively on the user's local device storage (IndexedDB / WebCrypto / Keystore) and MUST NEVER transmit private keys to any server.
- **FR-008**: The relay server MUST store only minimal routing metadata (opaque sender ID, recipient ID, timestamp, encrypted ciphertext blob). No plaintext or derived content may ever be logged or stored on the server.
- **FR-009**: When a recipient's client cannot decrypt an incoming message (e.g. lost session state), the system MUST display a non-disruptive placeholder ("This message could not be decrypted") and trigger an automatic background key re-synchronisation flow.
- **FR-010**: The system MUST automatically re-establish dropped real-time connections using exponential backoff and synchronise pending messages upon reconnection.
- **FR-011**: The relay server MUST notify the client when one-time prekeys are low, and the client MUST automatically generate and upload a fresh batch.
- **FR-012**: The system MUST send delivery and read receipts as lightweight signals that contain ZERO message content or plaintext references.
- **FR-013**: The system MUST protect message confidentiality and integrity using Authenticated Encryption with Associated Data (AEAD), rejecting any tampered ciphertext payloads prior to presentation.
- **FR-014**: The client MUST use the monotonic sequence number embedded in each incoming payload to detect duplicate deliveries and silently discard duplicates before decryption.
- **FR-015**: The client application MUST persist decrypted message history locally in the client device's IndexedDB, enabling users to review previous conversation messages across browser refreshes and restarts without ever transmitting plaintext or private decryption keys to the server.
- **FR-016**: The client UI MUST present a modern Messenger-style chat interface, complete with rounded message bubbles (differentiating sender/receiver), real-time presence indicators, delivery/read checkmark states, and an "End-to-End Encrypted" security banner.
- **FR-017**: The system MUST support two message deletion mechanisms: (1) "Delete for Me", which deletes the message record strictly from the user's local IndexedDB, and (2) "Unsend / Delete for Everyone", which relays a lightweight unsend control signal via the server to update the message status to unsent on both clients and purge any pending payload from the offline queue.
- **FR-018**: The system MUST support real-time ephemeral typing indicators, broadcasting lightweight typing presence signals via WebSocket to render a 3-dot animation bubble in the recipient's chat view when the sender is actively typing, auto-dismissing after 3 seconds of inactivity or upon message dispatch.
- **FR-019**: The client application MUST provide lightweight Messenger-style audio feedback (subtle send *pop* and receive *chime* sound effects), with a persistent user toggle in the UI to mute/unmute audio notifications.

---

### Key Entities

- **User**: A registered participant with a stable identity public key and replenishable one-time prekeys. Private keys reside strictly on the user's local device.
- **Prekey Bundle**: The set of public key material (identity public key, signed prekey, one-time prekeys) stored on the relay server and fetched by session initiators.
- **Conversation Session**: The ephemeral client-side cryptographic state between two users, continuously ratcheted with each message exchange.
- **Decrypted Message Record (Client-side)**: A local entity stored strictly in the client's IndexedDB containing message ID, conversation ID, sender ID, plaintext body, timestamp, status (SENT, DELIVERED, READ, UNSENT), and deletion flags. Never synchronized to the backend in plaintext.
- **Encrypted Message Payload**: The unit of data relayed through the server. Contains: ciphertext, initialization vector/nonce, ephemeral ratchet public key, and sequence number. Contains ZERO plaintext.
- **Delivery Queue Entry**: A server-side record holding an encrypted payload for an offline recipient. Purged automatically after 7 days or immediately upon delivery or unsend request. Contains only ciphertext and routing IDs.
- **Receipt / Control Signal**: A lightweight acknowledgement, typing status, or unsend control signal containing message/user ID, timestamps, and routing IDs, with zero message content.

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Two online users can exchange an end-to-end encrypted message and see it decrypted on the recipient's screen within 200 ms of sending under normal network conditions.
- **SC-002**: Client-side encryption and decryption completes in under 15 ms for any text message up to 5 000 characters.
- **SC-003**: Encrypted messages sent while the recipient is offline are delivered and decrypted within 5 seconds of the recipient reconnecting (for queues up to 100 messages within 7 days).
- **SC-004**: The relay server supports at least 1 000 concurrent active connections with zero degradation in message routing performance.
- **SC-005**: Server-side storage and logs contain 0 occurrences of plaintext message content across all conversations (verifiable by automated zero-knowledge inspection tests).
- **SC-006**: After a key desynchronisation event, fresh messages decrypt successfully within 1 additional message round-trip without requiring user intervention.
- **SC-007**: 100% of messages arrive at the recipient in the exact order sent, and duplicate payloads from network retries are 100% filtered before display.
- **SC-008**: A fresh prekey batch is uploaded by the client automatically within 30 seconds of receiving a low-prekey notification from the server.
- **SC-009**: Aggregate operational metrics (delivery success rate, decryption failure rate, queue depth, P95 latency) are recorded with ZERO sender IDs, receiver IDs, or message content.
- **SC-010**: When a user refreshes or re-opens the application on the same browser/device, 100% of previously decrypted conversation history is restored from IndexedDB in under 500 ms without querying the backend for plaintext.
- **SC-011**: An "Unsend for Everyone" action reflects on the recipient's screen within 200 ms when online, replacing the message bubble with an unsent notice.
- **SC-012**: Real-time typing indicators appear and disappear on the recipient's screen within 150 ms of typing state transitions.
- **SC-013**: Audio notification sounds trigger within 50 ms of message transmission/reception when sound is unmuted.

---

## Assumptions & Exclusions

- **Excluded from Scope (MitM Out-of-Band Verification)**: Out-of-band identity verification (comparing 60-digit Safety Numbers / QR codes) and chat-blocking verification screens are explicitly excluded. The system focuses on automated end-to-end encryption, confidentiality of message contents, and seamless real-time messaging.
- **Zero-Knowledge Architecture**: The relay server is treated as an untrusted forwarder: it can route ciphertext payloads by user IDs but has zero access to encryption keys or plaintext.
- **Authentication**: User accounts are authenticated via existing auth flows (Google OAuth / credentials) before establishing E2EE sessions.
- **Client Storage**: Private keys, ratchet states, and decrypted message records are persisted strictly in client-side secure storage (IndexedDB / WebCrypto API).
- **Text Messages**: Plaintext UTF-8 messages up to 5 000 characters. Media / attachment encryption is out of scope for this version.
- **Single Active Device**: Multi-device synchronization is out of scope; each user operates from one active device session.
- **Message Deletion**: Supports both local client deletion ("Delete for Me") and unsend-for-everyone ("Unsend") via encrypted signals.
