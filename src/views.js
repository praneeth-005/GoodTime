import { dateLabel, displayFields, factors, localDate, ruleChoices, rules, shiftDate, statuses, timeLabel, validDate } from './data.js';
import { accuracyLabel } from './location.js';

export const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
export const icon = name => `<i data-lucide="${name}" aria-hidden="true"></i>`;
export const option = (value, label, selected) => `<option value="${esc(value)}"${selected === value ? ' selected' : ''}>${esc(label)}</option>`;
export const button = (action, text, glyph = '', style = 'soft') =>
  `<button type="button" class="button ${style}" data-action="${action}">${glyph ? icon(glyph) : ''}${esc(text)}</button>`;
export const brand = (name = 'Goodtime.today') => `<span class="brand"><span class="brand-icon">${icon('clock-3')}</span>${name}</span>`;
export const titleCase = value => String(value ?? '').toLowerCase().split('_').map(word => word.charAt(0).toUpperCase() + word.slice(1)).join(' ');
export const starName = (code, stars) => stars.find(s => s.code === code)?.name || (code === 'UNKNOWN' ? 'Unknown' : titleCase(code));
export const placeLabel = place => `${place.locationLabel}${place.locationFallback || place.fallback ? ' (fallback)' : ''}`;
export const timeZoneLabel = zone => ['Asia/Kolkata', 'Asia/Calcutta'].includes(zone) ? 'India Standard Time (IST)' : zone;
const coordinatesLabel = place => `${place.latitude.toFixed(4)}, ${place.longitude.toFixed(4)}`;
export const shortDay = date => dateLabel(date, { weekday: 'short', month: 'short', day: 'numeric' });
export const monthTitle = month => dateLabel(`${month}-01`, { month: 'long', year: 'numeric' });
export const badge = (status, suffix = '') => statuses[status]
  ? `<span class="badge ${statuses[status][1]}"><i></i>${statuses[status][0]}${suffix}</span>` : '';
export const time = (instant, zone, clock) => timeLabel(instant, zone, clock);

export function range(from, to, zone, clock) {
  const endDate = localDate(zone, new Date(to));
  const anchor = localDate(zone, new Date(from));
  return `${time(from, zone, clock)} – ${timeLabel(to, zone, clock, anchor !== endDate)}`;
}

const shimmer = (width, height = '12px', pill = false) =>
  `<span class="shimmer${pill ? ' shimmer-pill' : ''}" style="width:${width};height:${height}"></span>`;

