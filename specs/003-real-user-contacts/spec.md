# Feature Specification: Real Users Directory & Live Contact List

**Feature Branch**: `003-real-user-contacts`

**Created**: 2026-08-25

**Status**: Draft

**Input**: User description: "khi đăng nhập xong thì ko dùng những danh sách giả nữa mà dùng user thật" (Upon logging in, do not use mock/fake lists anymore; use real registered users from the system)

---

## Clarifications

### Session 2026-08-25

- Q: Giao diện danh bạ người dùng ở thanh bên (sidebar) nên được tổ chức hiển thị như thế nào sau khi người dùng đăng nhập? → A: Phân chia thành 2 tab trực quan riêng biệt ("Gần đây" - Recent Chats và "Danh bạ" - All Users Directory), kết hợp thanh tìm kiếm thời gian thực ở đầu sidebar.
- Q: Trong tab "Danh bạ" (All Users directory), danh sách tất cả người dùng thật nên được sắp xếp theo tiêu chí nào theo mặc định? → A: Sắp xếp theo thứ tự bảng chữ cái (A-Z) theo Tên hiển thị (Display Name) hoặc email (nếu chưa đặt tên hiển thị).
- Q: Danh sách người dùng thật có cần hiển thị trạng thái trực tuyến (Online / Offline) theo thời gian thực hay không? → A: Hiển thị trạng thái Online/Offline với chỉ báo màu sắc (chấm xanh khi Online, chấm xám khi Offline) cho mỗi người dùng trong danh bạ.

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 — Viewing Real Registered Users Directory on Login (Priority: P1)

As an authenticated user logging into the application, I want to see two clear navigation tabs in the sidebar ("Recent Chats" and "All Users Directory") and be able to browse all real registered users in the system without any mock data, so that I can easily discover real peers and initiate secure communications.

**Why this priority**: Core value of the messaging application. Users cannot communicate or test real interactions if the interface shows mock contacts or remains empty without discovery of actual registered users.

**Independent Test**: Can be fully tested by registering two or more real accounts, logging into one account, and confirming that the other registered users appear in the user list with their real display names, emails, and profile avatars rather than dummy/mock entries.

**Acceptance Scenarios**:

1. **Given** a newly authenticated user logs into the app, **When** the main chat dashboard loads, **Then** the system fetches and displays real registered users in the user directory/contact list without any mock or sample data.
2. **Given** multiple real users exist in the system, **When** user Alice logs in, **Then** Alice sees other registered users (e.g. Bob, Charlie) in the list, but Alice does not see her own account listed as a chat contact.
3. **Given** a registered user has a profile picture and display name, **When** they appear in the contacts list, **Then** their real display name, email, and avatar (or initials avatar fallback) are accurately displayed.
4. **Given** no other users have registered yet in the system, **When** the first user logs in, **Then** the system displays a clear, friendly empty state encouraging them to invite others, with zero fake mock entries rendered.

---

### User Story 2 — Real-Time Search and Discovery of Real Users (Priority: P1)

As an authenticated user, I want to search for other real users by their email or display name and select them to start a conversation, so that I can quickly connect with specific teammates or contacts.

**Why this priority**: Essential companion to user listing. As the user base grows, users need an accurate, fast search mechanism that queries real accounts.

**Independent Test**: Can be fully tested by creating a user with email `alice@example.com`, logging in as another user, typing "alice" into the search bar, and verifying that `alice@example.com` appears in the search results and can be selected to open a conversation.

**Acceptance Scenarios**:

1. **Given** an authenticated user is on the chat dashboard, **When** they type a search term (email prefix or name) into the search field, **Then** the system returns matching registered accounts in real-time.
2. **Given** search results are displayed, **When** the user clicks on a search result, **Then** a conversation view is opened with that real user, and that user is added to the user's recent conversations list.
3. **Given** a search term does not match any registered user, **When** the search executes, **Then** the system clearly displays a "No users found" message without showing fallback mock data.

---

### User Story 3 — Managing and Persisting Recent Real Conversations (Priority: P2)

As an authenticated user, I want my recent conversations with real contacts to be remembered and organized by recency, so that I can easily resume ongoing conversations without having to re-search each time.

**Why this priority**: Crucial for daily messaging usability and workflow continuity across sessions.

**Independent Test**: Can be fully tested by opening conversations with User B and User C, logging out, logging back in, and verifying that User B and User C appear in the recent contacts list in proper order.

**Acceptance Scenarios**:

1. **Given** a user has engaged in conversations with real contacts, **When** the user returns to the dashboard or refreshes the page, **Then** recent contacts are listed with their most recent interaction order.
2. **Given** a user receives a new message from a contact not currently at the top of the list, **When** the message arrives, **Then** that contact moves to the top of the recent conversations list.
3. **Given** a user chooses to remove a contact from their recent list, **When** they click remove/dismiss, **Then** that contact is removed from the recent list without deleting the contact's account from the system directory.

---

### User Story 4 — Real-Time Presence & Key Readiness Indication (Priority: P3)

