# Quickstart Validation Guide: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-21
**Purpose**: Step-by-step runnable scenarios to prove end-to-end that the feature works correctly — from environment setup to acceptance criteria verification. Maps directly to User Stories US-1 through US-5 in `spec.md`.

> This guide is a **validation** document, not an implementation guide.
> Implementation details live in `tasks.md`. Data entity definitions live in `data-model.md`.
> API/event contracts live in `contracts/`.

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

Use the seed script (or register manually via the existing auth endpoints) to create two test accounts:

```bash
# From project root — creates Alice and Bob with pre-generated key bundles
./scripts/seed-test-accounts.sh

# Expected output:
# Alice: userId=alice-test-uuid  token=<jwt-alice>
# Bob:   userId=bob-test-uuid    token=<jwt-bob>
```

---

## Scenario 1 — First-Time Secure Conversation with Safety Number Verification (US-1, P1)

**Maps to**: Acceptance Scenarios 1–5 of User Story 1

### Steps

1. **Open two browser tabs side by side**:
   - Tab A (Alice): `http://localhost:5173` → log in as Alice
   - Tab B (Bob): `http://localhost:5173` → log in as Bob

2. **Alice opens a conversation with Bob**:
   - Navigate to Alice's chat view → select Bob from user list
   - **Expected**: Alice's client silently fetches Bob's prekey bundle (`GET /api/v1/prekeys/{bobId}` returns 200)
   - **Expected**: X3DH key agreement completes silently (no visible prompt)
   - **Expected**: A **Safety Number screen** appears showing a 60-digit code (e.g., `12345 67890 11111 22222 33333 44444`)
   - **Expected**: Message input field is **disabled / grayed out** with a lock icon

3. **Verify Safety Number out-of-band**:
   - Alice and Bob compare the safety numbers shown in each tab — they must match exactly
   - Alice clicks **"I've verified this number"**
   - **Expected**: Message input is now **enabled**

4. **Alice sends "Hello Bob!"**:
   - Alice types `Hello Bob!` and presses Send
   - **Expected (Tab A)**: Message appears in Alice's chat with a `Sent` indicator
   - **Expected (Tab B)**: Bob's chat shows `Hello Bob!` in **plaintext** (decrypted)
   - **Expected**: Delivery round-trip ≤ 200 ms (visible near-instantaneous)

5. **Verify server stores only ciphertext**:
   ```bash
   # Query MongoDB delivery_queue (should be empty — message delivered immediately)
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.delivery_queue.find().pretty()"
   # Expected: empty cursor (delivered, entry removed)

   # Confirm no plaintext in any collection
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.getCollectionNames().forEach(c => print(c, db[c].countDocuments({plaintext: {$exists: true}})))"
   # Expected: 0 for all collections
   ```

### Expected Outcome
- [x] Safety number blocks input until confirmed (FR-013, AC-1)
- [x] Message appears decrypted on Bob's screen (FR-006, AC-2)
- [x] Server DB contains only ciphertext (FR-008, SC-005)
- [x] Delivery acknowledgement arrives within 200 ms (SC-001, AC-4)

---

## Scenario 2 — Offline Message Delivery (US-2, P2)

**Maps to**: Acceptance Scenarios 1–4 of User Story 2

### Steps

1. **Take Bob offline**:
   - In Tab B (Bob): disable network (DevTools → Network → Offline) or close the tab

2. **Alice sends 3 messages while Bob is offline**:
   - Alice types and sends: `Message 1`, `Message 2`, `Message 3`
   - **Expected (Tab A)**: Each message shows `Sent` status (queued on server)

3. **Verify messages are queued in MongoDB**:
   ```bash
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.delivery_queue.find({recipientId: 'bob-test-uuid'}).sort({enqueuedAt:1}).pretty()"
   # Expected: 3 documents, all with opaque encryptedPayload (no plaintext)
   ```

4. **Bob reconnects (within 7 days)**:
   - Re-enable network in Tab B (or reopen tab) → client reconnects via WebSocket/STOMP
   - **Expected**: Server flushes all 3 queued entries in chronological order
   - **Expected**: Bob sees `Message 1`, `Message 2`, `Message 3` in correct order within 5 seconds (SC-003)
   - **Expected**: `delivery_queue` entries are deleted after confirmed delivery

5. **Test 7-day TTL expiry** (use time-warp or TTL override in test environment):
   ```bash
   # Artificially expire Bob's queued messages by backdating enqueuedAt
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.delivery_queue.updateMany({recipientId:'bob-test-uuid'}, {\$set:{enqueuedAt: new Date(Date.now() - 8*24*60*60*1000)}})"

   # Wait up to 60 s for MongoDB TTL background job to fire
   sleep 65

   # Confirm entries are purged
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.delivery_queue.countDocuments({recipientId:'bob-test-uuid'})"
   # Expected: 0
   ```
   - Reconnect Bob → **Expected**: Session expired notice shown in UI (FR-004, AC-4)

### Expected Outcome
- [x] Messages queue server-side while Bob is offline (AC-1)
- [x] Messages delivered in order within 5 s on reconnect (SC-003, AC-2)
- [x] TTL-expired entries purged; expiry notice shown on reconnect (FR-004, AC-4)

---

## Scenario 3 — Perfect Forward Secrecy (US-3, P2)

**Maps to**: Acceptance Scenarios 1–2 of User Story 3

### Steps