export function loadingView(view) {
  const slots = Array.from({ length: 6 }, () => `<div class="card skeleton-slot">
    ${shimmer('88%', '13px')}${shimmer('62%', '13px')}${shimmer('100%', '22px', true)}</div>`).join('');
  const panchangTiles = Array.from({ length: 6 }, () => `<div>${shimmer('45%', '10px')}<div style="margin-top:6px">${shimmer('80%', '14px')}</div></div>`).join('');
  const panchangSkeleton = `<section class="card panchang-card skeleton-stack">
    <div class="skeleton-row">${shimmer('130px', '20px')}${shimmer('90px', '12px')}</div>
    <div class="panchang-grid">${panchangTiles}</div>
  </section>`;

  let body;
  if (view === 'calendar') {
    const cells = Array.from({ length: 35 }, () => `<div class="skeleton-day">${shimmer('22px', '16px')}${shimmer('8px', '8px', true)}</div>`).join('');
    body = `<div class="skeleton-row calendar-heading">${shimmer('190px', '30px')}${shimmer('210px', '32px', true)}</div>
      <div class="calendar-layout">
        <div class="card calendar-card"><div class="calendar-grid">${cells}</div></div>
        <aside class="calendar-aside">
          <div class="card calendar-detail skeleton-stack">${shimmer('55%', '18px')}${shimmer('82%', '13px')}${shimmer('74%', '13px')}</div>
          <div class="card festival-card skeleton-stack">${shimmer('60%', '18px')}${shimmer('90%', '13px')}${shimmer('78%', '13px')}</div>
        </aside>
      </div>`;
  } else if (view === 'panchang') {
    body = `<div id="panchang">${panchangSkeleton}</div>`;
  } else if (view === 'profiles' || view === 'onboarding') {
    body = `<div class="settings-layout">
      <div class="card settings-card skeleton-stack">${shimmer('45%', '18px')}${shimmer('100%', '38px')}${shimmer('100%', '38px')}${shimmer('70%', '38px')}</div>
      <div class="card settings-card skeleton-stack">${shimmer('55%', '18px')}${shimmer('100%', '38px')}${shimmer('100%', '38px')}${shimmer('100%', '42px', true)}</div>
    </div>`;
  } else {
    const strip = Array.from({ length: 7 }, () => `<div class="skeleton-day">${shimmer('28px', '10px')}${shimmer('20px', '16px')}</div>`).join('');
    body = `<div class="skeleton-account">${shimmer('210px', '34px')}${shimmer('96px', '34px')}</div>
      <div class="dashboard-top">
        <section class="card now-card skeleton-stack">
          <div class="skeleton-row">${shimmer('76px', '11px')}${shimmer('94px', '22px', true)}</div>
          ${shimmer('165px', '42px')}
          ${shimmer('68%', '16px')}
          ${shimmer('84%', '6px', true)}
          <div class="skeleton-row">${shimmer('160px', '28px', true)}${shimmer('124px', '32px')}</div>
        </section>
        <section class="card date-card skeleton-stack">
          <div class="skeleton-row">${shimmer('155px', '22px')}${shimmer('98px', '24px', true)}</div>
          <div class="date-strip">${strip}</div>
          ${shimmer('100%', '30px')}
        </section>
      </div>
      <div class="dashboard-bottom">
        <section class="skeleton-stack">
          <div class="skeleton-row">${shimmer('160px', '22px')}${shimmer('88px', '24px')}</div>
          <div class="slot-list">${slots}</div>
        </section>
        ${panchangSkeleton}
      </div>`;
  }
  return `<div role="status" aria-label="Loading from Goodtime"><span class="sr-only">Loading from Goodtime…</span><div aria-hidden="true">${body}</div></div>`;
}

export function previewLoadingView() {
  return `<div class="card settings-card preview-card skeleton-stack" role="status" aria-label="Recalculating live preview">
    <span class="sr-only">Recalculating live preview…</span>
    ${shimmer('180px', '16px')}
    <div class="slot-list" aria-hidden="true">
      <div class="card skeleton-slot">${shimmer('85%', '12px')}${shimmer('60%', '12px')}${shimmer('100%', '20px', true)}</div>
      <div class="card skeleton-slot">${shimmer('85%', '12px')}${shimmer('60%', '12px')}${shimmer('100%', '20px', true)}</div>
    </div>
  </div>`;
}

export const alertView = (failure, retryable = true) => failure ? `<div class="live-alert" role="alert"><p>${esc(failure)}</p>${retryable ? button('retry', 'Retry') : ''}</div>` : '';

export function emptyView(title = 'Set up your first profile') {
  return `<section class="card live-empty"><h2>${title}</h2>
    <p>Choose a language, enter your birth details, and set your location to see your Panchang and timing windows.</p>
    <a href="#onboarding" class="button primary">Start onboarding ${icon('arrow-right')}</a>
  </section>`;
}

export function accountTools(profile, session, stars) {
  return `<div class="account-row"><span class="muted">Active profile</span>
    <label class="sr-only" for="active-profile">Active profile</label>
    <select id="active-profile" name="activeProfile">${session.profiles.map(entry =>
    option(entry.id, `${entry.profileName} · ${starName(entry.birthNakshatra, stars)}${entry.id === session.activeProfileId ? ' (active)' : ''}`, profile.id)).join('')}</select>
    <a class="button soft" href="#profiles">${icon('settings')} Profiles</a>
  </div>`;
}

function timingRows(slots, zone, clock, current = null, filter = '') {
  const rows = slots.map((slot, index) => ({ slot, index })).filter(({ slot }) => !filter || slot.status === filter);
  return rows.map(({ slot, index }) => `<article class="card slot ${current?.from === slot.from && current?.to === slot.to ? 'current-slot' : ''}">
    <time>${range(slot.from, slot.to, zone, clock)}</time>
    <span class="slot-reason">${esc(factors[slot.primaryFactor] || titleCase(slot.primaryFactor))}</span>${badge(slot.status)}
    <button class="icon-button slot-info" type="button" data-slot="${index}" aria-label="About this time slot">${icon('info')}</button>
  </article>`).join('') || '<p class="muted">No timing windows match this view.</p>';
}

