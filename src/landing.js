import { nakshatraName, t } from './i18n.js';
import { dateLabel } from './data.js';
import { badge, esc, icon, placeLabel, range, time, timeZoneLabel } from './views.js';
import './landing.css';

function timingCards(now, clock) {
  const { panchang: data, current, location, date } = now;
  const zone = location.timezone;
  const instant = Date.parse(now.now);
  const isDaylight = data.sunrise && data.sunset && instant >= Date.parse(data.sunrise) && instant < Date.parse(data.sunset);
  const highlights = [['Amrutha Gadiyalu', 'Amrutha'], ['Varjyam', 'Varjyam']];
  return `<figure class="landing-figure" aria-label="${esc(t('Timing for {place}', { place: placeLabel(location) }))}">
    <div class="timing-cards">
      <section class="timing-card timing-card-daily" aria-label="${esc(t("Daily Panchang"))}">
        <div class="timing-card-inner">
          <div class="daily-card-copy">
            <h2>${esc(t("Daily Panchang"))}</h2>
            <span class="timing-sun">${icon('sun')}</span>
            <strong>${dateLabel(date, { weekday: 'short', month: 'short', day: 'numeric' })}</strong>
            <p>${esc(t(now.currentTithi?.name || 'Unavailable'))} · ${esc(now.currentNakshatra ? nakshatraName(now.currentNakshatra.name, now.currentNakshatra.number) : t('Unavailable'))}</p>
            <dl><div><dt>${esc(t("Sunrise"))}</dt><dd>${time(data.sunrise, zone, clock)}</dd></div><div><dt>${esc(t("Sunset"))}</dt><dd>${time(data.sunset, zone, clock)}</dd></div></dl>
          </div>
        </div>
      </section>
      <section class="timing-card timing-card-now" aria-label="${esc(t("Current local time"))}">
        <div class="timing-card-inner">
          <div class="timing-card-heading"><h2>${esc(t("Right now"))}</h2><span>${esc(placeLabel(location))}</span></div>
          <span class="timing-sky">${icon(isDaylight ? 'sun' : 'moon')}</span>
          <strong class="digital-time" data-live-clock>${time(now.now, zone, clock)}</strong>
          ${badge(current?.status, ' for you')}
          <dl class="timing-highlights">${highlights.map(([key, label]) => {
    const periods = data.intervals.filter(period => period.label === key);
    const chosen = periods.find(period => Date.parse(period.to) > instant) || periods[0];
    return chosen ? `<div><dt>${esc(t(label))}</dt><dd>${range(chosen.from, chosen.to, zone, clock)}</dd></div>` : '';
  }).join('')}</dl>
        </div>
      </section>
    </div>
    <figcaption>${esc(timeZoneLabel(location.timezone))}${now.nextTransitionAt ? ' <span data-countdown></span>' : ''}</figcaption>
  </figure>`;
}

export function landingHeader(brand, auth, installControl = '') {
  const user = auth?.authenticated ? auth.user : null;
  const accountAction = user
    ? `<details class="account-menu">
        <summary class="header-auth-pill" aria-label="${esc(t("Account menu"))}">
          ${user.avatarUrl ? `<img src="${esc(user.avatarUrl)}" alt="">` : ''}
          <span>${esc(user.name || user.email)}</span>
          ${icon('chevron-down')}
        </summary>
        <div class="account-dropdown" role="menu">
          <div class="account-dropdown-meta">
            <strong>${esc(user.name || t('Google Account'))}</strong>
            <span>${esc(user.email)}</span>
          </div>
          <a href="#profiles" role="menuitem">${esc(t("Manage Profiles"))}</a>
          <a href="#login" role="menuitem">${esc(t("Account & Sync"))}</a>
          <button type="button" class="account-dropdown-logout" data-action="google-logout" role="menuitem">${esc(t("Log out"))}</button>
        </div>
      </details>`
    : `<a class="landing-button landing-secondary header-dashboard" href="#login">${esc(t("Sign in"))}</a>`;
  return `<header class="landing-header">
    <a href="#home" aria-label="${esc(t("Goodtime home"))}">${brand('Goodtime.today')}</a>
    <nav aria-label="${esc(t("Main navigation"))}">
      <a href="#today">${esc(t("Today’s Timings"))}</a><a href="#calendar">${esc(t("Monthly Calendar"))}</a><a href="#finder">${esc(t("Muhurat Finder"))}</a><a href="#profiles">${esc(t("Profiles"))}</a><a href="#guide">${esc(t("Color Guide"))}</a>
    </nav>
    <div class="header-actions">${installControl}${accountAction}</div>
  </header>`;
}

