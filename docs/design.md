# Position Book API

## Problem Summary

The bank needs to know the total quantity of each traded security held in each trading account at any point in time, and this changes every time a trade event (buy, sell or cancel) arrives. This application exposes REST APIs to submit those trade events and to retrieve the current position, along with its trade events, for a trading account and security.

## API Endpoints

| Method | Path | Description |
|---|---|---|
| POST | `/api/positionbook/v1/events` | Processes trade events (BUY, SELL or CANCEL). The body is a list, so one request can carry a single event or a list of events, applied in the order given. |
| GET | `/api/positionbook/v1/positions/{account}/{security}` | Returns the current quantity for the trading account and security, along with the trade events behind it. |

**Example POST body**

```json
{
  "events": [
    { "id": 1, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 100 },
    { "id": 1, "type": "CANCEL", "account": "ACC1", "security": "SEC1", "quantity": 0 },
    { "id": 2, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 5 }
  ]
}
```

**Example GET response**

```json
{
  "account": "ACC1",
  "security": "SEC1",
  "quantity": 5,
  "events": [
    { "id": 1, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 100 },
    { "id": 1, "type": "CANCEL", "account": "ACC1", "security": "SEC1", "quantity": 0 },
    { "id": 2, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 5 }
  ]
}
```