export function dashboard({ now, day, profile, session, stars, clock, filter, page, hasMore }) {
  const date = day.panchang.date;
  const zone = profile.timezone;
  const today = now.date;
  const isToday = date === today;
  const current = isToday ? now.current : null;
  const first = day.slots.find(slot => slot.status === 'GOOD');
  const marker = Date.parse(isToday ? now.now : day.panchang.sunrise || day.panchang.start);
  const activeElement = elements => elements.find(element => Date.parse(element.from) <= marker && marker < Date.parse(element.to));
  const nakshatra = isToday ? now.currentNakshatra : activeElement(day.panchang.nakshatra);
  const tithi = isToday ? now.currentTithi : activeElement(day.panchang.tithi);
  const link = (target, label, id) => `<a class="button soft" id="${id}" href="#timeline/${target}">${label}</a>`;
  return `${accountTools(profile, session, stars)}
  <div class="dashboard-top">
    <section class="card now-card" aria-label="${isToday ? 'Current status' : 'First good window'}">
      <div class="spread"><span class="caption">${isToday ? 'RIGHT NOW' : 'FIRST GOOD WINDOW'}</span>${badge((current || first)?.status, ' for you')}</div>
      <p class="now-time" ${isToday ? 'data-live-clock' : ''}>${isToday ? time(now.now, zone, clock) : first ? time(first.from, zone, clock) : 'No Good window'}</p>
      <p class="now-elements">${esc(nakshatra?.name || 'Nakshatra unavailable')} <span>·</span> ${esc(tithi?.name || 'Tithi unavailable')}</p>
      ${isToday && now.nextTransitionAt
    ? `<p class="window-description">Next change at ${time(now.nextTransitionAt, zone, clock)} <span data-countdown></span></p>
       <div class="progress" aria-hidden="true"><span data-live-progress></span></div>`
    : `<p class="window-description">${esc(first?.explanation || '')}</p>`}
      <div class="location-actions"><span class="button location-chip">${icon('map-pin')}${esc(placeLabel(profile))}</span>
        ${button('refresh-location', 'Refresh Location', 'locate-fixed')}</div>
    </section>
    <section class="card date-card" aria-label="Browse daily timings">
      <div class="spread"><a class="month-link" href="#calendar">${monthTitle(date.slice(0, 7))} ${icon('chevron-down')}</a>
        <a class="today-chip" href="#today">Today · ${dateLabel(today, { month: 'short', day: 'numeric' })}</a></div>
      <div class="date-strip">${Array.from({ length: 7 }, (_, index) => {
    const selected = shiftDate(date, index - 3);
    return validDate(selected) ? `<a href="#day/${selected}" aria-label="${dateLabel(selected)}" ${selected === date ? 'aria-current="date"' : ''}>
      <span>${dateLabel(selected, { weekday: 'short' })}</span><strong>${selected.slice(-2)}</strong></a>` : '<span></span>';
  }).join('')}</div>
      <p class="day-caption">${esc(day.panchang.calendar.masa)} · ${esc(day.panchang.calendar.samvatsaram)}</p>
      ${isToday || page > 1 ? `<div class="timeline-pagination">${page > 1 ? link(page - 1, 'Previous day', 'previous-day') : ''}${hasMore ? link(page + 1, 'Next day', 'next-day') : ''}</div>` : ''}
    </section>
  </div>
  <div class="dashboard-bottom">
    <section><div class="spread slots-heading"><h2>${isToday ? 'Today’s Time Slots' : shortDay(date) + ' Time Slots'}</h2>
      <select id="window-filter" name="windowFilter" aria-label="Filter time slots">${option('', `${day.slots.length} windows`, filter)}
      ${Object.entries(statuses).map(([id, value]) => option(id, value[0], filter)).join('')}</select>
    </div><div class="slot-list">${timingRows(day.slots, zone, clock, current, filter)}</div></section>
    ${panchangCard(day, zone, clock)}
  </div>`;
}

