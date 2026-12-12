import {
  createIcons, ArrowLeft, ArrowRight, CalendarDays, ChevronDown, ChevronLeft, ChevronRight,
  Clock3, Info, LocateFixed, MapPin, Plus, Settings, Sun, Moon, Trash2, X,
} from 'lucide';
import { api, warmBackend } from './api.js';
import { acceptedAccuracy, accuracyLabel, findDevicePosition, normalizeTimeZone } from './location.js';
import { localDate, rules, shiftMonth, timeLabel, validDate } from './data.js';
import { landingHeader, landingView } from './landing.js';
import { loginView, mountLoginCanvas } from './login.js';
import { initializeLocale, languagePicker, locale, setLocale, t } from './i18n.js';
import { contactMarkup, information, infoMarkup } from './info.js';
import { calendarActions, finderView, reminderControls, renderSummaryCard, summaryText } from './planning.js';
import { clearReminders, enableReminders } from './reminders.js';
import { requestMobileInstall, updateInstallButtons } from './mobile-install.js';
import { readStoredValue } from './storage.js';
import {
  alertView, badge, brand, button, calendarView, citySearchResults, colorGuide, dashboard, emptyView, esc,
  icon, loadingView, locationControls, panchangCard, previewLoadingView, previewView, profilesView, range, timingExplanation, wizardView,
} from './views.js';
import './style.css';

const icons = { ArrowLeft, ArrowRight, CalendarDays, ChevronDown, ChevronLeft, ChevronRight,
  Clock3, Info, LocateFixed, MapPin, Plus, Settings, Sun, Moon, Trash2, X };
const app = document.querySelector('#app');
const dialog = document.querySelector('#dialog');
app.innerHTML = `<div class="single-page"><div class="spa-top">${landingHeader(brand, null)}</div>
  <div id="notice" class="notice"></div><main id="main" tabindex="-1"></main>
  <footer class="workspace landing-footer">${esc(t("Astralis · Daily Panchang and Muhurat"))}</footer></div>`;
const topChrome = document.querySelector('.spa-top');
const footerChrome = document.querySelector('.landing-footer');
const main = document.querySelector('#main');
const notice = document.querySelector('#notice');
const drafts = new Map();
let auth, session, metadata, failure, viewData, wizard, lookup, locationEditor, selectedProfileId, calendarMonth, calendarDate;
let previewDay, previewController, viewController, restoreFocus, bootPromise;
let filter = '';
let saveMessage = '';
let loginError = '';
let loginNotice = '';
let loginBusy = false;
let keepSignedIn = true;
let guestMode = false;
let authHint = false;
let cachedGoogleClientId = import.meta.env.VITE_GOOGLE_CLIENT_ID || '';
try {
  guestMode = readStoredValue(sessionStorage, 'astralis-guest') === '1';
  authHint = readStoredValue(localStorage, 'astralis-auth-hint') === '1';
  cachedGoogleClientId = readStoredValue(localStorage, 'astralis-google-client-id') || cachedGoogleClientId;
} catch { /* Optional. */ }
let loading = false;
let starting = true;
let mutating = false;
let locationPending = false;
let visibleHash;
let clock = '12';
let finder = { activity: 'TRAVEL', days: 14 };
let finderController;
function loadClock() {
  try {
    const storage = auth?.authenticated ? localStorage : sessionStorage;
    clock = readStoredValue(storage, 'astralis-clock-format') === '24' ? '24' : '12';
  } catch { /* Display preference is optional. */ }
}
loadClock();

const paintIcons = () => createIcons({ icons, attrs: { 'stroke-width': 1.7 } });
const activeProfile = () => session?.profiles.find(profile => profile.id === session.activeProfileId);
const profileToEdit = () => session?.profiles.find(profile => profile.id === selectedProfileId) || activeProfile();
const draftOf = profile => {
  if (!drafts.has(profile.id)) drafts.set(profile.id, { ...profile, tradition: profile.traditionOverride ? profile.tradition : 'AUTO' });
  return drafts.get(profile.id);
};

function route() {
  const [view, value] = location.hash.slice(1).split('/');
  if (view === 'login') return { view: 'login', page: 1 };
  if (['day', 'panchang'].includes(view) && validDate(value)) return { view, date: value, page: 1 };
  if (view === 'timeline' && /^\d+$/.test(value) && Number(value) >= 1 && Number(value) <= 3660) {
    return { view: 'today', page: Number(value) };
  }
  if (view === 'tomorrow') return { view: 'today', page: 2 };
  if (view === 'settings') return { view: 'profiles' };
  if (!view && !guestMode && (auth ? !auth.authenticated : !authHint)) return { view: 'login', page: 1 };
  return { view: ['today', 'calendar', 'profiles', 'guide', 'onboarding', 'finder'].includes(view) ? view : 'home', page: 1 };
}

function report(error, retry = null) {
  failure = { message: error.message || String(error), retry };
  const markup = alertView(failure.message, Boolean(retry));
  notice.innerHTML = markup;
  if (dialog.open) dialog.querySelector('[data-dialog-notice]').innerHTML = markup;
  paintIcons();
}

function clearError() {
  failure = null;
  notice.replaceChildren();
  dialog.querySelector('[data-dialog-notice]')?.replaceChildren();
}

