import { devices, expect, test } from '@playwright/test';

function mobileOptions(name) {
  const { defaultBrowserType, ...options } = devices[name];
  return options;
}

test.describe('Android installable app', () => {
  test.use(mobileOptions('Pixel 7'));

  test('offers installation and opens an offline connection screen', async ({ page, context }) => {
    await page.setViewportSize({ width: 320, height: 640 });
    await page.goto('/#home');
    const install = page.getByRole('banner').getByRole('button', { name: 'Install Goodtime' });
    await expect(install).toBeInViewport({ ratio: 1 });
    await expect(page.getByRole('contentinfo').getByRole('button', { name: 'Install Goodtime' })).toHaveCount(0);
    const manifestPath = await page.locator('link[rel="manifest"]').getAttribute('href');
    const manifest = await (await page.request.get(manifestPath)).json();
    expect(manifest).toMatchObject({ display: 'standalone', start_url: '/' });
    for (const icon of manifest.icons) {
      const response = await page.request.get(icon.src);
      expect(response.ok()).toBe(true);
      expect(response.headers()['content-type']).toContain('image/png');
    }

    await page.evaluate(() => {
      const prompt = new Event('beforeinstallprompt', { cancelable: true });
      prompt.prompt = () => { document.documentElement.dataset.installPrompted = 'true'; };
      window.dispatchEvent(prompt);
    });
    await install.click();
    await expect(page.locator('html')).toHaveAttribute('data-install-prompted', 'true');
    await expect.poll(() => page.evaluate(() => Boolean(navigator.serviceWorker.controller))).toBe(true);
    await context.setOffline(true);
    await page.reload();
    await expect(page.getByRole('heading', { name: 'You’re offline' })).toBeVisible();
    await context.setOffline(false);
    await page.getByRole('link', { name: 'Try again' }).click();
    await expect(page.getByRole('button', { name: 'Continue as guest' })).toBeVisible();
  });
});

test.describe('iPhone installation', () => {
  test.use(mobileOptions('iPhone 13'));

  test('shows the Safari home-screen instructions on a phone-sized screen', async ({ page }) => {
    await page.goto('/');
    const install = page.getByRole('button', { name: 'Install Goodtime' });
    await expect(install).toBeInViewport();
    await install.click();
    await expect(page.getByRole('dialog')).toContainText('Add to Home Screen');
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  });
});
