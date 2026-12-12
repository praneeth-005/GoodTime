import { readStoredValue } from './storage.js';

const root = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
const transientStatuses = new Set([502, 503, 504]);
const visitorHeader = 'X-Visitor-Id';
const guestKey = 'astralis-guest-token';
let guestToken;
try { guestToken = readStoredValue(sessionStorage, guestKey); } catch { /* Optional storage. */ }

function saveGuestToken(token) {
  guestToken = token;
  try {
    if (token) sessionStorage.setItem(guestKey, token);
    else sessionStorage.removeItem(guestKey);
  } catch { /* Keep the token in memory if storage is unavailable. */ }
}

function wait(ms, signal) {
  return new Promise((resolve, reject) => {
    if (signal?.aborted) { reject(new DOMException('Aborted', 'AbortError')); return; }
    const onAbort = () => { clearTimeout(timer); reject(new DOMException('Aborted', 'AbortError')); };
    const timer = setTimeout(() => { signal?.removeEventListener('abort', onAbort); resolve(); }, ms);
    signal?.addEventListener('abort', onAbort, { once: true });
  });
}

export function warmBackend() {
  fetch(`${root}/api/ready`, { method: 'GET', credentials: 'include' }).catch(() => { /* Best-effort warm-up. */ });
}

export async function api(path, { method = 'GET', query, body, signal, retry = false } = {}) {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== undefined && value !== null && value !== '') search.set(key, value);
  }
  const url = `${root}/api/v1${path}${search.size ? '?' + search : ''}`;
  const headers = new Headers();
  if (guestToken) headers.set(visitorHeader, guestToken);
  if (body !== undefined) headers.set('Content-Type', 'application/json');
  const maxAttempts = method === 'GET' || retry ? 4 : 1;
  let response;
  for (let attempt = 1; attempt <= maxAttempts; attempt++) {
    const attemptController = new AbortController();
    const onCallerAbort = () => attemptController.abort();
    if (signal?.aborted) throw new DOMException('Aborted', 'AbortError');
    signal?.addEventListener('abort', onCallerAbort, { once: true });
    const timeout = setTimeout(() => attemptController.abort(), 15_000);
    try {
      response = await fetch(url, {
        method, credentials: 'include', signal: attemptController.signal,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch (error) {
      clearTimeout(timeout);
      signal?.removeEventListener('abort', onCallerAbort);
      if (signal?.aborted) throw error;
      if (attempt < maxAttempts) {
        await wait(1500, signal);
        continue;
      }
      throw new Error('Astralis could not reach its server.');
    }
    clearTimeout(timeout);
    signal?.removeEventListener('abort', onCallerAbort);
    if (transientStatuses.has(response.status) && attempt < maxAttempts) {
      await wait(1500, signal);
      continue;
    }
    break;
  }
  if (response.status === 204) return null;
  const payload = response.headers.get('content-type')?.includes('json') ? await response.json() : null;
  if (response.ok && payload === null) {
    throw new Error('This frontend is not connected to the Astralis API.');
  }
  if (!response.ok) {
    const fieldMessage = Array.isArray(payload?.errors) && payload.errors.length
      ? payload.errors.map(item => `${item.field}: ${item.message}`).join('; ')
      : null;
    throw new Error(response.status >= 500 || !payload
      ? 'Astralis’s server or database is unavailable.'
      : fieldMessage || payload.detail || 'The server could not complete this request.');
  }
  if (path === '/auth/session' || path === '/auth/google' || path === '/auth/logout') {
    saveGuestToken(payload.authenticated ? null : response.headers.get(visitorHeader));
  }
  return payload;
}
