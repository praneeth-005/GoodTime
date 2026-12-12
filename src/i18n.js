import messages from './main/resources/i18n/ui.json';
import stars from './main/resources/geography/nakshatras.json';
import { readStoredValue } from './storage.js';

export const languages = {
  en: 'English', te: 'తెలుగు', hi: 'हिन्दी', ta: 'தமிழ்', ml: 'മലയാളം', kn: 'ಕನ್ನಡ',
  mr: 'मराठी', bn: 'বাংলা', gu: 'ગુજરાતી', or: 'ଓଡ଼ିଆ', as: 'অসমীয়া', ne: 'नेपाली',
};
let language = 'en';
let selectedLanguage;
let persistent = false;
try {
  selectedLanguage = readStoredValue(sessionStorage, 'astralis-ui-language');
  if (Object.hasOwn(languages, selectedLanguage)) language = selectedLanguage;
} catch { /* Locale selection remains usable without storage. */ }

export const locale = () => language;
export function initializeLocale(profileLanguage, signedIn = persistent) {
  if (signedIn !== persistent) {
    persistent = signedIn;
    try {
      const storage = persistent ? localStorage : sessionStorage;
      selectedLanguage = readStoredValue(storage, 'astralis-ui-language');
    } catch { selectedLanguage = null; }
  }
  const next = selectedLanguage || profileLanguage;
  language = Object.hasOwn(languages, next) ? next : 'en';
  document.documentElement.lang = language;
}

export function setLocale(code) {
  selectedLanguage = code;
  initializeLocale();
  try {
    const storage = persistent ? localStorage : sessionStorage;
    storage.setItem('astralis-ui-language', language);
  } catch { /* Optional. */ }
}

export function t(message, values = {}) {
  const key = String(message ?? '');
  const translation = Object.hasOwn(messages, key) ? messages[key][language] : null;
  return (translation || key).replace(/\{(\w+)\}/g, (marker, name) => values[name] ?? marker);
}

export function languagePicker() {
  return `<label class="ui-language"><span>${t('Language')}</span><select data-ui-language>
    ${Object.entries(languages).map(([code, name]) => `<option value="${code}" lang="${code}" ${code === language ? 'selected' : ''}>${name}</option>`).join('')}
  </select></label>`;
}

export function nakshatraName(name, number, code = language) {
  const index = number ? number - 1 : stars.en.indexOf(name);
  return stars[code]?.[index] || name;
}
