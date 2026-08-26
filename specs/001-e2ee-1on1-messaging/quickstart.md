# Quickstart Validation Guide: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-26
**Purpose**: Step-by-step runnable scenarios to prove end-to-end that the feature works correctly — from environment setup to acceptance criteria verification. Maps directly to User Stories in `spec.md`.

---

## Prerequisites

### 1. Infrastructure

```bash
# Start MongoDB + Redis via Docker Compose (project root)
docker compose up -d mongodb redis

# Verify containers are healthy
docker compose ps
# Expected: mongodb (healthy), redis (healthy)
```

### 2. Backend

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
# Expected log: "Started ChatMessageApplication" on port 8080
```

### 3. Frontend

```bash
cd frontend
npm install
npm run dev
# Expected: Vite dev server running on http://localhost:5173
```

### 4. Test accounts

```bash
./scripts/seed-test-accounts.sh
# Expected output:
# Alice: userId=alice-test-uuid  token=<jwt-alice>
# Bob:   userId=bob-test-uuid    token=<jwt-bob>
```

---

## Scenario 1 — First-Time Secure Conversation with Messenger UI (US-1, P1)

**Maps to**: Acceptance Scenarios 1–5 of User Story 1

### Steps

1. **Open two browser tabs side by side**:
   - Tab A (Alice): `http://localhost:5173` → log in as Alice
   - Tab B (Bob): `http://localhost:5173` → log in as Bob

2. **Alice opens conversation with Bob**:
   - Select Bob from contact list
   - **Expected**: Alice's client silently fetches Bob's prekey bundle (`GET /api/v1/prekeys/{bobId}` returns 200)
   - **Expected**: E2EE session initializes automatically in the background
   - **Expected**: Chat view loads with modern Messenger-style UI, showing Bob's avatar, online indicator, and "🔒 End-to-End Encrypted" security banner
   - **Expected**: Message input is immediately enabled

3. **Alice sends "Hello Bob!"**:
   - Alice types `Hello Bob!` and presses Enter / Send
   - **Expected (Tab A)**: Pop sound plays; outbound blue rounded bubble appears with `Sent` checkmark
   - **Expected (Tab B)**: Chime sound plays; incoming gray rounded bubble displays `Hello Bob!` in plaintext (decrypted)
   - **Expected**: Delivery round-trip ≤ 200 ms

4. **Verify server stores only ciphertext**:
   ```bash
   # Confirm no plaintext exists in database
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.getCollectionNames().forEach(c => print(c, db[c].countDocuments({plaintext: {$exists: true}})))"
   # Expected: 0 for all collections
   ```

### Expected Outcome
- [x] Immediate chat input readiness without blocking modals (FR-001)
- [x] Message appears decrypted on Bob's screen (FR-006, AC-2)
- [x] Server DB contains only ciphertext (FR-008, SC-005)
- [x] Delivery acknowledgement arrives within 200 ms (SC-001, AC-5)

---

## Scenario 2 — Offline Message Delivery (US-2, P2)

**Maps to**: Acceptance Scenarios 1–3 of User Story 2

### Steps

1. **Take Bob offline**:
   - In Tab B (Bob): DevTools → Network → Offline

2. **Alice sends 3 messages while Bob is offline**:
   - Alice sends: `Message 1`, `Message 2`, `Message 3`
   - **Expected (Tab A)**: Messages show `Sent` status (stored in offline queue on server)

3. **Verify encrypted payloads in MongoDB**:
   ```bash
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.delivery_queue.find({recipientId: 'bob-test-uuid'}).sort({enqueuedAt:1}).pretty()"
   # Expected: 3 documents, all with opaque encryptedPayload (no plaintext)
   ```

4. **Bob reconnects**:
   - Re-enable network in Tab B
   - **Expected**: Server flushes all 3 queued entries in chronological order within 5 seconds (SC-003)
   - **Expected**: Bob decrypts and sees `Message 1`, `Message 2`, `Message 3` in exact order

### Expected Outcome
- [x] Messages queue server-side while Bob is offline (AC-1)
- [x] Messages delivered in order within 5 s on reconnect (SC-003, AC-2)

---

## Scenario 3 — Perfect Forward Secrecy (US-3, P2)

**Maps to**: Acceptance Scenarios 1–2 of User Story 3

### Steps

1. **Alice and Bob exchange 10 messages** to advance ratchet chains
2. **Export ratchet state at message 10** from IndexedDB
3. **Attempt to decrypt message 5** using message 10 state
   - **Expected**: Decryption fails, proving past keys were securely deleted (FR-005, SC-006)

---

## Scenario 4 — Session Recovery After Key Desync (US-4, P3)

**Maps to**: Acceptance Scenarios 1–2 of User Story 4

### Steps

1. **Simulate Bob losing local keys**:
   - Tab B DevTools: Application → IndexedDB → clear `ConversationSession` → reload Tab B
2. **Alice sends a new message**:
   - **Expected (Tab B)**: Bob shows `"This message could not be decrypted"` placeholder and triggers background `session.resync`
3. **Automatic recovery**:
   - **Expected**: Alice's client automatically establishes new session
   - **Expected**: Subsequent messages decrypt successfully without manual user action (SC-006)

---

## Scenario 5 — One-Time Prekey Replenishment (US-5, P3)

**Maps to**: Acceptance Scenarios 1–2 of User Story 5

### Steps

1. **Exhaust Alice's OTP pool** in MongoDB
2. **Initiate chat to Alice**:
   - **Expected**: Server sends `PREKEYS_LOW` STOMP event to Alice
   - **Expected**: Alice's client auto-uploads 100 new keys within 30 seconds (SC-008)

---

## Scenario 6 — Unsend for Everyone & Delete for Me (FR-017, SC-011)

### Steps

1. Alice sends a message: `Oops, wrong chat!`
2. Alice clicks message menu → **"Thu hồi cho mọi người (Unsend for Everyone)"**:
   - **Expected (Tab A)**: Message bubble changes to *"Bạn đã thu hồi một tin nhắn"*
   - **Expected (Tab B)**: Bob's screen updates within 200 ms to *"Tin nhắn đã được thu hồi"*
3. Alice sends a message: `Personal note` → selects **"Xóa ở phía tôi (Delete for Me)"**:
   - **Expected (Tab A)**: Message disappears from Alice's chat
   - **Expected (Tab B)**: Message remains visible on Bob's chat

---

## Scenario 7 — Real-Time Typing Indicator (FR-018, SC-012)

### Steps

1. Alice begins typing in the chat input:
   - **Expected (Tab B)**: 3-dot pulse animation bubble appears under Alice's chat in Bob's view within 150 ms
2. Alice stops typing for 3 seconds:
   - **Expected (Tab B)**: 3-dot bubble automatically disappears

---

## Scenario 8 — Local IndexedDB History Persistence (FR-015, SC-010)

### Steps

1. Alice and Bob exchange several messages
2. Alice presses **F5 (Reload)** on Tab A:
   - **Expected**: All previous messages restore immediately from local IndexedDB in < 500 ms without contacting backend for plaintext