export function panchangCard({ panchang: p, festivals }, zone, clock, standalone = false) {
  const pair = (label, value) => `<div><dt>${label}</dt><dd>${esc(value)}</dd></div>`;
  const transitions = values => values.map((element, index) => `${element.name}${element.rashi ? ` (${element.rashi})` : ''}${index < values.length - 1 ? ' until ' + time(element.to, zone, clock) : ''}`).join(' · ');
  const names = Object.entries(factors).filter(([factor]) => p.intervals.some(interval => interval.factor === factor));
  const periods = ([factor, label]) => pair(label, p.intervals.filter(interval => interval.factor === factor)
    .map(interval => (factor === 'CHOGHADIYA' || factor === 'GOWRI' ? interval.label + ' · ' : '')
      + range(interval.from, interval.to, zone, clock)).join(' · '));
  return `<section class="card panchang-card" aria-label="Daily Panchang details">
    <div class="spread"><h2>Daily Panchang</h2><span class="muted">${shortDay(p.date)}</span></div>
    <dl class="panchang-grid">
      ${pair('Tithi', transitions(p.tithi) || 'Unavailable')}${pair('Nakshatra', transitions(p.nakshatra) || 'Unavailable')}
      ${pair('Sunrise', time(p.sunrise, zone, clock))}${pair('Sunset', time(p.sunset, zone, clock))}
      ${names.filter(([factor]) => ['VARJYAM', 'AMRUTHA_GADIYALU', 'RAHU_KALAM', 'YAMA_GANDAM'].includes(factor)).map(periods).join('')}
    </dl>
    <details class="panchang-more" ${standalone ? 'open' : ''}><summary>More Panchang details ${icon('chevron-down')}</summary>
      <label class="inline-date" for="panchang-date">Panchang date <input id="panchang-date" name="panchangDate" data-panchang-date type="date" value="${p.date}" min="1900-01-01" max="2100-12-31"></label>
      <dl class="panchang-grid">
        ${pair('Samvatsaram', p.calendar.samvatsaram)}${pair('Ayanam', p.calendar.ayanam)}
        ${pair('Ritu', p.calendar.ritu)}${pair('Masa', `${p.calendar.adhikaMasa ? 'Adhika ' : ''}${p.calendar.masa}`)}
        ${p.yoga.length ? pair('Yoga', transitions(p.yoga)) : ''}${p.karana.length ? pair('Karana', transitions(p.karana)) : ''}
        ${names.filter(([factor]) => ['DURMUHURTHAM', 'GULIKA_KALAM', 'CHOGHADIYA', 'GOWRI'].includes(factor)).map(periods).join('')}
      </dl>
    </details>
    ${festivals.map(festival => `<p class="observance">${esc(festival.name)}</p>`).join('')}
    ${p.warnings.map(warning => `<p class="feedback">${esc(warning)}</p>`).join('')}
  </section>`;
}

export function calendarView(calendar, selectedDate, clock) {
  const date = calendar.days.find(day => day.date === selectedDate) || calendar.days[0];
  const month = date.date.slice(0, 7);
  const offset = new Date(`${month}-01T12:00:00Z`).getUTCDay();
  const arrow = (action, label, glyph) => `<button type="button" class="icon-button" data-action="${action}" aria-label="${label}">${icon(glyph)}</button>`;
  return `<section aria-labelledby="calendar-title">
    <div class="spread calendar-heading"><div class="month-controls"><h2 id="calendar-title">${monthTitle(month)}</h2>
      ${arrow('previous-month', 'Previous month', 'chevron-left')}${arrow('next-month', 'Next month', 'chevron-right')}</div>
      <span class="button tradition-button">${esc(titleCase(calendar.location.tradition))} Panchang · ${esc(placeLabel(calendar.location))}</span></div>
    <div class="calendar-layout"><div class="card calendar-card"><div class="calendar-grid">
      ${['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].map(name => `<span class="weekday">${name}</span>`).join('')}
      ${'<span aria-hidden="true"></span>'.repeat(offset)}
      ${calendar.days.map(day => `<button type="button" class="calendar-day" data-date="${day.date}" aria-label="${dateLabel(day.date)}" aria-pressed="${day.date === date.date}">
        <strong>${Number(day.date.slice(-2))}</strong><i class="${day.goodWindowCount ? 'good' : 'okay'}" aria-hidden="true"></i></button>`).join('')}
    </div></div>
    <aside class="calendar-aside"><section class="card calendar-detail"><div class="spread"><h2>${shortDay(date.date)}</h2>
      <span class="badge ${date.goodWindowCount ? 'good' : 'okay'}"><i></i>${date.goodWindowCount} Good Windows</span></div>
      <p>${esc(date.tithi || 'Tithi unavailable')} · ${esc(date.nakshatra || 'Nakshatra unavailable')}</p>
      <p>Sunrise ${time(date.sunrise, calendar.location.timezone, clock)} · Sunset ${time(date.sunset, calendar.location.timezone, clock)}</p>
      <div class="day-links"><a href="#day/${date.date}">View time slots ${icon('arrow-right')}</a><a href="#panchang/${date.date}">Panchang ${icon('arrow-right')}</a></div>
      </section><section class="card festival-card"><h2>Festivals This Month</h2>
      ${calendar.festivals.length ? `<ul>${calendar.festivals.map(festival => `<li><button type="button" data-date="${festival.date}">
        <span><strong>${esc(festival.name)}</strong><small>${esc(festival.description)}</small></span>
        <span>${dateLabel(festival.date, { month: 'short', day: 'numeric' })}</span></button></li>`).join('')}</ul>`
    : '<p>No observances are listed for this month and tradition.</p>'}
    </section></aside></div></section>`;
}

