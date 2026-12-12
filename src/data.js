import { locale, t } from './i18n.js';

export const statuses = { GOOD: ['Go Ahead', 'good'], OKAY: ['Routine', 'okay'], NOT_GOOD: ['Hold Off', 'bad'] };
export const ruleChoices = { NOT_USED: 'Not Used', OKAY: 'Routine', NOT_GOOD: 'Hold Off' };
export const rules = [
  ['rahuRule', 'rahu', 'Rahu Kalam'], ['yamaRule', 'yama', 'Yama Gandam'], ['gulikaRule', 'gulika', 'Gulika Kalam'],
];
export const displayFields = [['showYoga', 'Yoga'], ['showKarana', 'Karana'], ['showGulika', 'Gulika Kalam']];
export const factors = {
  RAHU_KALAM: 'Rahu Kalam', YAMA_GANDAM: 'Yama Gandam', GULIKA_KALAM: 'Gulika Kalam',
  DURMUHURTHAM: 'Durmuhurtham', VARJYAM: 'Varjyam', AMRUTHA_GADIYALU: 'Amrutha Gadiyalu',
  CHOGHADIYA: 'Choghadiya', GOWRI: 'Gowri Panchangam', TARABALA: 'Tarabala', GENERAL: 'General',
};

export function localDate(zone, instant = new Date()) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(instant);
  const p = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
  return `${p.year}-${p.month}-${p.day}`;
}

export function validDate(date) {
  return /^\d{4}-\d{2}-\d{2}$/.test(date ?? '')
    && new Date(`${date}T12:00:00Z`).toJSON()?.slice(0, 10) === date
    && date >= '1900-01-01' && date <= '2100-12-31';
}

export function shiftDate(date, days) {
  const value = new Date(`${date}T12:00:00Z`);
  value.setUTCDate(value.getUTCDate() + days);
  return value.toISOString().slice(0, 10);
}

export function shiftMonth(month, amount) {
  const date = new Date(`${month}-01T12:00:00Z`);
  date.setUTCMonth(date.getUTCMonth() + amount);
  return date.toISOString().slice(0, 7);
}

export function dateLabel(date, options = { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' }) {
  return new Intl.DateTimeFormat(locale(), { ...options, timeZone: 'UTC' }).format(new Date(`${date}T12:00:00Z`));
}

export function timeLabel(instant, zone, clock = '12', withDate = false, seconds = false) {
  if (instant == null) return t('Unavailable');
  return new Intl.DateTimeFormat(locale(), {
    timeZone: zone, hour: 'numeric', minute: '2-digit', hourCycle: clock === '24' ? 'h23' : 'h12',
    ...(seconds ? { second: '2-digit' } : {}),
    ...(withDate ? { month: 'short', day: 'numeric' } : {}),
  }).format(new Date(instant));
}