function landingSkeleton() {
  const bar = (width, height = '11px') => `<span class="shimmer-warm" style="width:${width};height:${height}"></span>`;
  return `<figure class="landing-figure" role="status" aria-label="${esc(t("Loading live timings"))}">
    <span class="sr-only">${esc(t("Loading live timings…"))}</span>
    <div class="timing-cards" aria-hidden="true">
      <section class="timing-card timing-card-daily timing-card-skeleton">
        <div class="timing-card-inner">
          <div class="daily-card-copy">
            ${bar('72%', '11px')}
            ${bar('32px', '32px')}
            ${bar('64%', '16px')}
            ${bar('88%', '11px')}
            ${bar('76%', '10px')}
          </div>
        </div>
      </section>
      <section class="timing-card timing-card-now timing-card-skeleton">
        <div class="timing-card-inner">
          <div class="timing-card-heading">${bar('42%', '11px')}${bar('36%', '11px')}</div>
          ${bar('48px', '48px')}
          ${bar('68%', '28px')}
          ${bar('48%', '18px')}
          <div class="timing-highlights">${bar('100%', '11px')}<div style="margin-top:6px">${bar('84%', '11px')}</div></div>
        </div>
      </section>
    </div>
    <figcaption><span class="shimmer" style="width:170px;height:12px;margin:6px auto 0"></span></figcaption>
  </figure>`;
}

export function landingView(now, clock, timingState) {
  const cards = [
    ['clock-3', 'Know when to begin', 'See Good, Okay, and Not Good windows at a glance. Find a favorable time for an important start and use routine windows for everyday work.'],
    ['calendar-days', 'Understand the Panchang', 'Explore Tithi, Nakshatra, sunrise, and traditional periods like Rahu Kalam. Use the monthly calendar to look ahead at dates and observances.'],
    ['map-pin', 'Plan for your location', 'Choose your city to see timings in local time. Add your birth star if you want a personalized view, or browse the general timings on their own.'],
  ];
  const heroRight = now ? timingCards(now, clock) : timingState === 'loading' ? landingSkeleton() : `<div class="card live-empty landing-empty">
    <h2>${esc(t(timingState === 'unavailable' ? 'Live timings unavailable' : 'Your timings start here'))}</h2>
    ${timingState === 'unavailable' ? '' : `<p>${esc(t("Set up a profile with your location to see your local clock and live daily Panchang."))}</p><a href="#onboarding" class="button soft">${esc(t("Set up a profile"))}</a>`}
  </div>`;
  return `<section class="landing-hero" aria-labelledby="landing-title">
        <div class="landing-intro">
          <p class="landing-eyebrow"><i></i> ${esc(t("Personalized Hindu Panchang"))}</p>
          <h1 id="landing-title">${esc(t('Know Your Good Time Every Day'))}</h1>
          <p class="landing-description">${esc(t("Find Good, Okay, and Not Good timing windows from the Hindu Panchang. Check your city’s timings or use your birth star to plan important beginnings with more confidence."))}</p>
          <div class="landing-actions">
            <a class="landing-button landing-primary" href="#onboarding">${esc(t("Find My Good Times"))} ${icon('arrow-right')}</a>
            <a class="landing-button landing-secondary" href="#today">${esc(t("View Today’s Panchang"))}</a>
          </div>
        </div>
        ${heroRight}
      </section>
      <section class="landing-about" aria-labelledby="landing-about-title">
        <div class="landing-about-heading">
          <h2 id="landing-about-title">${esc(t("Why Goodtime exists"))}</h2>
          <p>${esc(t("Goodtime makes traditional Panchang timings easier to understand and use when planning your day."))}</p>
        </div>
        <div class="landing-cards">${cards.map(([glyph, heading, description]) => `<article class="landing-card">
          <span class="landing-card-icon">${icon(glyph)}</span><h3>${esc(t(heading))}</h3><p>${esc(t(description))}</p>
        </article>`).join('')}</div>
      </section>`;
}
