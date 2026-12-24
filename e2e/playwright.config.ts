import { defineConfig, devices } from '@playwright/test';

/** scripts/e2e.sh starts the store and the orchestrator, and sets the addresses and the credentials. */
export default defineConfig({
  testDir: './tests',
  outputDir: process.env['RESULTS_DIR'] ?? './test-results',
  // One at a time: some tests look at the stock, which every purchase changes.
  workers: 1,
  // A test that passes only the second time hides a race in the integration: that is what these are for.
  retries: 0,
  forbidOnly: !!process.env['CI'],
  reporter: 'list',
  timeout: 60_000,
  expect: { timeout: 15_000 },
  use: {
    ...devices['Desktop Chrome'],
    baseURL: process.env['BASE_URL'] ?? 'http://localhost:18070',
    screenshot: 'only-on-failure',
  },
});
