import { dateLabel, factors, localDate, timeLabel } from './data.js';
import { button, esc, range } from './views.js';
import { t } from './i18n.js';

const activities = {
  PURCHASE: 'Buy a house or car', JOB: 'Apply for a job', TRAVEL: 'Travel',
  BUSINESS: 'Start a business', MARRIAGE: 'Marriage', HOUSEWARMING: 'Griha Pravesh',
};

function calendarEscape(value) {
  return String(value || '').replaceAll('\\', '\\\\').replace(/\r?\n|\r/g, '\\n').replace(/[,;]/g, '\\$&');
}

function calendarInstant(instant) {
  return new Date(instant).toISOString().replace(/[-:]/g, '').replace(/\.\d+Z$/, 'Z');
}

function nextDate(date) {
  const day = new Date(date + 'T00:00:00Z');
  day.setUTCDate(day.getUTCDate() + 1);
  return day.toISOString().slice(0, 10);
}

function eventText(event, clock) {
  const zone = event.timezone || 'UTC';
  const format = instant => `${dateLabel(localDate(zone, new Date(instant)))} · ${timeLabel(instant, zone, clock)}`;
  const schedule = event.date ? [dateLabel(event.date)] : [`${format(event.from)} – ${format(event.to)}`, zone];
  return ['Astralis', '', event.title, ...schedule, event.location, '', event.description]
    .filter(line => line != null).join('\r\n').trimEnd() + '\r\n';
}

export function calendarActions(event, clock = '12') {
  const dates = event.date
    ? [event.date.replaceAll('-', ''), nextDate(event.date).replaceAll('-', '')]
    : [calendarInstant(event.from), calendarInstant(event.to)];
  const query = new URLSearchParams({
    action: 'TEMPLATE', text: event.title, dates: dates.join('/'), details: event.description || '', location: event.location || '',
  });
  const eventKey = [event.title, ...dates, event.location].join('|');
  const eventHash = [...eventKey].reduce((hash, character) => Math.imul(hash, 31) + character.codePointAt(0) | 0, 0);
  const document = ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Astralis//Panchang//EN', 'CALSCALE:GREGORIAN',
    'BEGIN:VEVENT', `UID:${dates[0]}-${eventHash >>> 0}@astralis-panchang.vercel.app`, `DTSTAMP:${calendarInstant(new Date())}`,
    `DTSTART${event.date ? ';VALUE=DATE' : ''}:${dates[0]}`, `DTEND${event.date ? ';VALUE=DATE' : ''}:${dates[1]}`,
    `SUMMARY:${calendarEscape(event.title)}`, `DESCRIPTION:${calendarEscape(event.description)}`,
    `LOCATION:${calendarEscape(event.location)}`, 'END:VEVENT', 'END:VCALENDAR'];
  const encoder = new TextEncoder();
  const lines = document.flatMap(line => {
    const folded = [''];
    let width = 0;
    for (const character of line) {
      const size = encoder.encode(character).length;
      if (width + size > 75) {
        folded.push(' ');
        width = 1;
      }
      folded[folded.length - 1] += character;
      width += size;
    }
    return folded;
  });
  const download = encodeURIComponent(lines.join('\r\n') + '\r\n');
  const readable = encodeURIComponent('\uFEFF' + eventText(event, clock));
  return `<div class="planning-actions">
    <a class="button primary" download="astralis-event.txt" href="data:text/plain;charset=utf-8,${readable}">${esc(t('Download event details (.txt)'))}</a>
    <a class="button soft" download="astralis.ics" href="data:text/calendar;charset=utf-8,${download}">${esc(t('Download .ics'))}</a>
    <a class="button soft" target="_blank" rel="noopener noreferrer" href="https://calendar.google.com/calendar/render?${esc(query)}">${esc(t('Add to Google Calendar'))}</a></div>`;
}