As an authenticated user looking at the contact list, I want to see visual indicators of each real user's online/offline presence status and whether they have initialized their secure encryption keys, so that I know who is currently active and ready for immediate secure end-to-end encrypted messaging.

**Why this priority**: Enhances communication awareness and transparency in real-time messaging.

**Independent Test**: Can be fully tested by opening two browser sessions with different user accounts, logging in/out on one account, and verifying that the presence indicator toggles between green (online) and gray (offline) in the other user's contact list in real time.

**Acceptance Scenarios**:

1. **Given** a registered user is actively connected, **When** another user views the contacts list, **Then** an active green indicator is displayed beside the user's avatar.
2. **Given** a registered user disconnects or closes their session, **When** another user views the contacts list, **Then** the indicator transitions to gray (offline).
3. **Given** a selected contact has published their encryption key bundle, **When** the chat view loads, **Then** the secure session initializes smoothly and indicates readiness to send encrypted messages.
4. **Given** a selected contact has not yet initialized their encryption keys (e.g., registered but not yet logged in on a client device), **When** opening the chat, **Then** the system informs the user with a helpful notification that the recipient needs to log in to activate secure messaging.

---

### Edge Cases

- **User with deleted or suspended account**: If a contact in the recent list is deleted from the backend, the system gracefully handles the missing profile without crashing and allows the user to dismiss the invalid conversation.
- **Large user directory**: If the system contains hundreds or thousands of registered users, the directory loads efficiently with pagination or infinite scrolling, preventing client lag.
- **Network interruption during directory load**: If fetching real users fails due to network loss, the system displays a retry prompt instead of falling back to fake/mock records.
- **Self-filtering**: The system must never allow the logged-in user to see or start a chat with themselves in the directory search results.
- **Duplicate contact entries**: Selecting a contact multiple times from search results must not create duplicate entries in the recent list; it should promote the existing entry to the top.

---

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST retrieve and display only real registered user accounts from the persistent user repository upon user authentication, strictly prohibiting any hardcoded, static, or fake mock contacts in production views.
- **FR-002**: System MUST provide a two-tab sidebar interface ("Recent Chats" for ongoing conversations and "All Users" for the full registered users directory).
- **FR-003**: In the "All Users" directory tab, contacts MUST be sorted in alphabetical order (A-Z) by display name (or email if display name is not set).
- **FR-004**: System MUST exclude the currently authenticated user from appearing in their own contact directory and search results.
- **FR-005**: System MUST provide a search capability allowing authenticated users to find real registered users by matching against email addresses or display names.
- **FR-006**: System MUST display real user profile details including display name, email address, avatar image (or deterministic initials placeholder when avatar is absent), and real-time online/offline presence status indicator.
- **FR-007**: System MUST allow users to select any real user from the directory or search results to initiate an end-to-end encrypted conversation.
- **FR-008**: System MUST persist and display the list of recent conversations for the authenticated user, ordered chronologically by last interaction.
- **FR-009**: System MUST provide an intuitive empty state when no registered contacts or recent chats exist, giving guidance on discovering users.
- **FR-010**: System MUST support paginated or batched retrieval of registered users to ensure high performance on large user bases.
- **FR-011**: System MUST handle user profile updates (e.g. changed display name or avatar) and reflect them in contact listings.
- **FR-012**: System MUST dynamically update presence signals (online/offline transitions) in the UI when users connect or disconnect.

---

### Key Entities *(include if feature involves data)*

- **User Profile / Contact**: Represents a registered entity in the system, containing unique identifier, email address, display name, profile picture URL, account creation timestamp, and encryption initialization status.
- **Recent Conversation Entry**: Represents an active or recent interaction between the authenticated user and a contact, containing contact identifier, last interaction timestamp, unread indicator, and local session reference.

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of contact items displayed in the sidebar and search results represent verified registered users from the system; 0 mock/fake contacts remain in the active UI.
- **SC-002**: Real user search results return and render within 300 milliseconds under standard network conditions.
- **SC-003**: Users can search, locate, and initiate a conversation with any registered peer in under 3 clicks or within 5 seconds.
- **SC-004**: Recent conversations list correctly persists and restores across browser refreshes and re-logins with 100% data consistency for the authenticated user.
- **SC-005**: System supports browsing directories of up to 1,000 registered users without UI freeze or performance degradation (> 60 FPS scrolling).

---

## Assumptions

- **Existing Authentication**: The system already possesses an operational authentication system (Email/Password & Google OAuth) with real registered user records stored in the database.
- **Permission & Privacy Model**: In this release, all registered users within the system directory are discoverable by peers via email/name search or directory listing.
- **Zero-Knowledge Security Invariant**: Directory listing and user profile discovery only expose public metadata (userId, email, displayName, avatar, public prekey presence); message contents and private keys remain strictly client-side and encrypted.
- **Client Storage**: Recent contacts order and active conversation pointers are cached locally per user session to ensure immediate rendering upon app launch.
