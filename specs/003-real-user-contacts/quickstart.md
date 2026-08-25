# Quickstart Guide: Real Users Directory & Live Contact List

This guide outlines the verification scenarios to confirm that only real registered users appear in the application, the 2-tab navigation operates correctly, and real-time presence indicators reflect active sessions.

## Prerequisites

1. MongoDB running locally on `mongodb://localhost:27017/chatmessagedb`
2. Redis running locally on `localhost:6379`
3. Backend running on `http://localhost:8080`
4. Frontend running on `http://localhost:5173`

---

## Verification Scenario 1: Directory Listing on Login (No Mock Users)

1. Register two new accounts:
   - User 1: `alice@example.com` (Name: "Alice Wonderland")
   - User 2: `bob@example.com` (Name: "Bob Builder")
2. Log into the app as **Alice**.
3. Inspect the sidebar:
   - Notice the two tabs: **"Gần đây" (Recent Chats)** and **"Danh bạ" (All Users)**.
   - Switch to the **"Danh bạ"** tab.
4. **Assert**:
   - Bob Builder (`bob@example.com`) is displayed in the list with his name and avatar.
   - Alice does **not** see herself in the list.
   - There are **no fake mock users** (e.g. sample hardcoded contacts) displayed anywhere in the UI.

---

## Verification Scenario 2: Instant Real-Time Search

1. While logged in as Alice, click the search bar at the top of the sidebar.
2. Type `bob`.
3. **Assert**:
   - Bob Builder appears in the search dropdown/results list with `< 300ms` response.
   - Typing a nonexistent string like `unknown999` shows: *"Không tìm thấy người dùng nào khớp với 'unknown999'"*.

---

## Verification Scenario 3: Initiating Conversation & Recent Chats Persistence

1. Click on **Bob Builder** from the "Danh bạ" tab or search results.
2. **Assert**:
   - The central chat pane loads a 1-on-1 conversation with Bob.
   - The "Gần đây" tab automatically registers Bob Builder at the top of the recent list.
3. Refresh the browser page (`F5`).
4. **Assert**:
   - Bob Builder remains in the "Gần đây" tab.
   - Selecting Bob re-opens the active chat seamlessly.

---

## Verification Scenario 4: Real-Time Online/Offline Presence

1. Open an Incognito/Private browser window and log in as **Bob**.
2. In Alice's window, observe Bob's avatar in the "Danh bạ" tab and "Gần đây" tab.
3. **Assert**:
   - Bob's presence indicator changes to green (**Online**).
4. Log out or close Bob's browser window.
5. In Alice's window, observe Bob's presence indicator.
6. **Assert**:
   - Within 1-2 seconds, Bob's presence indicator turns gray (**Offline**).