export function finderView(state, profile, clock) {
  const results = state.result;
  return `<section class="card planning-card"><h1>${esc(t('Best Time For…'))}</h1>
    <p>${esc(t('Rank upcoming favorable windows using the selected activity, Tithi, Nakshatra, and window length.'))}</p>
    <p class="muted">${esc(t('For marriage and housewarming, use these windows as a shortlist for a traditional consultation.'))}</p>
    <p class="muted">${esc(profile.locationLabel)} · ${esc(profile.timezone)}</p>
    <form data-form="finder" class="planning-form">
      <label>${esc(t('Activity'))}<select name="activity">${Object.entries(activities).map(([code, name]) => `<option value="${code}" ${state.activity === code ? 'selected' : ''}>${esc(t(name))}</option>`).join('')}</select></label>
      <label>${esc(t('Days to scan'))}<input name="days" type="number" min="7" max="30" value="${state.days}" required></label>
      <button class="button primary" type="submit" ${state.loading ? 'disabled' : ''}>${esc(t('Find Favorable Windows'))}</button>
    </form>
    ${state.loading ? `<p role="status">${esc(t('Finding favorable windows…'))}</p>` : ''}
    ${state.error ? `<p class="feedback" role="alert">${esc(t(state.error))}</p>` : ''}
    ${results ? `<h2>${esc(t('Ranked windows'))}</h2><ol class="finder-results">${results.windows.map(window => `<li class="card finder-result">
      <strong>${esc(dateLabel(window.date))} · ${range(window.from, window.to, results.location.timezone, clock)}</strong>
      <span class="feedback">${esc(t('Score'))} ${window.score}/100 · ${esc(t(factors[window.factor] || window.factor))}
      ${window.preferredTithi ? ' · ' + esc(t('Preferred Tithi')) : ''}${window.preferredNakshatra ? ' · ' + esc(t('Preferred Nakshatra')) : ''}</span>
      ${calendarActions({ ...window, date: null, title: t(activities[results.activity]),
        location: results.location.locationLabel, timezone: results.location.timezone }, clock)}</li>`).join('')}</ol>
      ${!results.windows.length ? `<p>${esc(t('No favorable windows met this activity’s minimum duration.'))}</p>` : ''}` : ''}
  </section>`;
}

export function summaryText(day, profile, viewerZone, clock) {
  const format = (instant, zone) => timeLabel(instant, zone, clock, true);
  const rows = day.slots.filter(slot => slot.status === 'GOOD').map(slot => {
    const inZone = zone => `${format(slot.from, zone)} – ${format(slot.to, zone)}`;
    return viewerZone === profile.timezone ? inZone(viewerZone) : `${inZone(profile.timezone)} | ${inZone(viewerZone)}`;
  });
  return [
    `Astralis · ${t('Daily Muhurat Summary')}`, dateLabel(day.panchang.date), profile.locationLabel,
    viewerZone === profile.timezone ? viewerZone : `${profile.timezone} | ${viewerZone}`,
    rows.length ? t('Favorable windows') : t('No favorable windows'), ...rows,
  ].join('\n');
}

export function renderSummaryCard(text) {
  const canvas = document.createElement('canvas');
  canvas.width = 960;
  const context = canvas.getContext('2d');
  if (!context) return Promise.reject(new Error('Image export is unavailable.'));
  const rows = text.split('\n').flatMap((line, index) => {
    const font = `${index === 0 ? 'bold 37' : '26'}px system-ui, sans-serif`;
    context.font = font;
    const wrapped = [''];
    for (const word of line.split(' ')) {
      const next = (wrapped.at(-1) + ' ' + word).trim();
      if (context.measureText(next).width <= 800) wrapped[wrapped.length - 1] = next;
      else wrapped.push(word);
    }
    return wrapped.map(value => ({ value, font, heading: index === 0 }));
  });
  canvas.height = 106 + rows.length * 43;
  context.fillStyle = '#fcf4dd';
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.fillStyle = '#d87900';
  context.fillRect(0, 0, canvas.width, 12);
  rows.forEach(({ value, font, heading }, index) => {
    context.font = font;
    context.fillStyle = heading ? '#844207' : '#27231e';
    context.fillText(value, 68, 76 + index * 43, 824);
  });
  return new Promise((resolve, reject) => {
    canvas.toBlob(blob => blob ? resolve(blob) : reject(new Error('Image export is unavailable.')), 'image/png');
  });
}

export function reminderControls() {
  return `<p>${esc(t('Get a browser notification before Rahu Kalam or Varjyam while Astralis is open.'))}</p>
    <form class="planning-form" data-form="reminders">
      <label>${esc(t('Notify me before'))}<select name="minutes">
        <option value="5">5 ${esc(t('minutes'))}</option><option value="15" selected>15 ${esc(t('minutes'))}</option><option value="30">30 ${esc(t('minutes'))}</option>
      </select></label>
      <label class="reminder-choice"><input type="checkbox" name="rahu" checked> ${esc(t('Rahu Kalam'))}</label>
      <label class="reminder-choice"><input type="checkbox" name="varjyam" checked> ${esc(t('Varjyam'))}</label>
      <button class="button primary" type="submit">${esc(t('Enable reminders'))}</button>
      ${button('clear-reminders', t('Cancel reminders'))}
    </form><p data-reminder-status class="feedback" role="status"></p>`;
}
