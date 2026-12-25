import { expect, test } from '@playwright/test';
import {
  buy,
  expectOrder,
  openAsAdmin,
  orchestrator,
  pay,
  payment,
  paymentId,
  PRODUCT,
  stock,
} from './shop.js';

test('an order is paid, shipped and refunded, and its payment goes with it', async ({
  page,
  browser,
}) => {
  const order = await buy(page, 'Approved');
  await expectOrder(page, 'Thank you: your order is paid');

  const admin = await openAsAdmin(browser, order);
  const number = await admin.getByRole('heading', { level: 1 }).innerText();
  const id = await paymentId(admin);
  const api = await orchestrator();
  expect(await payment(api, id)).toMatchObject({ reference: number, status: 'Authorized' });

  await admin.getByRole('button', { name: 'Ship', exact: true }).click();
  await admin.getByRole('button', { name: 'Ship and take the payment' }).click();
  await expect(admin.getByRole('status')).toHaveText(/The order shipped/);
  expect((await payment(api, id)).status).toBe('Captured');
  await page.reload();
  await expectOrder(page, 'Your order shipped');

  await admin.getByRole('button', { name: 'Refund' }).click();
  await admin.getByLabel(/^Amount/).fill('1500.50');
  await admin.getByRole('button', { name: 'Refund' }).click();
  await expect(admin.getByRole('status')).toHaveText(/The refund was made/);
  expect(await payment(api, id)).toMatchObject({
    status: 'PartiallyRefunded',
    refundedAmount: 150050,
  });
  await page.reload();
  await expect(page.getByText(/ARS\s1,500\.50 went back to your card/)).toBeVisible();

  // The form offers everything that is left.
  await admin.getByRole('button', { name: 'Refund' }).click();
  await admin.getByRole('button', { name: 'Refund' }).click();
  await expect(admin.getByRole('status')).toHaveText(/The refund was made/);
  await expect(admin.getByRole('button', { name: 'Refund' })).toHaveCount(0);
  expect((await payment(api, id)).status).toBe('Refunded');
  await page.reload();
  await expectOrder(page, 'This order was refunded');
});

test('cancelling an order releases its money and its stock', async ({ page, browser, request }) => {
  const before = await stock(request);
  const order = await buy(page, 'Approved');
  await expectOrder(page, 'Thank you: your order is paid');
  expect(await stock(request)).toBe(before - 1);

  const admin = await openAsAdmin(browser, order);
  await admin.getByRole('button', { name: 'Cancel order' }).click();
  await admin.getByRole('button', { name: 'Cancel the order' }).click();
  await expect(admin.getByRole('status')).toHaveText(/The order was cancelled/);

  expect((await payment(await orchestrator(), await paymentId(admin))).status).toBe('Voided');
  expect(await stock(request)).toBe(before);
  await page.reload();
  await expectOrder(page, 'This order was cancelled');
});

test('a payment voided in the orchestrator reaches the store by webhook', async ({
  page,
  browser,
  request,
}) => {
  const before = await stock(request);
  const order = await buy(page, 'Approved');
  await expectOrder(page, 'Thank you: your order is paid');
  const id = await paymentId(await openAsAdmin(browser, order));

  // As from the orchestrator's panel. The store never asks about an order that is paid: only the signed webhook
  // can tell it.
  const voided = await (await orchestrator()).post(`/api/v1/payments/${id}/void`);
  expect(voided.status()).toBe(200);

  await expect
    .poll(async () => (await (await request.get(`/api/v1/orders/${order}`)).json()).status, {
      timeout: 45_000,
    })
    .toBe('cancelled');
  expect(await stock(request)).toBe(before);
  await page.reload();
  await expectOrder(page, 'This order was cancelled');
});

test('a processor that is down is replaced by another, and the customer never notices', async ({
  page,
  browser,
}) => {
  const order = await buy(page, 'Failover');
  await expectOrder(page, 'Thank you: your order is paid');

  const id = await paymentId(await openAsAdmin(browser, order));
  const { attempts } = await payment(await orchestrator(), id);
  expect(attempts.map(({ outcome }) => outcome)).toEqual(['Unavailable', 'Approved']);
  expect(attempts[0]?.processor).not.toBe(attempts[1]?.processor);
});

test('a payment with no answer in time is confirmed later, on the open page', async ({ page }) => {
  // The orchestrator looks into unknown payments once a minute.
  test.setTimeout(240_000);
  const order = await buy(page, 'Timeout');
  await expectOrder(page, 'Your payment is being confirmed');

  await expectOrder(page, 'Thank you: your order is paid', 180_000);

  expect(new URL(page.url()).pathname).toBe(`/orders/${order}`);
});

test('a declined card charges nothing, and the customer tries another', async ({
  page,
  request,
}) => {
  const before = await stock(request);
  const declined = await buy(page, 'Insufficient funds');
  await expectOrder(page, 'The payment did not go through');
  expect(await stock(request)).toBe(before);

  await page.getByRole('link', { name: 'Try another card' }).click();
  await expect(page.getByLabel('Full name')).toHaveValue('Ada Lovelace');
  const paid = await pay(page, 'Approved');

  await expectOrder(page, 'Thank you: your order is paid');
  expect(paid).not.toBe(declined);
  expect(await stock(request)).toBe(before - 1);
});

test.describe('with a browser in Spanish', () => {
  test.use({ locale: 'es-AR' });

  test('the store is in Spanish, its products too, until the customer changes it', async ({
    page,
  }) => {
    await page.goto('/?category=processors');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Procesadores');
    await expect(page).toHaveTitle('Procesadores · PC Parts Store');
    await expect(page.locator('html')).toHaveAttribute('lang', 'es');

    await page.goto(`/products/${PRODUCT}`);
    await expect(page.getByRole('heading', { name: 'Especificaciones' })).toBeVisible();
    await expect(page.getByText('Núcleos', { exact: true })).toBeVisible();
    await expect(page.getByText(/^\s*\$\s899\.999,00\s*$/)).toBeVisible();

    await page.getByRole('button', { name: 'English' }).click();
    await expect(page.getByRole('heading', { name: 'Specifications' })).toBeVisible();
    await expect(page.getByText('Cores', { exact: true })).toBeVisible();
    await expect(page.getByText(/^\s*ARS\s899,999\.00\s*$/)).toBeVisible();

    await page.reload();
    await expect(page.getByRole('heading', { name: 'Specifications' })).toBeVisible();
  });
});