function render() {
  const installControl = `<div class="install-action" data-install-control hidden>
    <button type="button" class="button primary" data-mobile-install data-action="install-mobile">${esc(t('Install Astralis'))}</button>
    <progress class="install-progress" data-install-progress aria-label="${esc(t('Install Astralis'))}" hidden></progress>
    <p class="install-status" data-install-status role="status" aria-atomic="true"></p>
  </div>`;
  document.querySelector('.skip').textContent = t('Skip to content');
  const { view } = route();
  const profile = activeProfile();
  const waiting = starting || loading;
  const fullBleedLogin = view === 'login';
  topChrome.hidden = fullBleedLogin;
  footerChrome.hidden = fullBleedLogin;
  if (!fullBleedLogin) {
    topChrome.innerHTML = landingHeader(brand, auth, installControl);
    footerChrome.innerHTML = `<span>${esc(t('Astralis · Daily Panchang and Muhurat'))}</span>
      <div class="footer-links">${Object.entries(information).map(([id, [title]]) => button(id, t(title))).join('')}
      ${button('contact', t('Contact'))}${languagePicker()}</div>`;
  }
  let content = '';
  if (fullBleedLogin) {
    const existingCanvas = main.querySelector('.login-canvas');
    const existingSplit = main.querySelector('.split-card');
    if (existingCanvas && existingSplit && !auth?.authenticated) {
      const nextHtml = loginView({ auth, busy: loginBusy, error: loginError, notice: loginNotice, keepSignedIn, installControl });
      const parser = new DOMParser();
      const doc = parser.parseFromString(nextHtml, 'text/html');
      const nextPanel = doc.querySelector('.login-panel');
      const curPanel = main.querySelector('.login-panel');
      if (nextPanel && curPanel) curPanel.replaceWith(nextPanel);
    } else {
      main.innerHTML = loginView({ auth, busy: loginBusy, error: loginError, notice: loginNotice, keepSignedIn, installControl });
      mountLoginCanvas(main.querySelector('.login-canvas'));
    }
  } else if (view === 'home') {
    main.innerHTML = `<div class="landing">${landingView(viewData?.now, clock,
      waiting ? 'loading' : failure && !viewData ? 'unavailable' : '')}</div>`;
  } else {
    if (view === 'onboarding' && wizard && metadata) content = wizardView(wizard, metadata, mutating, clock);
    else if (starting) content = loadingView(view);
    else if (view === 'guide' && metadata) content = `<section class="guide-view"><h2>${esc(t("Astralis Guide"))}</h2>${colorGuide(metadata.colors)}</section>`;
    else if (!session) content = `<p class="loading-message">${esc(t("Your Astralis session is unavailable."))}</p>`;
    else if (!profile) content = emptyView();
    else if (view === 'finder') content = finderView(finder, profile, clock);
    else if (view === 'profiles' && metadata) {
      const edited = profileToEdit();
      content = profilesView(session, edited, draftOf(edited), metadata, clock, previewView(previewDay, edited.timezone, clock), mutating, saveMessage);
    } else if (loading) content = loadingView(view);
    else if (view === 'calendar' && viewData?.calendar) content = calendarView(viewData.calendar, calendarDate, clock);
    else if (view === 'panchang' && viewData?.day) {
      content = `${panchangCard(viewData.day, profile.timezone, clock, true)}
        <a class="button soft panchang-back" href="#day/${viewData.day.panchang.date}">${esc(t("View time slots"))} ${icon('arrow-right')}</a>`;
    } else if (viewData?.day) {
      content = dashboard({ ...viewData, profile, session, stars: metadata?.stars || [], clock, filter });
    } else content = `<p class="loading-message">${esc(t("Live data is unavailable."))}</p>`;
    main.innerHTML = view === 'onboarding' ? content : `<div class="workspace">${content}</div>`;
  }
  const activeLink = ({ day: 'today', panchang: 'today' })[view] || view;
  document.querySelectorAll('.landing-header nav a').forEach(link => {
    if (link.hash === `#${activeLink}`) link.setAttribute('aria-current', 'page');
    else link.removeAttribute('aria-current');
  });
  paintIcons();
  updateInstallButtons();
  tick(false);
}

function cachedMetadata() {
  try {
    const saved = JSON.parse(readStoredValue(localStorage, 'astralis-meta-v1') || 'null');
    if (saved?.languages?.length && saved?.stars?.length && saved?.traditions?.length && saved?.colors?.length) return saved;
  } catch { /* Metadata cache is optional. */ }
  return null;
}

async function fetchMetadata() {
  const [languages, stars, traditions, colors] = await Promise.all([
    api('/meta/languages'), api('/meta/nakshatras'), api('/meta/traditions'), api('/meta/color-guide'),
  ]);
  const loaded = { languages, stars, traditions, colors };
  try { localStorage.setItem('astralis-meta-v1', JSON.stringify(loaded)); } catch { /* Storage quota is optional. */ }
  return loaded;
}

function persistAuthHints(loadedAuth) {
  try {
    if (loadedAuth?.authenticated) localStorage.setItem('astralis-auth-hint', '1');
    else localStorage.removeItem('astralis-auth-hint');
    if (loadedAuth?.googleClientId) {
      cachedGoogleClientId = loadedAuth.googleClientId;
      localStorage.setItem('astralis-google-client-id', loadedAuth.googleClientId);
    }
  } catch { /* Optional. */ }
}

function boot() {
  bootPromise = runBoot();
  return bootPromise;
}

