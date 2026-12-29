# Inventory API

For the teams building apps on this service. Everything is JSON, and all times are in UTC. When running locally, the service is at `http://localhost:8080`.

## Three rules to get right

1. **Send `X-User-Id` with every change.** It's saved in the stock history as the person who made the change. It isn't a login: the service trusts whatever you send.
2. **Receiving stock: make one `requestKey` per delivery, and reuse it when retrying.** Use a random ID, such as `crypto.randomUUID()`. A new key on a retry would count the delivery twice.
3. **Correcting stock: send the `version` you got when the user loaded the stock.** Don't fetch a newer one just before sending, or the user could overwrite a change they never saw.

## Endpoints

| Action | Request |
|---|---|
| [Create a product](#create-a-product) | `POST /v1/products` |
| [Rename a product](#rename-a-product) | `PUT /v1/products/{productId}` |
| [See stock](#see-stock) | `GET /v1/products/{productId}/stock` or `GET /v1/products/by-sku/{sku}/stock` |
| [Receive stock](#receive-stock) | `POST /v1/products/{productId}/receipts` |
| [Correct stock](#correct-stock) | `POST /v1/products/{productId}/corrections` |
| [View stock history](#view-stock-history) | `GET /v1/products/{productId}/stock-history` |

### Create a product

```
POST /v1/products
{ "sku": "HAMMER-01", "name": "Small hammer" }
```

| Field | Rules |
|---|---|
| `sku` | Required. 1 to 64 letters, numbers or dashes. Saved in capitals, so `hammer-01` and `HAMMER-01` are the same product. |
| `name` | Required. Up to 200 characters. |

Returns 201. Stock starts at 0.

```json
{
  "productId": 1,
  "sku": "HAMMER-01",
  "name": "Small hammer",
  "createdAt": "2026-12-29T20:57:34.268012Z",
  "updatedAt": "2026-12-29T20:57:34.268012Z"
}
```

If you retry because you got no reply, `SKU_ALREADY_EXISTS` may mean the first attempt worked.

### Rename a product

```
PUT /v1/products/1
{ "name": "Claw hammer" }
```

Returns 200 with the product, in the same format as above. The SKU can't be changed.

### See stock

Use the SKU after a scan, and the `productId` from the response after that.

```
GET /v1/products/by-sku/HAMMER-01/stock
GET /v1/products/1/stock
```

Both return 200:

```json
{
  "productId": 1,
  "stockCount": 10,
  "version": 1,
  "lastUpdated": "2026-12-29T20:57:34.373818Z"
}
```

URL-encode the SKU, because a scanned label may contain anything. Labels that aren't one of our SKUs return `PRODUCT_NOT_FOUND`.

### Receive stock

```
POST /v1/products/1/receipts
{
  "quantity": 10,
  "requestKey": "6f1c2a9e-0f0b-4c55-9d0e-3b1f7a2c8d41",
  "reason": "Morning delivery"
}
```

| Field | Rules |
|---|---|
| `quantity` | Required. A whole number from 1 to 1,000,000. |
| `requestKey` | Required. Up to 100 characters, and unique to this delivery. |
| `reason` | Optional. Up to 500 characters. Defaults to "Received stock". |

Returns 200 with the updated stock, in the same format as [See stock](#see-stock).

If you get no reply or a 500, send the same request again with the same key. It's counted once, however many times you send it.

### Correct stock

```
POST /v1/products/1/corrections
{ "newCount": 8, "reason": "Two were broken", "version": 1 }
```

| Field | Rules |
|---|---|
| `newCount` | Required. The count on the shelf, not the difference. A whole number, 0 or more. |
| `reason` | Required. Up to 500 characters. |
| `version` | Required. The version from when the user loaded the stock. |

Returns 200 with the updated stock, in the same format as [See stock](#see-stock).

If anything changed the stock since the user loaded it, you get `STOCK_VERSION_CONFLICT` and nothing is saved. Load the stock again and ask the user to check the count.

If you get no reply, load the stock again before retrying, because the correction may already have been saved.

### View stock history

```
GET /v1/products/1/stock-history?page=0&size=50
```

`page` starts at 0. `size` can be 1 to 100, and defaults to 50. Returns 200, newest first:

```json
{
  "entries": [
    {
      "historyId": 3,
      "movementType": "CORRECTED",
      "quantityChange": -2,
      "resultingCount": 8,
      "reason": "Two were broken",
      "changedBy": "sam",
      "createdAt": "2026-12-29T20:57:34.398476Z"
    }
  ],
  "page": 0,
  "size": 50,
  "hasMore": true
}
```

`movementType` is `PRODUCT_CREATED`, `RECEIVED` or `CORRECTED`. Keep asking for the next page while `hasMore` is true.

## Errors

Every error has the same format. `field` is only there when one field is at fault.

```json
{
  "code": "STOCK_VERSION_CONFLICT",
  "message": "The stock count changed after you loaded it. Reload and check again.",
  "field": "version"
}
```

Use `code` in your app, never `message`, because the wording may change.

**Show the user what to do**

| Code | Status | What the user should do |
|---|---|---|
| `PRODUCT_NOT_FOUND` | 404 | Check the scanned code |
| `INVALID_PRODUCT` | 400 | Fix the SKU or name (see `field`) |
| `SKU_ALREADY_EXISTS` | 409 | Use the existing product, or a different SKU |
| `INVALID_QUANTITY` | 400 | Fix the quantity |
| `INVALID_COUNT` | 400 | Fix the count |
| `REASON_REQUIRED` | 400 | Enter a reason |
| `REASON_TOO_LONG` | 400 | Shorten the reason |
| `STOCK_VERSION_CONFLICT` | 409 | Reload the stock and check the count again |

**Fix your app**

| Code | Status | What went wrong |
|---|---|---|
| `USER_ID_REQUIRED` | 400 | `X-User-Id` is missing, blank or over 100 characters |
| `REQUEST_KEY_REQUIRED` | 400 | `requestKey` is missing, blank or over 100 characters |
| `REQUEST_KEY_REUSED` | 409 | This key was already used for a different product or quantity |
| `VERSION_REQUIRED` | 400 | `version` is missing |
| `INVALID_REQUEST` | 400 | The request couldn't be read, or a value isn't allowed |
| `ENDPOINT_NOT_FOUND` | 404 | The path is wrong |
| `METHOD_NOT_ALLOWED` | 405 | The path is right, but the method is wrong |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | The body wasn't sent as `application/json` |

`INTERNAL_ERROR` (500) means something went wrong on our side. The details are in our logs.

## Changes to this API

- We may add endpoints, optional request fields, response fields and error codes at any time. Ignore fields you don't know, and handle unknown codes by their status.
- To rename a field, we'll return both names, announce a removal date, and remove the old one once every team confirms it has switched.