export function colorGuide(colors) {
  return `<section class="color-guide"><h2>How to Read Your Day</h2>
    ${colors.map(color => `<div class="card color-row"><span class="badge ${statuses[color.status][1]}"><i></i>${esc(color.label)}</span>
      <p>${esc(color.description)}</p></div>`).join('')}</section>`;
}

export function locationControls(state) {
  return `<div class="location-controls">
    ${button('live-location', 'Use My Live Location', 'locate-fixed', 'yellow')}
    ${state.location ? `<p class="feedback" role="status"><strong>${esc(placeLabel(state.location))}</strong>
      <br>Coordinates: ${coordinatesLabel(state.location)}
      ${state.accuracy === null ? '' : `· Device accuracy ±${accuracyLabel(state.accuracy)}`}
      <br>Time zone: ${esc(timeZoneLabel(state.location.timezone))}</p>` : ''}
    <p class="feedback" id="geo-status" role="status">${esc(state.message)}</p>
    ${state.approximate ? button('approximate-location', 'Use Anyway') : ''}
    ${state.denied ? button('fallback-location', 'Use Amaravati, India as fallback') : ''}
    <div class="city-search">
      <label for="city-query">Search city or town<input id="city-query" name="cityQuery" type="search" data-city-query value="${esc(state.cityQuery)}" maxlength="100"
        autocomplete="off" placeholder="Search city or town, e.g. Rajahmundry, Vijayawada, Visakhapatnam"></label>
      <div data-city-results>${citySearchResults(state)}</div>
    </div>
    <details class="manual-location" ${state.manualOpen ? 'open' : ''}><summary>Enter coordinates manually</summary>
      <div class="form-columns"><label>Latitude<input type="number" name="lat" min="-90" max="90" step="any" value="${esc(state.manual.lat)}"></label>
      <label>Longitude<input type="number" name="lng" min="-180" max="180" step="any" value="${esc(state.manual.lng)}"></label></div>
      <label>Time zone<input name="tz" value="${esc(state.manual.tz)}" placeholder="IANA time zone"></label>
      <label>Location label <span class="muted">(optional)</span><input name="label" value="${esc(state.manual.label)}" maxlength="160"></label>
      ${button('manual-location', 'Use These Coordinates')}
    </details>
  </div>`;
}

export function citySearchResults(state) {
  if (state.citySearching) return '<p class="feedback" role="status">Searching cities and towns…</p>';
  if (state.cityError) return `<p class="feedback" role="status">${esc(state.cityError)}</p>${button('retry-city', 'Retry search')}`;
  if (!state.cityResults) return '';
  if (!state.cityResults.length) return '<p class="feedback" role="status">No matching city or town found. Try a different spelling or enter coordinates.</p>';
  return `<ul class="city-results" aria-label="Matching locations">${state.cityResults.map((place, index) =>
    `<li><button type="button" class="button soft" data-city-choice="${index}">${esc(place.label)}</button></li>`).join('')}</ul>`;
}