1. **Alice and Bob exchange 10 messages** (alternating back and forth to advance both ratchet chains)

2. **Capture ratchet state after message 10**:
   - In browser DevTools (Tab A or B): open Application → IndexedDB → `ConversationSession`
   - Export the `ratchetState` field (serialised binary)

3. **Attempt to decrypt message 5 using the captured ratchet state**:
   - Use the test utility script:
     ```bash
     node scripts/test-pfs-check.js \
       --ratchet-state <base64-state-at-msg-10> \
       --ciphertext <base64-ciphertext-of-msg-5>
     # Expected output: "Decryption FAILED — PFS confirmed"
     ```

4. **Verify each message used a unique key**:
   - The test utility logs the message key derived for each message
   - **Expected**: All 10 message keys are distinct

### Expected Outcome
- [x] Each message uses a different encryption key (FR-005, AC-1)
- [x] Ratchet state at message N cannot decrypt any message < N (AC-2)

---

## Scenario 4 — Session Recovery After Key Desync (US-4, P3)

**Maps to**: Acceptance Scenarios 1–3 of User Story 4

### Steps

1. **Alice and Bob are in an active conversation**

2. **Simulate Bob reinstalling** (clear his session state):
   - In Tab B DevTools: Application → IndexedDB → right-click `ConversationSession` → clear
   - Refresh Tab B

3. **Alice sends a new message**:
   - **Expected (Tab B)**: Bob's client cannot decrypt → shows `"This message could not be decrypted"` placeholder (FR-009, AC-1)
   - **Expected**: Bob's client automatically sends `session.resync` STOMP event to Alice

4. **Observe automatic recovery**:
   - **Expected (Tab A)**: Alice's client receives `session.resync` event, fetches Bob's new key bundle, performs new X3DH
   - **Expected**: Both clients show new Safety Number screen — both must re-verify

5. **After safety number re-verified, Alice sends another message**:
   - **Expected (Tab B)**: Bob receives and decrypts the new message successfully (AC-3, SC-006)
   - **Expected**: No further manual action needed from either user

### Expected Outcome
- [x] Decrypt failure shows placeholder, not an error crash (FR-009, AC-1)
- [x] Resync completes automatically within one round-trip (SC-006, AC-2)
- [x] Subsequent messages flow normally after re-verification (AC-3)

---

## Scenario 5 — One-Time Prekey Replenishment (US-5, P3)

**Maps to**: Acceptance Scenarios 1–2 of User Story 5

### Steps

1. **Exhaust Alice's OTP pool**:
   ```bash
   # Force pool size to 0 in MongoDB
   docker exec -it mongodb mongosh chatmessage \
     --eval "db.users.updateOne({userId:'alice-test-uuid'}, {\$set:{oneTimePrekeys:[], prekeyPoolSize:0}})"
   ```

2. **Trigger a session initiation to Alice** (Charlie initiates a new conversation):
   ```bash
   # Or use curl to hit the prekey endpoint:
   curl -H "Authorization: Bearer <charlie-token>" \
     http://localhost:8080/api/v1/prekeys/alice-test-uuid
   # Expected response: oneTimePrekey is null (graceful fallback)
   ```

3. **Observe server sending PREKEYS_LOW**:
   - **Expected**: Server publishes to `/topic/prekeys.low.alice-test-uuid`
   - **Expected (Tab A — Alice's client)**: Within 30 seconds, Alice's client generates and uploads 100 new OTP keys

4. **Verify pool restored**:
   ```bash
   # Query pool size via API
   curl -H "Authorization: Bearer <alice-token>" \
     http://localhost:8080/api/v1/prekeys/pool-size
   # Expected: { "poolSize": 100 }
   ```

### Expected Outcome
- [x] Server sends PREKEYS_LOW when pool is 0 (FR-011, AC-1)
- [x] Client auto-replenishes within 30 s, no user action needed (SC-008, AC-2)

---

## Performance Spot-Checks

These are not full load tests — they verify the feature meets its performance goals in the dev environment.

### Latency check (SC-001)

```bash
# Browser DevTools → Network tab
# Filter by WebSocket frames
# Time from Alice's SEND frame to Bob receiving the MESSAGE frame:
# Expected: <= 200 ms under local loopback
```

### Crypto timing check (SC-002)

```javascript
// Run in browser console (Tab A)
const start = performance.now();
await cryptoWorker.encrypt("A".repeat(5000));
console.log("Encrypt time:", performance.now() - start, "ms");
// Expected: <= 15 ms
```

### Offline queue flush check (SC-003)

- Send 100 messages to offline Bob
- Reconnect Bob, start timer
- Expected: All 100 messages decrypted and rendered within 5 seconds

---

## Troubleshooting

| Symptom | Likely Cause | Fix |
|---|---|---|
| Safety number mismatch between tabs | Identity keys were regenerated; re-run seed script | `./scripts/seed-test-accounts.sh --reset` |
| Messages not queuing in MongoDB | Bob's WebSocket is still connected despite offline DevTools | Fully close Tab B, then test |
| PREKEYS_LOW not received | Alice's client not subscribed to `/topic/prekeys.low.*` | Check STOMP subscription in browser WS inspector |
| Decrypt fails after resync | Ratchet state in IndexedDB not cleared properly | Clear IndexedDB fully in DevTools and refresh |
| TTL entries not purging | MongoDB TTL job runs every 60 s | Wait up to 60 s after backdating `enqueuedAt` |
