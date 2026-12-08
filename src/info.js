import { esc } from './views.js';
import { t } from './i18n.js';

export const information = {
  about: ['About', [
    'Goodtime helps people plan their day using local Hindu Panchang timings. It shows Tithi, Nakshatra, the day’s observances, and favorable windows for a selected location.',
    'A profile can personalize timings using a birth Nakshatra. Family profiles let you check several people’s timings from one account.',
  ]],
  faq: ['FAQ', [
    ['Why do times change with my city?', 'Panchang calculations use local time, sunrise, sunset, and astronomical positions. Choose the place where the event will take place.'],
    ['Do I need to know my birth time?', 'You can choose general timings without a birth Nakshatra. You can update your profile later.'],
    ['How do browser reminders work?', 'Enable browser notifications and leave Goodtime open in the same tab. Calendar exports can be used independently.'],
    ['Why might a festival date vary?', 'The date depends on the local Tithi and the observance’s traditional reference time. Regional calendars can apply additional rules.'],
  ]],
  privacy: ['Privacy', [
    'Goodtime stores profiles, saved locations, and calculation preferences to provide personalized timings. A visitor cookie keeps profiles associated with your browser.',
    'If you use Google Sign-In, Goodtime stores the Google account identifier, email, display name, and avatar URL to recognize your account.',
    'Contact messages and reply email addresses are sent to Goodtime’s server. Browser notifications require your permission. Exported calendar events contain the location and event details shown in the export.',
  ]],
};

export function infoMarkup(page) {
  return information[page][1].map(item => Array.isArray(item)
    ? `<details class="info-detail"><summary>${esc(t(item[0]))}</summary><p>${esc(t(item[1]))}</p></details>`
    : `<p>${esc(t(item))}</p>`).join('');
}

export function contactMarkup() {
  return `<form class="contact-form" data-form="contact">
    <p>${esc(t('Send a question or share feedback with Goodtime.'))}</p>
    <label>${esc(t('Email address'))}<input type="email" name="email" autocomplete="email" maxlength="255" required></label>
    <label>${esc(t('Message'))}<textarea name="message" rows="6" maxlength="5000" required></textarea></label>
    <button type="submit" class="button primary">${esc(t('Send message'))}</button>
    <p class="feedback" data-contact-result role="status"></p>
  </form>`;
}