async function runBoot() {
  starting = true;
  clearError();
  metadata = cachedMetadata();
  warmBackend();
  render();
  const currentInitialView = route().view;
  try {
    auth = await api('/auth/session');
    const metaPromise = metadata ? Promise.resolve(metadata) : fetchMetadata();
    const needsMetaImmediately = ['onboarding', 'profiles', 'guide'].includes(currentInitialView);
    if (needsMetaImmediately) {
      const [loadedSession, loadedMeta] = await Promise.all([api('/profiles'), metaPromise]);
      session = loadedSession;
      metadata = loadedMeta;
    } else {
      void metaPromise.then(loaded => {
        metadata = loaded;
        const currentView = route().view;
        if (currentView === 'onboarding' && !wizard && metadata) initWizard();
        if (!loading && !starting && ['today', 'day', 'onboarding', 'profiles', 'guide'].includes(currentView)) render();
      }).catch(error => {
        if (['onboarding', 'profiles', 'guide'].includes(route().view)) report(error, boot);
      });
      session = await api('/profiles');
    }
    persistAuthHints(auth);
    authHint = Boolean(auth?.authenticated);
    initializeLocale(activeProfile()?.languageCode, auth.authenticated);
    loadClock();
  } catch (error) {
    session = null;
    if (route().view !== 'login') report(error, boot);
  } finally {
    starting = false;
  }
  await loadView();
}

async function loadView() {
  viewController?.abort();
  const controller = new AbortController();
  viewController = controller;
  const { view, date, page } = route();
  const profile = activeProfile();
  viewData = null;
  if (view === 'onboarding' && !wizard && metadata) initWizard();
  loading = Boolean(profile && ['home', 'today', 'day', 'panchang', 'calendar', 'login'].includes(view));
  render();
  if (!loading) return;
  const query = { profileId: profile.id };
  try {
    if (view === 'calendar') {
      const currentMonth = localDate(profile.timezone).slice(0, 7);
      calendarMonth ||= currentMonth;
      if (!calendarDate && calendarMonth === currentMonth) calendarDate = localDate(profile.timezone);
      const [year, month] = calendarMonth.split('-');
      const response = await api(`/calendar/${year}/${month}`, { query, signal: controller.signal });
      if (controller.signal.aborted) return;
      viewData = { calendar: response };
    } else if (view === 'home' || view === 'login') {
      const now = await api('/muhurat/now', { query, signal: controller.signal });
      if (!controller.signal.aborted) viewData = { now, checkedAt: performance.now() };
    } else {
      const targetDate = date || localDate(profile.timezone);
      const [now, timeline] = await Promise.all([
        api('/muhurat/now', { query, signal: controller.signal }),
        api('/muhurat/timeline', { query: { ...query, startDate: targetDate, days: 1, page }, signal: controller.signal }),
      ]);
      if (!controller.signal.aborted) {
        viewData = { now, checkedAt: performance.now(), day: timeline.timeline[0], page, hasMore: Boolean(timeline.nextStartDate) };
      }
    }
  } catch (error) {
    if (!controller.signal.aborted) report(error, () => { clearError(); return loadView(); });
  } finally {
    if (!controller.signal.aborted) { loading = false; render(); }
  }
}

function navigate() {
  finderController?.abort();
  finder = { ...finder, result: null, error: '', loading: false };
  visibleHash = location.hash;
  const { view } = route();
  if (view !== 'onboarding') {
    wizard?.reading?.abort();
    wizard?.citySearch?.abort();
    wizard = null;
    lookup?.controller.abort();
    lookup = null;
  }
  if (locationEditor && dialog.open) {
    locationEditor.reading?.abort();
    locationEditor.citySearch?.abort();
    dialog.close();
  }
  filter = '';
  saveMessage = '';
  clearPreview();
  if (session && metadata) clearError();
  void loadView();
  main.focus({ preventScroll: true });
  window.scrollTo(0, 0);
}

function openView(hash) {
  if (location.hash !== hash) history.pushState(null, '', hash);
  navigate();
}

async function runFinder(form) {
  const { activity, days } = Object.fromEntries(new FormData(form));
  const profile = activeProfile();
  if (!profile) return;
  finderController?.abort();
  finderController = new AbortController();
  const { signal } = finderController;
  finder = { activity, days: Number(days), loading: true };
  render();
  try {
    const result = await api('/muhurat/finder', { query: { profileId: profile.id, activity, days }, signal });
    if (!signal.aborted) finder.result = result;
  } catch (error) {
    if (!signal.aborted) finder.error = error.message;
  } finally {
    if (!signal.aborted) { finder.loading = false; render(); }
  }
}

async function submitContact(form) {
  const submit = form.querySelector('button[type="submit"]');
  const status = form.querySelector('[data-contact-result]');
  submit.disabled = true;
  try {
    const { email, message } = Object.fromEntries(new FormData(form));
    await api('/contact', { method: 'POST', body: { email: email.trim(), message: message.trim() } });
    form.reset();
    status.textContent = t('Thanks. Your message was sent.');
  } catch (error) {
    status.textContent = t(error.message);
  } finally {
    submit.disabled = false;
  }
}

function showShareSummary() {
  const day = viewData?.day;
  const profile = activeProfile();
  if (!day || !profile) return;
  const browserZone = normalizeTimeZone(Intl.DateTimeFormat().resolvedOptions().timeZone);
  const zones = [...new Set([profile.timezone, browserZone, 'UTC', ...(Intl.supportedValuesOf?.('timeZone') || [])].map(normalizeTimeZone))];
  showDialog(t('Share daily summary'), `<div class="summary-editor"><label>${esc(t('Recipient time zone'))}
    <select data-summary-zone>${zones.map(zone => `<option value="${esc(zone)}" ${zone === browserZone ? 'selected' : ''}>${esc(zone)}</option>`).join('')}</select></label>
    <pre class="summary-card" data-summary-text></pre><div class="planning-actions">
      ${button('download-summary', t('Download summary card'))}${button('copy-summary', t('Copy summary'))}
    </div><p data-summary-status role="status"></p></div>`);
  const zone = dialog.querySelector('[data-summary-zone]');
  const summary = dialog.querySelector('[data-summary-text]');
  const update = () => { summary.textContent = summaryText(day, profile, zone.value, clock); };
  zone.addEventListener('change', update);
  update();
}

