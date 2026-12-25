# Product: PC Parts Store

What the store does and the business rules it must respect. The reasoning behind each technical choice lives in [`DECISIONS.md`](DECISIONS.md).

## The problem

An online store does not move money itself: it asks a payments provider to. The hard part of selling online is keeping the store's records true to what the provider did:

- **A retried purchase must not charge twice.** Networks time out, people click twice, pages reload.
- **The provider's answer can come late.** A payment can stay unknown for a while; its outcome arrives later, as a webhook.
- **A webhook is only a request from the internet.** It must be proven to come from the provider, and it can arrive twice or out of order.
- **Orders and payments must agree.** An order is shipped only when its money is held, a cancelled order releases it, and a returned item gives the money back.

This store sells computer components and takes its payments through the [payment orchestrator](https://github.com/GabiAntico/payment-orchestrator), as one of its merchants (D-001, D-011).

## Actors

| Actor                     | What it does                                                                                       |
| ------------------------- | -------------------------------------------------------------------------------------------------- |
| **Customer**              | Browses the catalog, fills a cart, checks out with a test card and follows the order.              |
| **Store admin**           | Signs in to the back office: ships, cancels and refunds orders.                                     |
| **Payment orchestrator**  | Authorizes, captures, voids and refunds the store's payments, and sends signed webhooks.           |

## Catalog

- **Products** belong to a category: processors, graphics cards, motherboards, memory, storage, power supplies, cases and cooling.
- Each product has a name, a brand, a short description, its main specifications (such as cores, memory size or wattage), a price and the units in stock.
- **Prices are in Argentine pesos (ARS)**, the store's only currency. ARS is accepted by two of the orchestrator's processors, so a processor that is down fails over to the other one.
- **Browsing:** every product, or one category's, 12 to a page, by brand (then name) or by price. A product card shows its brand, its name, its first three specifications, its price and its stock: "In stock", "Only N left" (3 or fewer) or "Out of stock". A product's page lists every specification.
- **The way back is always on screen:** the header stays in place with a link to the whole catalog, and every other page starts with "Back to the catalog", which returns to the list as the customer left it: its category, order and page (D-028).

## Languages

- **The store speaks English and Spanish** (as written in Argentina). Every text of the catalog, the test cards and the pages, back office included, is in both; one is never missing (D-029).
- **It opens in the browser's language,** or in English when the browser asks for neither. The switch in the header, "ES | EN", changes it on any page without losing what was typed, and the browser remembers it.
- **Amounts and dates are written as each language does:** "$ 899.999,00" and "ARS 899,999.00".
- **Not translated:** a product's name, which is its maker's; an order's data, which its customer wrote; and the API's error details, which are for developers. The pages explain errors from their `code`.

## Money

- **Amounts are `long` minor units plus an ISO 4217 currency**, as in the orchestrator: ARS 1,250,000.50 is `125000050` with `ARS`. Never `double`, `float` or `BigDecimal` amounts in the domain.
- An order's total is the sum of its lines (unit price × quantity), with the prices of the moment it was placed.

## Cart and checkout

1. The cart holds products and quantities: 1 to 10 units of each, up to 50 products. It lives in the browser, with no account, and **the backend prices it**: the catalog's current price and stock decide every line. A line beyond the stock, out of stock or no longer sold is marked and left out of the total, and checkout needs every line available.
2. **Checkout creates the order** with the customer's name, email and shipping address (in Argentina), and **reserves its stock**. The checkout page chooses the order's id when it opens, so placing it twice (a double click, a retry) is one order and one payment (D-019). Each order has a number for people, such as `PCPS-001001`.
3. The customer **chooses a test card** from a list ("Approved", "Insufficient funds", "Processor down", "Timeout"…), each one a `tok_*` token of the orchestrator. The page says these are test cards. Where Mercado Pago is set up, a card entered in its form is accepted too (see "Mercado Pago, in test mode").
4. The store **asks the orchestrator to authorize the payment**, with the order's number as its `reference` and an `Idempotency-Key` derived from the order (D-011). The money is held, not taken: it is captured when the order ships.
5. **One payment per order.** When the orchestrator does not answer, the order awaits its payment, and placing it again asks again with the same key, which never charges twice. When it refuses the request, no payment exists, and the order fails at once. After a declined or failed payment, the customer tries another card with a new order; the cart is still there.
6. **The cart is emptied once the order is placed**, unless the payment failed; then "Try another card" opens the checkout again with the same details (D-020).
7. **The order page follows an order that waits for its payment**: it reads the order again every 5 seconds, for up to 10 minutes, and shows how it ended without a reload. A check that fails changes nothing on the page; "Check again" or "Try the payment again" are still there (D-021).

## Mercado Pago, in test mode

With the public key of Mercado Pago's **test** credentials (`MERCADOPAGO_PUBLIC_KEY`), the checkout also takes a card entered in Mercado Pago's own form (D-031). **No money moves:** it is for its test cards only. Without the key the store does not offer it.

- **It is one more choice next to the test cards.** The number, the date and the code are typed in Mercado Pago's own frames, inside the checkout page; the name on the card and the holder's DNI, next to them. The page says never to enter a real card, and links to Mercado Pago's test cards.
- **Credit cards only, in one payment.** The form says so when the number is of any other.
- **The card's number, date and code never reach the store.** Mercado Pago gives the browser a one-use token for them, and the store keeps only that token and the card's brand.
- **The payment goes through the orchestrator,** as every other: it needs a version with Mercado Pago, and the access token of the same credentials set there (`MERCADOPAGO_ACCESS_TOKEN`). The store never has that token.
- **It must ship within 5 days:** Mercado Pago holds the money for that long. Then the authorization expires.

## Order lifecycle

| Order status         | Payment                                   | Meaning                                                                                  |
| -------------------- | ----------------------------------------- | ---------------------------------------------------------------------------------------- |
| `AwaitingPayment`    | being created                             | The order exists; the orchestrator has not answered its payment yet.                     |
| `PaymentPending`     | `Unknown`                                 | The processor did not answer. The store waits for the webhook, never creates another payment. |
| `Paid`               | `Authorized`                              | The money is held. The order can be shipped or cancelled.                                |
| `PaymentFailed`      | `Declined` or `Failed`                    | No money was held. The stock is released; the customer can try another card.            |
| `Shipped`            | `Captured`                                | The admin shipped it, and the money was taken.                                           |
| `Cancelled`          | `Voided` (or `Expired`)                   | Cancelled before shipping: the hold is released, and so is the stock.                   |
| `PartiallyRefunded`  | `PartiallyRefunded`                       | Part of a shipped order was given back.                                                  |
| `Refunded`           | `Refunded`                                | All of it was given back.                                                                |

- **An order only moves forward** along this table. An event that would move it back is ignored, and the store asks the orchestrator for the payment instead.
- **Stock** is reserved at checkout, released when the payment fails or the order is cancelled, and kept when it ships.

## Webhooks

- The orchestrator sends every payment event to the store's endpoint, signed with the endpoint's secret (Standard Webhooks).
- The store **rejects** a request whose signature is wrong or whose timestamp is more than 5 minutes away, and **answers 2xx quickly** to every valid one, so the orchestrator does not retry it.
- **Each event is applied once:** its `webhook-id` is stored in an inbox, and a repeated delivery is acknowledged without being applied again.
- **Events arrive in any order.** Each carries its number for the payment (1, 2, 3…): an older one changes nothing, and a newer one moves the order forward, even past a step whose event has not arrived. When an event contradicts the order (an authorized payment for an order whose payment failed), the store asks the orchestrator for the payment and follows it, or keeps it as a conflict for a person; if the orchestrator cannot be asked, the event is answered `503` and delivered again.
- **An event the store cannot apply now** (no secret set, the order changing at that moment) is answered `503`: the orchestrator delivers it again later.
- **The store asks again on its own.** Every minute, it asks the orchestrator, with the same key, about orders that have waited a minute or more for an answer or with an unknown payment. A customer who closed the tab still gets the order paid, or failed with its stock back (D-021).

## Back office

- **Only the signed-in admin sees it.** There is one admin, set in the backend's environment; without a password the back office is off. The session ends after an hour without use, or when the store restarts. After 5 failed sign-ins in 5 minutes, an address waits until they end (D-022).
- The order list, newest first, filtered by status, or by the ones with money to release.
- From an order: **ship** (captures the payment), **cancel** (voids it), **refund** part or all of a shipped order. Each action is idempotent: sending it twice does it once. The payment changes first, in the orchestrator, and the order follows it; when the orchestrator does not confirm, nothing is assumed and the admin tries again (D-023). An order that failed or was cancelled while its payment holds money is marked, and the admin releases that money (D-024).
