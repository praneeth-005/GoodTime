export function readStoredValue(storage, key) {
  const value = storage.getItem(key);
  if (value !== null) return value;

  const previousKey = key.replace(/^astralis-/, 'goodtime-');
  const previousValue = storage.getItem(previousKey);
  if (previousValue !== null) {
    try {
      storage.setItem(key, previousValue);
      storage.removeItem(previousKey);
    } catch { /* A full store can still provide the existing value. */ }
  }
  return previousValue;
}