async function shareSummary(action) {
  const text = dialog.querySelector('[data-summary-text]')?.textContent;
  if (!text) return;
  const status = dialog.querySelector('[data-summary-status]');
  if (action === 'copy-summary') {
    try {
      await navigator.clipboard.writeText(text);
      status.textContent = t('Summary copied.');
    } catch {
      status.textContent = t('Copy was unavailable. Use Download summary.');
    }
    return;
  }
  try {
    const link = document.createElement('a');
    const url = URL.createObjectURL(await renderSummaryCard(text));
    link.href = url;
    link.download = 'astralis-summary.png';
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  } catch (error) {
    status.textContent = t(error.message);
  }
}

async function submitReminders(form) {
  const status = dialog.querySelector('[data-reminder-status]');
  const profile = activeProfile();
  if (!profile) return;
  const values = new FormData(form);
  const factors = [values.has('rahu') && 'RAHU_KALAM', values.has('varjyam') && 'VARJYAM'].filter(Boolean);
  if (!factors.length) { status.textContent = t('Choose at least one reminder.'); return; }
  const submit = form.querySelector('[type="submit"]');
  submit.disabled = true;
  try {
    const count = await enableReminders(profile, null, Number(values.get('minutes')), factors);
    status.textContent = count
      ? t('{count} reminders scheduled. Keep this tab open.', { count })
      : t('No upcoming reminders for the next two days.');
  } catch (error) {
    if (error.name !== 'AbortError') status.textContent = t(error.message);
  } finally {
    submit.disabled = false;
  }
}

function tick(allowRefresh = true) {
  if (!viewData?.now) return;
  const { now, checkedAt, day } = viewData;
  const moment = Date.parse(now.now) + performance.now() - checkedAt;
  const remainingMs = now.remainingMinutes == null ? null : now.remainingMinutes * 60_000 - (performance.now() - checkedAt);
  if (allowRefresh && (remainingMs !== null && remainingMs <= 0
        || now.nextTransitionAt && moment >= Date.parse(now.nextTransitionAt)
        || localDate(now.location.timezone, new Date(moment)) !== now.date)) {
    void loadView();
    return;
  }
  const zone = now.location.timezone;
  main.querySelectorAll('[data-live-clock]').forEach(node => {
    node.textContent = timeLabel(moment, zone, clock, false, true);
  });
  if (remainingMs !== null) {
    const seconds = Math.max(0, Math.ceil(remainingMs / 1000));
    main.querySelectorAll('[data-countdown]').forEach(node => {
      node.textContent = '· ' + t('{minutes} min {seconds} sec remaining', {
        minutes: Math.floor(seconds / 60), seconds: String(seconds % 60).padStart(2, '0'),
      });
    });
  }
  const progress = main.querySelector('[data-live-progress]');
  if (progress && now.current && day?.panchang.date === now.date) {
    const start = Date.parse(now.current.from);
    const end = Date.parse(now.current.to);
    progress.style.width = `${Math.min(100, Math.max(0, (moment - start) * 100 / (end - start)))}%`;
  }
}

function baseLocationDraft() {
  return { manual: { lat: '', lng: '', tz: normalizeTimeZone(Intl.DateTimeFormat().resolvedOptions().timeZone), label: '' },
    denied: false, message: '', manualOpen: false, location: null, locationRequest: null,
    approximate: null, accuracy: null, cityQuery: '', cityResults: null };
}

function initWizard() {
  wizard = { ...baseLocationDraft(), step: 1, profileName: '', languageCode: locale(),
    day: '', month: '', year: '', birthWindow: 'unknown', windows: [] };
}

function wizardDate(person) {
  return [person.year, person.month.padStart(2, '0'), person.day.padStart(2, '0')].join('-');
}

function birthLookup(person, force = false) {
  const dob = wizardDate(person);
  if (!person.location || !validDate(dob)) {
    lookup?.controller.abort();
    lookup = null;
    return null;
  }
  const { latitude: lat, longitude: lng, timezone: tz } = person.location;
  const key = JSON.stringify([dob, lat, lng, tz]);
  if (!force && lookup?.key === key) return lookup.promise;
  lookup?.controller.abort();
  const controller = new AbortController();
  const promise = api('/panchang/nakshatra-windows', { query: { dob, lat, lng, tz }, signal: controller.signal })
    .catch(error => {
      if (!controller.signal.aborted && wizard === person) report(error, () => { clearError(); return birthLookup(person, true); });
      return null;
    });
  lookup = { key, promise, controller };
  return promise;
}

function showDialog(title, markup) {
  restoreFocus = document.activeElement;
  dialog.innerHTML = `<div class="spread dialog-title"><h2 id="dialog-title">${esc(title)}</h2>
    <button class="icon-button" type="button" data-action="close-dialog" aria-label="${esc(t("Close"))}">${icon('x')}</button></div><div data-dialog-notice></div>${markup}`;
  dialog.setAttribute('aria-labelledby', 'dialog-title');
  if (!dialog.open) dialog.showModal();
  paintIcons();
}

function locationPanel() {
  return `<div data-location-editor>${locationControls(locationEditor)}</div>`;
}

function updateLocationControls(state) {
  const wrapper = locationEditor === state ? dialog.querySelector('[data-location-editor]') : main.querySelector('.location-controls');
  if (!wrapper) return;
  if (locationEditor === state) wrapper.innerHTML = locationControls(state);
  else wrapper.outerHTML = locationControls(state);
  paintIcons();
}

function locationIsOpen(state) {
  return wizard === state && route().view === 'onboarding' || locationEditor === state && dialog.open;
}

