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
    await expect(page).toHaveTitle('Astralis · Daily Panchang');
    await expect(page.getByRole('link', { name: 'Astralis home' })).toHaveText('Astralis');
    const install = page.getByRole('banner').getByRole('button', { name: 'Install Astralis' });
    await expect(install).toBeInViewport({ ratio: 1 });
    await expect(page.getByRole('contentinfo').getByRole('button', { name: 'Install Astralis' })).toHaveCount(0);
    const manifestPath = await page.locator('link[rel="manifest"]').getAttribute('href');
    const manifest = await (await page.request.get(manifestPath)).json();
    expect(manifest).toMatchObject({ id: '/', name: 'Astralis', short_name: 'Astralis', display: 'standalone', start_url: '/' });
    for (const icon of manifest.icons) {
      const response = await page.request.get(icon.src);
      expect(response.ok()).toBe(true);
      expect(response.headers()['content-type']).toContain('image/png');
    }

    await page.evaluate(() => {
      const prompt = new Event('beforeinstallprompt', { cancelable: true });
      prompt.prompt = () => new Promise(resolve => { window.finishAstralisInstall = resolve; });
      window.dispatchEvent(prompt);
    });
    await install.click();
    const banner = page.getByRole('banner');
    const status = banner.getByRole('status');
    const progress = banner.getByRole('progressbar', { name: 'Install Astralis' });
    await expect(status).toHaveText('Confirm installation in your browser.');
    await expect(progress).toBeVisible();
    await expect(progress).not.toHaveAttribute('value', /.+/);
    await expect(install).toBeDisabled();
    await page.evaluate(() => window.finishAstralisInstall({ outcome: 'accepted' }));
    await expect(status).toHaveText('Installation requested. Check your home screen.');
    await page.evaluate(() => window.dispatchEvent(new Event('appinstalled')));
    await expect(status).toHaveText('Astralis is being added. Look for it on your home screen.');
    await expect(install).toBeHidden();
    await expect(progress).toBeVisible();
    await expect(progress).toBeHidden({ timeout: 7_000 });
    await expect(status).toBeHidden();
    await expect.poll(() => page.evaluate(() => Boolean(navigator.serviceWorker.controller))).toBe(true);
    await context.setOffline(true);
    await page.reload();
    await expect(page.getByRole('heading', { name: 'You’re offline' })).toBeVisible();
    await expect(page).toHaveTitle('Astralis · Offline');
    await context.setOffline(false);
    await page.getByRole('link', { name: 'Try again' }).click();
    await expect(page.getByRole('button', { name: 'Continue as guest' })).toBeVisible();
  });

  test('shows when the browser installation prompt is canceled', async ({ page }) => {
    await page.goto('/#home');
    await page.evaluate(() => {
      const prompt = new Event('beforeinstallprompt', { cancelable: true });
      prompt.prompt = async () => ({ outcome: 'dismissed' });
      window.dispatchEvent(prompt);
    });
    const banner = page.getByRole('banner');
    await banner.getByRole('button', { name: 'Install Astralis' }).click();
    await expect(banner.getByRole('status')).toHaveText('Installation canceled.');
    await expect(banner.getByRole('progressbar')).toBeHidden();
    await expect(banner.getByRole('button', { name: 'Install Astralis' })).toBeEnabled();
  });
});

test.describe('iPhone installation', () => {
  test.use(mobileOptions('iPhone 13'));

  test('shows the Safari home-screen instructions on a phone-sized screen', async ({ page }) => {
    await page.goto('/');
    const install = page.getByRole('button', { name: 'Install Astralis' });
    await expect(install).toBeInViewport();
    await install.click();
    await expect(page.getByRole('dialog')).toContainText('Add to Home Screen');
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  });
});
