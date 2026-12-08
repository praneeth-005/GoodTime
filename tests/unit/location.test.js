import { afterEach, expect, it, vi } from 'vitest';
import { acceptedAccuracy, accuracyLabel, findDevicePosition, normalizeTimeZone } from '../../src/location.js';

afterEach(() => vi.unstubAllGlobals());

it('accepts Wi-Fi accuracy and retries a failed high-accuracy read once', async () => {
  const coords = { latitude: 16.9919, longitude: 81.8153, accuracy: 202 };
  const getCurrentPosition = vi.fn()
    .mockImplementationOnce((resolve, reject) => reject({ code: 3 }))
    .mockImplementationOnce(resolve => resolve({ coords }));
  vi.stubGlobal('window', { isSecureContext: true });
  vi.stubGlobal('navigator', { geolocation: { getCurrentPosition } });
  const result = await findDevicePosition(new AbortController().signal);
  expect(result).toEqual(coords);
  expect(result.accuracy).toBeLessThanOrEqual(acceptedAccuracy);
  expect(getCurrentPosition.mock.calls.map(([, , options]) => options)).toEqual([
    { enableHighAccuracy: true, maximumAge: 60_000, timeout: 10_000 },
    { enableHighAccuracy: false, maximumAge: 60_000, timeout: 10_000 },
  ]);
  expect(normalizeTimeZone('Asia/Calcutta')).toBe('Asia/Kolkata');
  expect(accuracyLabel(5500)).toBe('5.5 km');
});

it('cancels a pending reading without retrying', async () => {
  const getCurrentPosition = vi.fn();
  vi.stubGlobal('window', { isSecureContext: true });
  vi.stubGlobal('navigator', { geolocation: { getCurrentPosition } });
  const controller = new AbortController();
  const reading = findDevicePosition(controller.signal);
  controller.abort();
  await expect(reading).rejects.toHaveProperty('name', 'AbortError');
  expect(getCurrentPosition).toHaveBeenCalledTimes(1);
});