function editLocation(profile, live = false) {
  locationEditor = { ...baseLocationDraft(), profile };
  showDialog(t("Set Your Location"), locationPanel());
  if (live) requestLocation(locationEditor);
}

function cancelLocationReading(state) {
  if (!state?.reading) return;
  state.reading.abort();
  state.reading = null;
  if (state.message === 'Finding your location…') state.message = '';
  const scope = state === locationEditor ? dialog : main;
  const status = scope.querySelector('#geo-status');
  if (status) status.textContent = state.message;
  const liveBtn = scope.querySelector('[data-action="live-location"]');
  if (liveBtn) liveBtn.disabled = false;
}

async function requestLocation(state) {
  if (locationPending || state.reading) return;
  clearError();
  state.message = 'Finding your location…';
  state.denied = false;
  state.approximate = null;
  const reading = new AbortController();
  state.reading = reading;
  updateLocationControls(state);
  const scope = state === wizard ? main : dialog;
  scope.querySelector('[data-action="live-location"]').disabled = true;
  let coords;
  try {
    coords = await findDevicePosition(reading.signal);
  } catch (error) {
    if (!locationIsOpen(state) || error.name === 'AbortError') return;
    state.denied = error.code === 1;
    state.message = state.denied
      ? 'Location permission was denied. Search for your city, enter coordinates, or choose the India fallback.'
      : error.message || 'Your location could not be determined. Try again or search for your city.';
  } finally {
    if (state.reading === reading) state.reading = null;
    if (!reading.signal.aborted && !locationPending && locationIsOpen(state)) updateLocationControls(state);
  }
  if (coords && !reading.signal.aborted && locationIsOpen(state)) {
    const request = { lat: coords.latitude, lng: coords.longitude, tz: normalizeTimeZone(Intl.DateTimeFormat().resolvedOptions().timeZone) };
    if (coords.accuracy <= acceptedAccuracy) {
      state.message = '';
      await resolveLocation(state, request, coords.accuracy);
    } else {
      state.approximate = { request, accuracy: coords.accuracy };
      state.message = t('This reading is accurate to about ±{accuracy}. Choose Use Anyway or search for your city.', {
        accuracy: accuracyLabel(coords.accuracy),
      });
      updateLocationControls(state);
    }
  }
}

function searchCities(state, query) {
  cancelLocationReading(state);
  state.citySearch?.abort();
  state.cityQuery = query;
  state.cityError = '';
  state.cityResults = null;
  state.citySearching = query.trim().length >= 2;
  const container = () => (state === locationEditor ? dialog : main).querySelector('[data-city-results]');
  const update = () => {
    const results = container();
    if (locationIsOpen(state) && results) results.innerHTML = citySearchResults(state);
  };
  update();
  if (!state.citySearching) return;
  const controller = new AbortController();
  state.citySearch = controller;
  const pending = setTimeout(async () => {
    try {
      const results = await api('/location/search', { query: { q: query.trim() }, signal: controller.signal });
      if (!controller.signal.aborted) state.cityResults = results;
    } catch (error) {
      if (!controller.signal.aborted) state.cityError = error.message;
    } finally {
      if (!controller.signal.aborted) {
        state.citySearching = false;
        update();
      }
    }
  }, 250);
  controller.signal.addEventListener('abort', () => clearTimeout(pending), { once: true });
}

async function resolveLocation(state, request, accuracy = null) {
  if (locationPending || !locationIsOpen(state)) return;
  state.reading?.abort();
  locationPending = true;
  clearError();
  const scope = state === wizard ? main : dialog;
  scope.querySelectorAll('.location-controls button').forEach(control => { control.disabled = true; });
  try {
    const resolved = await api('/location/resolve', { method: 'POST', body: request });
    if (!locationIsOpen(state)) return;
    if (state === wizard) {
      wizard.location = resolved;
      wizard.locationRequest = request;
      wizard.accuracy = accuracy;
      wizard.approximate = null;
      wizard.birthWindow = 'unknown';
      wizard.message = '';
      wizard.citySearch?.abort();
      wizard.cityQuery = '';
      wizard.cityResults = null;
      wizard.citySearching = false;
      void birthLookup(wizard);
    } else {
      await api(`/profiles/${state.profile.id}`, { method: 'PUT', body: profilePayload(state.profile, request) });
      if (locationEditor === state && dialog.open) dialog.close();
      await refreshSession();
    }
  } catch (error) {
    if (locationIsOpen(state)) report(error, () => resolveLocation(state, request, accuracy));
  } finally {
    locationPending = false;
    if (locationIsOpen(state)) updateLocationControls(state);
  }
}

function profilePayload(profile, location) {
  const { profileName, languageCode, dob, birthNakshatra, showYoga, showKarana, showGulika, rahuRule, yamaRule, gulikaRule } = profile;
  return { profileName, languageCode, dob, birthNakshatra, showYoga, showKarana, showGulika, rahuRule, yamaRule, gulikaRule, location };
}

async function refreshSession(destination) {
  clearError();
  try {
    const previousId = session.activeProfileId;
    const previousZone = activeProfile()?.timezone;
    const previousLanguage = activeProfile()?.languageCode;
    session = await api('/profiles');
    if (previousId !== session.activeProfileId || previousZone !== activeProfile()?.timezone) {
      calendarDate = calendarMonth = undefined;
      clearReminders();
    }
    const language = activeProfile()?.languageCode;
    if (language && language !== previousLanguage) setLocale(language);
    if (destination) openView(destination);
    else await loadView();
  } catch (error) {
    viewData = null;
    report(error, () => refreshSession(destination));
    render();
  }
}

