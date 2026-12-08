import { afterEach, expect, it, vi } from 'vitest';
import { api } from '../../src/api.js';

afterEach(() => vi.unstubAllGlobals());

it('encodes location queries and includes visitor cookies', async () => {
  const fetch = vi.fn().mockResolvedValue(Response.json([{ label: 'São Paulo' }]));
  vi.stubGlobal('fetch', fetch);
  await expect(api('/location/search', { query: { q: 'São Paulo', ignored: null } })).resolves.toEqual([{ label: 'São Paulo' }]);
  expect(fetch).toHaveBeenCalledWith(expect.stringContaining('/api/v1/location/search?q=S%C3%A3o+Paulo'),
    expect.objectContaining({ credentials: 'include' }));
});

it('shows a rate-limit response and does not repeat contact submissions', async () => {
  const fetch = vi.fn().mockResolvedValue(Response.json({ detail: 'Too many requests. Try again in a minute.' }, { status: 429 }));
  vi.stubGlobal('fetch', fetch);
  await expect(api('/contact', { method: 'POST', body: { email: 'visitor@example.com', message: 'Hello' } }))
    .rejects.toThrow('Too many requests.');
  expect(fetch).toHaveBeenCalledTimes(1);
});
