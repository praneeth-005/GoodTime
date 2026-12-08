import { api } from './api.js';
import { localDate, factors } from './data.js';
import { t } from './i18n.js';

let controller;
const timers = new Set();

export function clearReminders() {
  controller?.abort();
  for (const timer of timers) clearTimeout(timer);
  timers.clear();
}

export async function enableReminders(profile, date, minutes, selected) {
  if (!globalThis.Notification || !navigator.serviceWorker) {
    throw new Error('This browser does not support Goodtime notifications.');
  }
  clearReminders();
  controller = new AbortController();
  const { signal } = controller;
  if (await Notification.requestPermission() !== 'granted') throw new Error('Notification permission was not granted.');
  const registration = await navigator.serviceWorker.register('/goodtime-worker.js');
  const ready = await navigator.serviceWorker.ready;
  if (registration.scope !== ready.scope) throw new Error('Could not start browser notifications.');
  const result = await api('/muhurat/timeline', {
    query: { profileId: profile.id, startDate: date || localDate(profile.timezone), days: 2 }, signal,
  });
  const periods = result.timeline.flatMap(day => day.panchang.intervals)
    .filter(period => selected.includes(period.factor));
  let count = 0;
  for (const period of periods) {
    if (periods.some(other => other.factor === period.factor && other.to === period.from)) continue;
    const start = Date.parse(period.from);
    if (start <= Date.now()) continue;
    const delay = Math.max(0, start - Date.now() - minutes * 60_000);
    if (delay > 2_147_483_647) continue;
    const timer = setTimeout(() => {
      timers.delete(timer);
      if (!signal.aborted && Date.now() < start) {
        void ready.showNotification(t(factors[period.factor]), { body: profile.locationLabel, tag: `goodtime-${period.factor}-${period.from}` })
          .catch(() => {});
      }
    }, delay);
    timers.add(timer);
    count++;
  }
  return count;
}