async function writeProfile(operation, after, retry) {
  if (mutating) return;
  mutating = true;
  clearError();
  try {
    await operation();
  } catch (error) {
    report(error, retry);
    return;
  } finally {
    mutating = false;
  }
  await after();
}

async function submitWizard() {
  if (mutating || locationPending || !wizard || wizard.reading) return;
  const person = wizard;
  clearError();
  if (wizard.step === 1) {
    if (!person.profileName.trim() || !validDate(wizardDate(person)) || !person.location) {
      report(new Error(t("Enter a name, a valid birth date, and a location before continuing.")), null);
      return;
    }
    mutating = true;
    render();
    const result = await birthLookup(person);
    mutating = false;
    if (wizard !== person) return;
    if (result) {
      wizard.dob = result.dob;
      wizard.windows = result.windows;
      wizard.step = 2;
    }
    render();
  } else if (wizard.step === 2) {
    wizard.step = 3;
    render();
  } else {
    if (!session && bootPromise) await bootPromise;
    const birthNakshatra = wizard.birthWindow === 'unknown' ? 'UNKNOWN' : wizard.windows[Number(wizard.birthWindow)].nakshatra;
    const body = { profileName: person.profileName.trim(), languageCode: person.languageCode, dob: person.dob,
      birthNakshatra, location: person.locationRequest, showGulika: true, activate: true };
    await writeProfile(() => api('/profiles', { method: 'POST', body }), async () => {
      if (wizard === person) wizard = null;
      selectedProfileId = undefined;
      await refreshSession('#today');
    }, submitWizard);
  }
}

function clearPreview() {
  previewController?.abort();
  previewDay = null;
}

async function requestPreview() {
  if (route().view !== 'profiles') return;
  clearPreview();
  const controller = new AbortController();
  previewController = controller;
  const profile = profileToEdit();
  const draft = draftOf(profile);
  const container = document.querySelector('#rule-preview');
  container.innerHTML = previewLoadingView();
  try {
    const result = await api('/muhurat/timeline/preview', { method: 'POST', signal: controller.signal,
      body: { startDate: localDate(profile.timezone), days: 1, profileId: profile.id, birthNakshatra: draft.birthNakshatra,
        location: { tradition: draft.tradition }, rules: Object.fromEntries(rules.map(([field, key]) => [key, draft[field]])) } });
    if (!controller.signal.aborted) {
      previewDay = result.timeline[0];
      document.querySelector('#rule-preview').innerHTML = previewView(previewDay, profile.timezone, clock);
      paintIcons();
    }
  } catch (error) {
    if (!controller.signal.aborted) {
      document.querySelector('#rule-preview').replaceChildren();
      report(error, requestPreview);
    }
  }
}

function saveSettings() {
  const profile = profileToEdit();
  const draft = draftOf(profile);
  const body = profilePayload(draft, { tradition: draft.tradition });
  saveMessage = '';
  return writeProfile(() => api(`/profiles/${profile.id}`, { method: 'PUT', body }), async () => {
    drafts.delete(profile.id);
    saveMessage = 'Settings saved.';
    await refreshSession();
    if (!failure && route().view === 'profiles') await requestPreview();
  }, saveSettings);
}

function activate(id) {
  if (id === session.activeProfileId) return;
  return writeProfile(() => api(`/profiles/${id}/activate`, { method: 'POST' }), async () => {
    selectedProfileId = id;
    await refreshSession();
  }, () => activate(id));
}

function confirmRemoval(id) {
  const profile = session?.profiles.find(entry => entry.id === id);
  if (!profile || mutating) return;
  const consequence = id === session.activeProfileId
    ? session.profiles.length > 1 ? t('Another saved profile will become active.') : t('You can set up a new profile afterward.')
    : '';
  showDialog(t("Remove profile?"), `<p>${esc(t('{name} and its saved settings will be permanently removed.', { name: profile.profileName }))} ${esc(consequence)}</p>
    <div class="profile-tools">
      <button type="button" class="button soft" data-action="close-dialog" autofocus>${esc(t("Cancel"))}</button>
      <button type="button" class="button danger" data-confirm-removal="${id}">${esc(t("Remove profile"))}</button>
    </div>`);
}

async function deleteProfile(id) {
  if (mutating) return;
  const confirm = dialog.querySelector('[data-confirm-removal]');
  if (confirm) confirm.disabled = true;
  try {
    await writeProfile(() => api(`/profiles/${id}`, { method: 'DELETE' }), async () => {
      if (dialog.open) dialog.close();
      drafts.delete(id);
      if (selectedProfileId === id) selectedProfileId = undefined;
      clearPreview();
      await refreshSession();
      main.focus({ preventScroll: true });
    }, () => deleteProfile(id));
  } finally {
    if (confirm) confirm.disabled = false;
  }
}

function locationAction(action, state) {
  if (!state) return;
  if (action === 'live-location') return requestLocation(state);
  if (action === 'approximate-location') {
    const approximate = state.approximate;
    if (approximate) return resolveLocation(state, approximate.request, approximate.accuracy);
    return;
  }
  if (action === 'fallback-location') {
    if (state.denied) return resolveLocation(state, { denied: true });
    return;
  }
  const { lat, lng, tz, label } = state.manual;
  if (!lat.trim() || !lng.trim() || !tz.trim()) {
    report(new Error(t("Enter latitude, longitude, and an IANA time zone.")), null);
    return;
  }
  const latitude = Number(lat);
  const longitude = Number(lng);
  if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90 || !Number.isFinite(longitude) || longitude < -180 || longitude > 180) {
    report(new Error(t("Latitude must be between -90 and 90, and longitude must be between -180 and 180.")), null);
    return;
  }
  return resolveLocation(state, { lat: latitude, lng: longitude, tz: normalizeTimeZone(tz.trim()), label: label.trim() || undefined });
}