export function wizardView(wizard, meta, busy, clock) {
  const step = wizard.step;
  const title = ['Language, Birth Date & Location', 'Birth Time', 'Review Profile'][step - 1];
  const year = new Date().getFullYear();
  const list = (count, valueAt, labelAt, selected) => Array.from({ length: count }, (_, i) => option(valueAt(i), labelAt(i), selected)).join('');
  let content;
  if (step === 1) {
    content = `<h2>Set Up Your Profile</h2><p class="wizard-intro">Enter your birth date and choose the location to use for the lookup and daily timings.</p>
    <section class="card wizard-card"><label>Profile name<input name="profileName" maxlength="80" value="${esc(wizard.profileName)}" required></label>
      <label>Preferred Language<select name="languageCode">${meta.languages.map(language => option(language.code, language.nativeName, wizard.languageCode)).join('')}</select></label></section>
    <section class="card wizard-card"><h2>Date of Birth</h2><div class="form-columns dob-columns">
      <label>Day<select name="day" aria-label="Day" required>${option('', 'Day', wizard.day)}${list(31, i => String(i + 1), i => i + 1, wizard.day)}</select></label>
      <label>Month<select name="month" aria-label="Month" required>${option('', 'Month', wizard.month)}${list(12, i => String(i + 1),
    i => dateLabel(`${year}-${String(i + 1).padStart(2, '0')}-01`, { month: 'short' }), wizard.month)}</select></label>
      <label>Year<select name="year" aria-label="Year" required>${option('', 'Year', wizard.year)}${list(year - 1899, i => String(year - i), i => year - i, wizard.year)}</select></label>
    </div></section>
    <section class="card wizard-card"><h2>Set Your Location</h2>${locationControls(wizard)}</section>`;
  } else if (step === 2) {
    content = `<h2>Select Your Birth Time Window</h2><p class="wizard-intro">${dateLabel(wizard.dob)} · ${esc(timeZoneLabel(wizard.location.timezone))}</p>
      ${wizard.windows.map((window, index) => `<label class="card birth-choice"><span>
        <small>${range(window.from, window.to, wizard.location.timezone, clock)}</small>
        <strong>${esc(window.name)} Nakshatra</strong><small>${esc(window.rashi)}</small></span>
        <input type="radio" name="birthWindow" value="${index}" ${wizard.birthWindow === String(index) ? 'checked' : ''}></label>`).join('')}
      <label class="card birth-choice"><span><strong>I don’t know my birth time</strong><small>Use general timings for your location.</small></span>
        <input type="radio" name="birthWindow" value="unknown" ${wizard.birthWindow === 'unknown' ? 'checked' : ''}></label>`;
  } else {
    const star = wizard.birthWindow === 'unknown' ? 'Unknown' : wizard.windows[Number(wizard.birthWindow)].name;
    const language = meta.languages.find(item => item.code === wizard.languageCode)?.nativeName || wizard.languageCode;
    content = `<div class="location-guide"><section class="card wizard-card location-card"><h2>Review Your Profile</h2><dl class="review-fields">
      <div><dt>Profile name</dt><dd>${esc(wizard.profileName)}</dd></div><div><dt>Preferred language</dt><dd>${esc(language)}</dd></div><div><dt>Birth date</dt><dd>${dateLabel(wizard.dob)}</dd></div>
      <div><dt>Birth Nakshatra</dt><dd>${esc(star)}</dd></div><div><dt>Location</dt><dd>${esc(placeLabel(wizard.location))}</dd></div>
      <div><dt>Coordinates</dt><dd>${coordinatesLabel(wizard.location)}</dd></div>
      <div><dt>Time zone</dt><dd>${esc(timeZoneLabel(wizard.location.timezone))}</dd></div></dl></section>${colorGuide(meta.colors)}</div>`;
  }
  return `<div class="wizard-screen"><div class="wizard ${step === 3 ? 'wide' : ''}">
    <div class="wizard-progress"><div class="spread">
      ${step > 1 ? button('wizard-back', `Step ${step} of 3`, 'arrow-left') : '<span>Step 1 of 3</span>'}<span>${title}</span></div>
      <div class="progress"><span style="width:${step / 3 * 100}%"></span></div></div>
    <form data-form="wizard">${content}
      <button class="button primary wizard-submit" type="submit" ${busy ? 'disabled' : ''}>${busy ? 'Working…' : step === 3 ? 'View My Good Times' : 'Continue'} ${icon('arrow-right')}</button>
    </form><a class="wizard-exit" href="#home">Back to Goodtime</a></div></div>`;
}

