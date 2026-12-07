import { dateLabel } from './data.js';
import { badge, esc, icon, placeLabel, range, time, timeZoneLabel } from './views.js';
import './landing.css';

function timingCards(now, clock) {
  const { panchang: data, current, location, date } = now;
  const zone = location.timezone;
  const instant = Date.parse(now.now);
  const isDaylight = data.sunrise && data.sunset && instant >= Date.parse(data.sunrise) && instant < Date.parse(data.sunset);
  const highlights = [['Amrutha Gadiyalu', 'Amrutha'], ['Varjyam', 'Varjyam']];
  return `<figure class="landing-figure" aria-label="Timing for ${esc(placeLabel(location))}">
    <div class="timing-cards">
      <section class="timing-card timing-card-daily" aria-label="Daily Panchang">
        <div class="timing-card-inner">
          <div class="daily-card-copy">
            <h2>Daily Panchang</h2>
            <span class="timing-sun">${icon('sun')}</span>
            <strong>${dateLabel(date, { weekday: 'short', month: 'short', day: 'numeric' })}</strong>
            <p>${esc(now.currentTithi?.name || 'Unavailable')} · ${esc(now.currentNakshatra?.name || 'Unavailable')}</p>
            <dl><div><dt>Sunrise</dt><dd>${time(data.sunrise, zone, clock)}</dd></div><div><dt>Sunset</dt><dd>${time(data.sunset, zone, clock)}</dd></div></dl>
          </div>
        </div>
      </section>
      <section class="timing-card timing-card-now" aria-label="Current local time">
        <div class="timing-card-inner">
          <div class="timing-card-heading"><h2>Right now</h2><span>${esc(placeLabel(location))}</span></div>
          <span class="timing-sky">${icon(isDaylight ? 'sun' : 'moon')}</span>
          <strong class="digital-time" data-live-clock>${time(now.now, zone, clock)}</strong>
          ${badge(current?.status, ' for you')}
          <dl class="timing-highlights">${highlights.map(([key, label]) => {
    const periods = data.intervals.filter(period => period.label === key);
    const chosen = periods.find(period => Date.parse(period.to) > instant) || periods[0];
    return chosen ? `<div><dt>${label}</dt><dd>${range(chosen.from, chosen.to, zone, clock)}</dd></div>` : '';
  }).join('')}</dl>
        </div>
      </section>
    </div>
    <figcaption>${esc(timeZoneLabel(location.timezone))}${now.nextTransitionAt ? ' <span data-countdown></span>' : ''}</figcaption>
  </figure>`;
}

export function landingHeader(brand) {
  return `<header class="landing-header">
    <a href="#home" aria-label="Goodtime home">${brand('Goodtime.today')}</a>
    <nav aria-label="Main navigation">
      <a href="#today">Today’s Timings</a><a href="#calendar">Monthly Calendar</a><a href="#profiles">Profiles</a><a href="#guide">Color Guide</a>
    </nav>
    <a class="landing-button landing-secondary header-dashboard" href="#today">Open Dashboard</a>
  </header>`;
}

export function landingView(now, clock, timingState) {
  const cards = [
    ['clock-3', 'Know when to begin', 'See Good, Okay, and Not Good windows at a glance. Find a favorable time for an important start and use routine windows for everyday work.'],
    ['calendar-days', 'Understand the Panchang', 'Explore Tithi, Nakshatra, sunrise, and traditional periods like Rahu Kalam. Use the monthly calendar to look ahead at dates and observances.'],
    ['map-pin', 'Plan for your location', 'Choose your city to see timings in local time. Add your birth star if you want a personalized view, or browse the general timings on their own.'],
  ];
  return `<section class="landing-hero" aria-labelledby="landing-title">
        <div class="landing-intro">
          <p class="landing-eyebrow"><i></i> Personalized Hindu Panchang</p>
          <h1 id="landing-title">Know Your Good<br class="landing-title-break"> Time Every Day</h1>
          <p class="landing-description">Find Good, Okay, and Not Good timing windows from the Hindu Panchang. Check your city’s timings or use your birth star to plan important beginnings with more confidence.</p>
          <div class="landing-actions">
            <a class="landing-button landing-primary" href="#onboarding">Find My Good Times ${icon('arrow-right')}</a>
            <a class="landing-button landing-secondary" href="#today">View Today’s Panchang</a>
          </div>
        </div>
        ${now ? timingCards(now, clock) : `<div class="card live-empty landing-empty">
          <h2>${timingState ? esc(timingState) : 'Your timings start here'}</h2>
          ${timingState ? '' : '<p>Set up a profile with your location to see your local clock and live daily Panchang.</p><a href="#onboarding" class="button soft">Set up a profile</a>'}
        </div>`}
      </section>
      <section class="landing-about" aria-labelledby="landing-about-title">
        <div class="landing-about-heading">
          <h2 id="landing-about-title">Why Goodtime exists</h2>
          <p>Goodtime makes traditional Panchang timings easier to understand and use when planning your day.</p>
        </div>
        <div class="landing-cards">${cards.map(([glyph, heading, description]) => `<article class="landing-card">
          <span class="landing-card-icon">${icon(glyph)}</span><h3>${heading}</h3><p>${description}</p>
        </article>`).join('')}</div>
      </section>`;
}