document.addEventListener('click', event => {
  const openAccountMenu = topChrome.querySelector('.account-menu[open]');
  if (openAccountMenu && (!event.target.closest('.account-menu') || event.target.closest('.account-dropdown :is(a, button)'))) {
    openAccountMenu.open = false;
  }
  if (event.target.closest('.skip')) { event.preventDefault(); main.focus(); return; }
  const link = event.target.closest('a[href^="#"]');
  if (link && event.button === 0 && !event.metaKey && !event.ctrlKey && !event.shiftKey && !event.altKey) {
    event.preventDefault();
    openView(link.hash);
    return;
  }
  const control = event.target.closest('button');
  if (!control) return;
  const { action, edit, date, slot, remove, confirmRemoval: confirmedId, cityChoice } = control.dataset;
  if (edit) {
    selectedProfileId = edit;
    clearPreview();
    clearError();
    render();
  } else if (date) {
    calendarDate = date;
    render();
  } else if (slot !== undefined) {
    const fromPreview = Boolean(control.closest('#rule-preview'));
    const current = (fromPreview ? previewDay : viewData?.day)?.slots[Number(slot)];
    const profile = fromPreview ? profileToEdit() : activeProfile();
    if (current && profile) showDialog(t('Time slot'), `<div class="window-dialog">${badge(current.status)}
      <strong>${range(current.from, current.to, profile.timezone, clock)}</strong><p>${esc(timingExplanation(current))}</p>
      ${current.status === 'GOOD' && !fromPreview ? calendarActions({
        title: t('Favorable Muhurat window'), location: profile.locationLabel, description: timingExplanation(current),
        from: current.from, to: current.to, timezone: profile.timezone,
      }, clock) : ''}</div>`);
  }
  if (control.dataset.festival !== undefined) {
    const data = viewData?.calendar || viewData?.day;
    const festival = data?.festivals?.[Number(control.dataset.festival)];
    if (festival) {
      const name = t(festival.localizedNames?.[locale()] || festival.localizedNames?.en || festival.name);
      showDialog(name, `<p>${esc(t(festival.description))}</p>${calendarActions({
        title: name, date: festival.date, description: t(festival.description), location: activeProfile()?.locationLabel,
      })}`);
    }
  }
  if (information[action]) showDialog(t(information[action][0]), infoMarkup(action));
  if (action === 'contact') showDialog(t('Contact'), contactMarkup());
  if (action === 'install-mobile') {
    void requestMobileInstall().then(instructions => {
      if (instructions) showDialog(t('Install Astralis'), `<p>${esc(t(instructions))}</p>`);
    });
  }
  if (action === 'share-summary') showShareSummary();
  if (action === 'copy-summary' || action === 'download-summary') void shareSummary(action);
  if (action === 'reminders') showDialog(t('Browser reminders'), reminderControls());
  if (action === 'clear-reminders') {
    clearReminders();
    dialog.querySelector('[data-reminder-status]').textContent = t('Reminders canceled.');
  }
  if (action === 'retry') { const retry = failure?.retry; clearError(); void retry?.(); }
  if (action === 'close-dialog') dialog.close();
  if (action === 'refresh-location') editLocation(activeProfile());
  if (action === 'edit-location') editLocation(profileToEdit());
  if (['live-location', 'approximate-location', 'fallback-location', 'manual-location'].includes(action)) {
    void locationAction(action, dialog.open ? locationEditor : wizard);
  }
  if (cityChoice !== undefined || action === 'retry-city') {
    const state = dialog.open ? locationEditor : wizard;
    if (state && action === 'retry-city') searchCities(state, state.cityQuery);
    const city = state?.cityResults?.[Number(cityChoice)];
    if (city) void resolveLocation(state, { lat: city.latitude, lng: city.longitude, tz: city.timezone, label: city.label });
  }
  if (action === 'wizard-back' && !mutating) { wizard.step--; clearError(); render(); }
  if (action === 'previous-month' || action === 'next-month') {
    const next = shiftMonth(calendarMonth, action === 'previous-month' ? -1 : 1);
    if (validDate(next + '-01')) {
      calendarMonth = next;
      calendarDate = undefined;
      clearError();
      void loadView();
    }
  }
  if (action === 'activate') void activate(profileToEdit().id);
  if (remove || action === 'delete-profile') confirmRemoval(remove || profileToEdit().id);
  if (confirmedId) void deleteProfile(confirmedId);
  if (action === 'google-sso') startGoogleSso();
  if (action === 'google-logout') void logoutGoogleSso();
  if (action === 'dismiss-login-notice') { loginNotice = ''; render(); }
  if (action === 'continue-guest') {
    guestMode = true;
    try { sessionStorage.setItem('astralis-guest', '1'); } catch { /* Optional. */ }
    if (!session && !starting) { openView('#home'); void boot(); }
    else openView(activeProfile() ? '#today' : '#home');
  }
});

