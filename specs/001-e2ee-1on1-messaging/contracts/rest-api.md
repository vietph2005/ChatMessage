# REST API Contract: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-21
**Base URL**: `/api/v1`
**Auth**: All endpoints require a valid Bearer JWT (`Authorization: Bearer <token>`).
**Error format**: All errors follow the standard envelope below.

---

## Standard Error Envelope

```json
{
  "status": 400,
  "errorCode": "DOMAIN_ERROR_CODE",
  "message": "Human-readable description",
  "traceId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "timestamp": "2026-08-21T15:30:00Z"
}
```

> Server stack traces are **never** included (Constitution Principle IV).

---

## Endpoints

---

### GET `/prekeys/{userId}`

**Purpose**: Fetch a prekey bundle for `userId` to initiate an X3DH session.
One One-Time Prekey (OTP) is atomically consumed and removed from the pool.
If no OTP keys remain, the bundle is returned with `oneTimePrekey: null` (fallback to Signed Prekey only).

**Request**

```
GET /api/v1/prekeys/{userId}
Authorization: Bearer <token>
```

| Path param | Type | Description |
|---|---|---|
| `userId` | UUID string | The target user whose prekey bundle is being fetched |

**Response `200 OK`**

```json
{
  "userId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "identityPublicKey": "<base64-curve25519-public-key>",
  "signedPrekey": {
    "id": 42,
    "publicKey": "<base64-curve25519-public-key>",
    "signature": "<base64-ed25519-signature>"
  },
  "oneTimePrekey": {
    "id": 7,
    "publicKey": "<base64-curve25519-public-key>"
  }
}
```

> `oneTimePrekey` is `null` when the pool is exhausted (graceful degradation).

**Error cases**

| Status | errorCode | Condition |
|---|---|---|
| 404 | `USER_NOT_FOUND` | `userId` does not exist |
| 403 | `FORBIDDEN` | Caller is not authorised |

---

### POST `/prekeys`

**Purpose**: Upload a batch of new One-Time Prekeys (OTPs) after receiving a `PREKEYS_LOW` signal.
Also used at initial registration to populate the pool.

**Request**

```
POST /api/v1/prekeys
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{
  "oneTimePrekeys": [
    { "id": 101, "publicKey": "<base64>" },
    { "id": 102, "publicKey": "<base64>" }
  ]
}
```

| Field | Type | Constraint |
|---|---|---|
| `oneTimePrekeys` | Array | 1–100 items per request |
| `oneTimePrekeys[].id` | Integer | Must be unique across all existing IDs for this user |
| `oneTimePrekeys[].publicKey` | String (Base64) | 32-byte Curve25519 public key, Base64-encoded |

**Response `201 Created`**

```json
{
  "uploaded": 100,
  "totalPoolSize": 100
}
```

**Error cases**

| Status | errorCode | Condition |
|---|---|---|
| 400 | `INVALID_PREKEY_BATCH` | Batch is empty, exceeds 100, or contains duplicate IDs |
| 409 | `PREKEY_ID_CONFLICT` | An OTP key ID already exists for this user |

---

### PUT `/prekeys/signed`

**Purpose**: Rotate the Signed Prekey. Should be called periodically (e.g. weekly) by the client.

**Request**

```
PUT /api/v1/prekeys/signed
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{
  "signedPrekey": {
    "id": 43,
    "publicKey": "<base64-curve25519-public-key>",
    "signature": "<base64-ed25519-signature-over-publicKey>"
  }
}
```

**Response `200 OK`**

```json
{
  "signedPrekeyId": 43,
  "updatedAt": "2026-08-21T15:30:00Z"
}
```

**Error cases**

| Status | errorCode | Condition |
|---|---|---|
| 400 | `INVALID_SIGNATURE` | Signature does not verify against the user's identity public key |
| 400 | `STALE_PREKEY_ID` | Supplied ID is less than or equal to the current signed prekey ID |

---

### GET `/prekeys/pool-size`

**Purpose**: Query the caller's current OTP pool size. Used by the client on startup to decide if replenishment is needed.

**Response `200 OK`**

```json
{
  "poolSize": 47
}
```

---

### POST `/receipts`

**Purpose**: Send a delivery or read receipt for a specific payload.
Receipt contains **no** message content (FR-012).

**Request**

```
POST /api/v1/receipts
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{
  "payloadId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "recipientId": "alice-user-uuid",
  "type": "DELIVERED",
  "timestamp": "2026-08-21T15:30:00.123Z"
}
```

| Field | Type | Values |
|---|---|---|
| `payloadId` | UUID | ID of the `EncryptedMessagePayload` being acknowledged |
| `recipientId` | UUID | Sender of the original message (who should receive this receipt) |
| `type` | Enum | `DELIVERED` or `READ` |
| `timestamp` | ISO-8601 DateTime | When the event occurred on the recipient device |

**Response `202 Accepted`** — server relays receipt via STOMP; no body.

**Error cases**

| Status | errorCode | Condition |
|---|---|---|
| 400 | `INVALID_RECEIPT_TYPE` | Unknown `type` value |
| 404 | `PAYLOAD_NOT_FOUND` | No payload matches `payloadId` (already delivered or expired) |
