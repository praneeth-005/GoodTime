const root = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');

export async function api(path, { method = 'GET', query, body, signal } = {}) {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== undefined && value !== null && value !== '') search.set(key, value);
  }
  let response;
  try {
    response = await fetch(`${root}/api/v1${path}${search.size ? '?' + search : ''}`, {
      method, credentials: 'include', signal,
      headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new Error('Goodtime could not reach its server.');
  }
  if (response.status === 204) return null;
  const payload = response.headers.get('content-type')?.includes('json') ? await response.json() : null;
  if (response.ok && payload === null) {
    throw new Error('This frontend is not connected to the Goodtime API.');
  }
  if (!response.ok) {
    const fieldMessage = Array.isArray(payload?.errors) && payload.errors.length
      ? payload.errors.map(item => `${item.field}: ${item.message}`).join('; ')
      : null;
    throw new Error(response.status >= 500 || !payload
      ? 'Goodtime’s server or database is unavailable.'
      : fieldMessage || payload.detail || 'The server could not complete this request.');
  }
  return payload;
}