function startGoogleSso() {
  loginError = '';
  loginNotice = '';
  const clientId = auth?.googleClientId || cachedGoogleClientId;
  if ((auth && !auth.googleEnabled) || !clientId) {
    loginNotice = 'Google Sign-In is ready once GOOGLE_CLIENT_ID is configured on the server.';
    render();
    return;
  }
  const oauth2 = window.google?.accounts?.oauth2;
  if (!oauth2) {
    loginError = 'Google Sign-In library is still loading or blocked by your browser. Please retry.';
    render();
    return;
  }
  loginBusy = true;
  render();
  const client = oauth2.initTokenClient({
    client_id: clientId,
    scope: 'openid email profile',
    callback: async tokenResponse => {
      if (tokenResponse.error || !tokenResponse.access_token) {
        loginBusy = false;
        loginError = tokenResponse.error_description || 'Google sign-in was canceled or could not complete.';
        render();
        return;
      }
      try {
        if (!auth && bootPromise) await bootPromise.catch(() => null);
        auth = await api('/auth/google', {
          method: 'POST',
          retry: true,
          body: { accessToken: tokenResponse.access_token, keepSignedIn },
        });
        persistAuthHints(auth);
        authHint = Boolean(auth?.authenticated);
        session = await api('/profiles');
        clearReminders();
        initializeLocale(activeProfile()?.languageCode, true);
        loadClock();
        if (activeProfile()?.languageCode) setLocale(activeProfile().languageCode);
        try { sessionStorage.removeItem('astralis-guest'); } catch { /* Optional. */ }
        guestMode = false;
        loginBusy = false;
        openView(activeProfile() ? '#today' : '#onboarding');
      } catch (error) {
        loginBusy = false;
        loginError = error.message || 'Could not complete Google sign-in.';
        render();
      }
    },
    error_callback: () => {
      loginBusy = false;
      loginError = 'Google popup was closed or blocked by your browser.';
      render();
    },
  });
  client.requestAccessToken({ prompt: 'select_account' });
}

async function logoutGoogleSso() {
  if (loginBusy) return;
  loginBusy = true;
  loginError = '';
  render();
  try {
    auth = await api('/auth/logout', { method: 'POST' });
    persistAuthHints(auth);
    authHint = false;
    session = await api('/profiles');
    initializeLocale(undefined, false);
    loadClock();
    clearReminders();
    drafts.clear();
    selectedProfileId = undefined;
    viewData = null;
    loginBusy = false;
    openView('#login');
  } catch (error) {
    loginBusy = false;
    loginError = error.message || 'Could not sign out.';
    render();
  }
}

document.addEventListener('input', event => {
  const field = event.target;
  const input = field.name;
  if (field.hasAttribute('data-city-query')) {
    const state = dialog.open ? locationEditor : wizard;
    if (state) searchCities(state, field.value);
  } else if (field.closest('.manual-location')) {
    const state = dialog.open ? locationEditor : wizard;
    cancelLocationReading(state);
    if (state && input in state.manual) {
      state.manual[input] = field.value;
      state.manualOpen = true;
    }
  } else if (field.form?.dataset.form === 'wizard' && wizard && input in wizard) {
    wizard[input] = field.value;
  } else if (field.form?.dataset.form === 'settings' && input !== 'clock' && input) {
    saveMessage = '';
    draftOf(profileToEdit())[input] = field.type === 'checkbox' ? field.checked : field.value;
  }
});

document.addEventListener('keydown', event => {
  if (event.key !== 'Enter' || !event.target.hasAttribute('data-city-query')) return;
  event.preventDefault();
  event.target.closest('.city-search').querySelector('[data-city-choice]')?.focus();
});

document.addEventListener('change', event => {
  const field = event.target;
  if (field.hasAttribute('data-ui-language')) {
    setLocale(field.value);
    render();
    document.querySelector('[data-ui-language]')?.focus();
  }
  if (field.id === 'active-profile') void activate(field.value);
  if (field.id === 'keep-aligned') keepSignedIn = field.checked;
  if (field.id === 'window-filter') { filter = field.value; render(); }
  if (field.hasAttribute('data-panchang-date') && validDate(field.value)) openView(`#panchang/${field.value}`);
  if (field.hasAttribute('data-calendar-month') && validDate(field.value + '-01') && field.value !== calendarMonth) {
    calendarMonth = field.value;
    calendarDate = undefined;
    clearError();
    void loadView();
  }
  if (field.form?.dataset.form === 'wizard' && wizard.step === 1 && ['day', 'month', 'year'].includes(field.name)) {
    clearError();
    wizard.birthWindow = 'unknown';
    void birthLookup(wizard);
  }
  if (field.form?.dataset.form === 'wizard' && field.name === 'languageCode') {
    setLocale(field.value);
    render();
    main.querySelector('[name="languageCode"]')?.focus();
  }
  if (field.form?.dataset.form === 'settings') {
    if (field.name === 'languageCode') {
      render();
      main.querySelector('[name="languageCode"]')?.focus();
    }
    if (field.name === 'clock') {
      clock = field.value;
      try {
        const storage = auth?.authenticated ? localStorage : sessionStorage;
        storage.setItem('astralis-clock-format', clock);
      } catch { /* Display preference is optional. */ }
      render();
    }
    if (rules.some(([key]) => key === field.name) || ['tradition', 'birthNakshatra'].includes(field.name)) {
      clearError();
      void requestPreview();
    }
  }
});

document.addEventListener('submit', event => {
  const kind = event.target.dataset.form;
  if (!kind) return;
  event.preventDefault();
  if (kind === 'wizard') void submitWizard();
  if (kind === 'settings') void saveSettings();
  if (kind === 'contact') void submitContact(event.target);
  if (kind === 'finder') void runFinder(event.target);
  if (kind === 'reminders') void submitReminders(event.target);
});

dialog.addEventListener('close', () => {
  locationEditor?.reading?.abort();
  locationEditor?.citySearch?.abort();
  locationEditor = null;
  if (restoreFocus?.isConnected) restoreFocus.focus({ preventScroll: true });
});

function syncNavigation() {
  if (visibleHash !== location.hash) navigate();
}
history.scrollRestoration = 'manual';
window.addEventListener('hashchange', syncNavigation);
window.addEventListener('popstate', syncNavigation);
setInterval(tick, 1000);
visibleHash = location.hash;
void boot();
