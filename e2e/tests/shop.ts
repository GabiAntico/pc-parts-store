import { APIRequestContext, Browser, expect, Page, request } from '@playwright/test';

/** What a customer, the admin and the orchestrator's merchant do, for the tests. */

export const PRODUCT = 'amd-ryzen-7-9800x3d';

export type Card = 'Approved' | 'Insufficient funds' | 'Failover' | 'Timeout';

function setting(name: string): string {
  const value = process.env[name];
  if (!value) {
    throw new Error(`${name} is not set: run the tests with scripts/e2e.sh`);
  }
  return value;
}

/** Buys one unit from the product's page, and returns the order's id once its page opens. */
export async function buy(page: Page, card: Card): Promise<string> {
  await page.goto(`/products/${PRODUCT}`);
  await page.getByRole('button', { name: 'Add to cart' }).click();
  await page.getByRole('link', { name: 'Cart, 1 item' }).click();
  await page.getByRole('link', { name: 'Check out' }).click();
  await page.getByLabel('Full name').fill('Ada Lovelace');
  await page.getByLabel('Email').fill('ada@example.com');
  await page.getByLabel('Street and number').fill('Av. Colón 1234');
  await page.getByLabel('City').fill('Córdoba');
  await page.getByLabel('Province').selectOption('Córdoba');
  await page.getByLabel('Postal code').fill('5000');
  return pay(page, card);
}

/** Chooses a card on the checkout page and places the order. */
export async function pay(page: Page, card: Card): Promise<string> {
  await page.getByRole('radio', { name: new RegExp(`^${card}`) }).check();
  await page.getByRole('button', { name: 'Place order' }).click();
  await page.waitForURL('**/orders/*');
  return new URL(page.url()).pathname.split('/').at(-1)!;
}

export async function expectOrder(page: Page, heading: string, timeout?: number): Promise<void> {
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(heading, { timeout });
}

/** Opens an order in the back office, in a browser of its own, signing in on the way. */
export async function openAsAdmin(browser: Browser, orderId: string): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto(`/admin/orders/${orderId}`);
  await page.getByLabel('Username').fill('admin');
  await page.getByLabel('Password').fill(setting('ADMIN_PASSWORD'));
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.waitForURL(`**/admin/orders/${orderId}`);
  return page;
}

/** The payment's id, as the back office shows it. */
export async function paymentId(admin: Page): Promise<string> {
  const id = admin.getByText(/^\s*[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\s*$/);
  return (await id.innerText()).trim();
}

export async function stock(api: APIRequestContext): Promise<number> {
  const product = await (await api.get(`/api/v1/products/${PRODUCT}`)).json();
  return product.stock;
}

/** The orchestrator's API, with the store's key: what its merchant sees and does in the panel. */
export async function orchestrator(): Promise<APIRequestContext> {
  return request.newContext({
    baseURL: setting('ORCHESTRATOR_URL'),
    extraHTTPHeaders: { 'X-Api-Key': setting('ORCHESTRATOR_API_KEY') },
  });
}

export interface Payment {
  readonly reference: string;
  readonly status: string;
  readonly refundedAmount: number;
  readonly attempts: readonly { readonly processor: string; readonly outcome: string }[];
}

export async function payment(api: APIRequestContext, id: string): Promise<Payment> {
  const response = await api.get(`/api/v1/payments/${id}`);
  expect(response.status()).toBe(200);
  return response.json();
}
