import { expect, test } from '@playwright/test';

test('accepts Andhra Pradesh Wi-Fi accuracy and finds an overseas city', async ({ page, context }) => {
  await context.grantPermissions(['geolocation']);
  await context.setGeolocation({ latitude: 16.9919, longitude: 81.8153, accuracy: 202 });
  await page.goto('/#onboarding');
  await page.getByRole('button', { name: 'Use My Live Location' }).click();
  await expect(page.getByText(/Device accuracy ±202 m/)).toBeVisible();
  await expect(page.getByText(/Andhra Pradesh, India/)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Use Anyway' })).toHaveCount(0);
  await page.getByRole('searchbox').fill('Toronto');
  await page.getByRole('button', { name: 'Toronto, Ontario, Canada', exact: true }).click();
  await expect(page.getByText(/Time zone: America\/Toronto/)).toBeVisible();
});

test('navigates between SPA views, ranks windows, exports events and shares local times', async ({ page, context }) => {
  const response = await page.request.post('/api/v1/profiles', { data: {
    profileName: 'Browser planning test', languageCode: 'en', birthNakshatra: 'ROHINI',
    location: { lat: 16.573, lng: 80.3575, tz: 'Asia/Kolkata', tradition: 'TELUGU' },
  } });
  expect(response.ok()).toBe(true);
  const { id } = await response.json();
  try {
    await context.grantPermissions(['notifications']);
    await page.goto('/#today');
    await page.getByRole('button', { name: 'Browser reminders' }).click();
    await page.getByRole('button', { name: 'Enable reminders' }).click();
    await expect(page.getByRole('dialog').getByRole('status')).toContainText(/reminders scheduled/);
    await page.getByRole('button', { name: 'Cancel reminders' }).click();
    await expect(page.getByRole('dialog').getByRole('status')).toHaveText('Reminders canceled.');
    await page.getByRole('button', { name: 'Close', exact: true }).click();
    await page.getByRole('button', { name: 'Share daily summary' }).click();
    await page.getByLabel('Recipient time zone').selectOption('UTC');
    await expect(page.getByRole('dialog')).toContainText('Asia/Kolkata | UTC');
    const summaryDownload = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Download summary card' }).click();
    expect((await summaryDownload).suggestedFilename()).toBe('goodtime-summary.png');
    await page.getByRole('button', { name: 'Close', exact: true }).click();
    await page.getByRole('link', { name: 'Muhurat Finder' }).click();
    await page.getByRole('spinbutton', { name: 'Days to scan' }).fill('7');
    await page.getByRole('button', { name: 'Find Good Windows' }).click();
    await expect(page.getByRole('heading', { name: 'Ranked windows' })).toBeVisible();
    const readable = page.waitForEvent('download');
    await page.getByRole('link', { name: 'Download event details (.txt)' }).first().click();
    expect((await readable).suggestedFilename()).toBe('goodtime-event.txt');
    const download = page.waitForEvent('download');
    await page.getByRole('link', { name: 'Download .ics' }).first().click();
    expect((await download).suggestedFilename()).toBe('goodtime.ics');
    await expect(page.getByRole('link', { name: 'Add to Google Calendar' }).first()).toHaveAttribute('href', /calendar\.google\.com/);
    await page.getByRole('link', { name: 'Monthly Calendar' }).click();
    await expect(page.getByRole('heading', { name: 'Festivals This Month' })).toBeVisible({ timeout: 45_000 });
    await page.locator('[data-festival]').first().click();
    await expect(page.getByRole('dialog').getByRole('link', { name: 'Download .ics' })).toBeVisible();
    await page.getByRole('button', { name: 'Close', exact: true }).click();
    await page.locator('[data-calendar-month]').fill('2028-10');
    await expect(page.getByRole('heading', { name: 'October 2028' })).toBeVisible({ timeout: 45_000 });
    await expect(page.getByRole('button', { name: /Diwali/ })).toBeVisible();
  } finally {
    await page.request.delete('/api/v1/profiles/' + id);
  }
});

test('switches UI language and submits contact feedback', async ({ page }) => {
  await page.goto('/');
  await page.getByLabel('Language').selectOption('te');
  await expect(page.locator('html')).toHaveAttribute('lang', 'te');
  await expect(page.getByRole('heading', { name: 'తిరిగి స్వాగతం' })).toBeVisible();
  await page.getByLabel('భాష').selectOption('en');
  await page.getByRole('button', { name: 'Continue as guest' }).click();
  await page.route('**/api/v1/contact', async route => {
    expect(route.request().method()).toBe('POST');
    expect(route.request().postDataJSON()).toEqual({ email: 'visitor@example.com', message: 'Hello Goodtime' });
    await route.fulfill({ status: 201, json: { id: 1 } });
  });
  await page.getByRole('button', { name: 'Contact', exact: true }).click();
  await page.getByRole('textbox', { name: 'Email address' }).fill('visitor@example.com');
  await page.getByRole('textbox', { name: 'Message' }).fill('Hello Goodtime');
  await page.getByRole('button', { name: 'Send message' }).click();
  await expect(page.getByText('Thanks. Your message was sent.')).toBeVisible();
});
