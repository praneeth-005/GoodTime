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
  const guest = await page.request.get('/api/v1/auth/session');
  const token = guest.headers()['x-visitor-id'];
  const headers = { 'X-Visitor-Id': token };
  await page.addInitScript(token => sessionStorage.setItem('goodtime-guest-token', token), token);
  const response = await page.request.post('/api/v1/profiles', { headers, data: {
    profileName: 'Browser planning test', languageCode: 'en', birthNakshatra: 'ROHINI',
    location: { lat: 16.573, lng: 80.3575, tz: 'Asia/Kolkata', tradition: 'TELUGU' },
  } });
  expect(response.ok()).toBe(true);
  const { id } = await response.json();
  try {
    await context.grantPermissions(['notifications']);
    await page.goto('/#today');
    await expect.poll(() => page.evaluate(() => sessionStorage.getItem('astralis-guest-token'))).toBe(token);
    expect(await page.evaluate(() => sessionStorage.getItem('goodtime-guest-token'))).toBeNull();
    const statusFilter = page.getByRole('combobox', { name: 'Filter time slots' });
    for (const label of ['Go Ahead', 'Routine', 'Hold Off']) {
      await expect(statusFilter.getByRole('option', { name: label, exact: true })).toHaveCount(1);
    }
    await page.getByRole('link', { name: 'Color Guide' }).click();
    for (const label of ['Go Ahead', 'Routine', 'Hold Off']) {
      await expect(page.getByRole('main').getByText(label, { exact: true })).toBeVisible();
    }
    await page.getByRole('link', { name: 'Today’s Timings' }).click();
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
    expect((await summaryDownload).suggestedFilename()).toBe('astralis-summary.png');
    await page.getByRole('button', { name: 'Close', exact: true }).click();
    await page.getByRole('link', { name: 'Muhurat Finder' }).click();
    await page.getByRole('spinbutton', { name: 'Days to scan' }).fill('7');
    await page.getByRole('button', { name: 'Find Favorable Windows' }).click();
    await expect(page.getByRole('heading', { name: 'Ranked windows' })).toBeVisible();
    const readable = page.waitForEvent('download');
    await page.getByRole('link', { name: 'Download event details (.txt)' }).first().click();
    expect((await readable).suggestedFilename()).toBe('astralis-event.txt');
    const download = page.waitForEvent('download');
    await page.getByRole('link', { name: 'Download .ics' }).first().click();
    expect((await download).suggestedFilename()).toBe('astralis.ics');
    await expect(page.getByRole('link', { name: 'Add to Google Calendar' }).first()).toHaveAttribute('href', /calendar\.google\.com/);
    await page.getByRole('link', { name: 'Monthly Calendar' }).click();
    await expect(page.getByRole('heading', { name: 'Festivals This Month' })).toBeVisible({ timeout: 45_000 });
    await page.locator('[data-festival]').first().click();
    await expect(page.getByRole('dialog').getByRole('link', { name: 'Download .ics' })).toBeVisible();
    await page.getByRole('button', { name: 'Close', exact: true }).click();
    await page.locator('[data-calendar-month]').fill('2028-10');
    await expect(page.getByRole('heading', { name: 'October 2028' })).toBeVisible({ timeout: 45_000 });
    await expect(page.getByRole('button', { name: /^Diwali\b/ })).toBeVisible();
  } finally {
    await page.request.delete('/api/v1/profiles/' + id, { headers });
  }
});

test('keeps a guest profile on reload but starts fresh after closing the tab', async ({ page, context }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'Continue as guest' }).click();
  await expect.poll(() => page.evaluate(() => sessionStorage.getItem('astralis-guest-token'))).toMatch(/^[\w-]{43}$/);
  const token = await page.evaluate(() => sessionStorage.getItem('astralis-guest-token'));
  const headers = { 'X-Visitor-Id': token };
  const created = await page.request.post('/api/v1/profiles', { headers, data: {
    profileName: 'Temporary Guest Profile', languageCode: 'en',
    location: { lat: 16.573, lng: 80.3575, tz: 'Asia/Kolkata' },
  } });
  expect(created.ok()).toBe(true);
  try {
    await page.goto('/#profiles');
    await page.reload();
    await expect(page.getByRole('button', { name: /Temporary Guest Profile ·/ })).toBeVisible();
    await page.close();
    const newTab = await context.newPage();
    await newTab.goto('/#profiles');
    await expect(newTab.getByRole('heading', { name: 'Set up your first profile' })).toBeVisible();
    expect(await context.cookies()).not.toEqual(expect.arrayContaining([expect.objectContaining({ name: 'gt_visitor_id' })]));
  } finally {
    await context.request.delete('/api/v1/profiles/' + (await created.json()).id, { headers });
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
    expect(route.request().postDataJSON()).toEqual({ email: 'visitor@example.com', message: 'Hello Astralis' });
    await route.fulfill({ status: 201, json: { id: 1 } });
  });
  await page.getByRole('button', { name: 'Contact', exact: true }).click();
  await page.getByRole('textbox', { name: 'Email address' }).fill('visitor@example.com');
  await page.getByRole('textbox', { name: 'Message' }).fill('Hello Astralis');
  await page.getByRole('button', { name: 'Send message' }).click();
  await expect(page.getByText('Thanks. Your message was sent.')).toBeVisible();
});