export function profilesView(session, profile, draft, meta, clock, preview, busy, saveMessage = '') {
  return `<section aria-label="Profiles and calculation settings"><div class="profile-tabs" aria-label="Profiles">
    ${session.profiles.map(entry => `<div class="profile-pill">
      <button type="button" class="button ${profile.id === entry.id ? 'primary' : 'soft'}" data-edit="${entry.id}" aria-pressed="${profile.id === entry.id}">
        ${esc(entry.profileName)} · ${esc(starName(entry.birthNakshatra, meta.stars))}${entry.id === session.activeProfileId ? ' · Active' : ''}</button>
      <button type="button" class="button profile-remove" data-remove="${entry.id}" aria-label="Remove profile ${esc(entry.profileName)}" title="Remove profile ${esc(entry.profileName)}">${icon('trash-2')}</button>
    </div>`).join('')}
    <a class="button soft" href="#onboarding">${icon('plus')} Add Profile</a>
  </div><form class="settings-layout" data-form="settings">
    <div class="settings-column"><section class="card settings-card"><h2>Profile Details</h2>
      <label>Profile name<input name="profileName" type="text" maxlength="80" value="${esc(draft.profileName)}" required></label>
      <div class="form-columns"><label>Language<select name="languageCode">${meta.languages.map(language => option(language.code, language.nativeName, draft.languageCode)).join('')}</select></label>
      <label>Birth Nakshatra<select name="birthNakshatra">${option('UNKNOWN', 'Unknown / General timings', draft.birthNakshatra)}
        ${meta.stars.map(star => option(star.code, star.name, draft.birthNakshatra)).join('')}</select></label></div>
      <div class="spread settings-location"><div><strong>Location</strong><span>${esc(placeLabel(profile))}</span>
        <span>Coordinates: ${coordinatesLabel(profile)}</span><span>Time zone: ${esc(timeZoneLabel(profile.timezone))}</span>
        </div>${button('edit-location', 'Change location', 'locate-fixed', 'yellow')}</div>
      <label>Panchang tradition<select name="tradition">${option('AUTO', 'Automatic (based on location)', draft.tradition)}
        ${meta.traditions.map(tradition => option(tradition.code, tradition.name, draft.tradition)).join('')}</select></label>
      <div class="profile-tools">${profile.id !== session.activeProfileId ? button('activate', 'Make active') : ''}${button('delete-profile', 'Remove profile', 'trash-2', 'danger-outline')}</div>
    </section><section class="card settings-card fields-card"><h2>Display Fields</h2>
      ${displayFields.map(([field, label]) => `<label>${label}<input type="checkbox" name="${field}" ${draft[field] ? 'checked' : ''}></label>`).join('')}
      <label>Time Format<select name="clock">${option('12', '12 hour', clock)}${option('24', '24 hour', clock)}</select></label>
    </section></div>
    <div class="settings-column"><section class="card settings-card"><h2>Good Time Calculation Rules</h2>
      ${rules.map(([field,, label]) => `<fieldset class="rule"><legend>${label}</legend><div class="rule-options">
        ${Object.entries(ruleChoices).map(([value, text]) => `<label><input type="radio" name="${field}" value="${value}" ${draft[field] === value ? 'checked' : ''}><span>${text}</span></label>`).join('')}
      </div></fieldset>`).join('')}
    </section><div id="rule-preview">${preview}</div>${saveMessage ? `<p class="feedback save-status" role="status">${esc(saveMessage)}</p>` : ''}<button type="submit" class="button primary save-settings" ${busy ? 'disabled' : ''}>Save Settings</button></div>
  </form></section>`;
}

export function previewView(day, zone, clock) {
  return day ? `<details class="card settings-card preview-card" open><summary>Live preview · ${shortDay(day.panchang.date)}</summary>
    <div class="slot-list">${timingRows(day.slots, zone, clock)}</div></details>` : '';
}
