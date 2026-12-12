import { t } from './i18n.js';

let pendingInstall;
let installed = false;
let busy = false;
let status = '';
let feedbackTimer;
const standalone = matchMedia('(display-mode: standalone)');
const mobileViewport = matchMedia('(pointer: coarse)');
const appleMobile = /iPhone|iPad|iPod/i.test(navigator.userAgent)
  || (/Macintosh/i.test(navigator.userAgent) && navigator.maxTouchPoints > 1);

export function updateInstallButtons() {
  const canInstall = !installed && !standalone.matches && !navigator.standalone
    && (pendingInstall || busy || status || appleMobile || mobileViewport.matches);
  document.querySelectorAll('[data-install-control]').forEach(control => {
    control.hidden = !canInstall && !status;
    const button = control.querySelector('[data-mobile-install]');
    button.hidden = !canInstall;
    button.disabled = busy;
    control.querySelector('[data-install-progress]').hidden = !busy;
    const message = control.querySelector('[data-install-status]');
    const label = t(status);
    if (message.textContent !== label) message.textContent = label;
  });
}

function showFeedback(message, { showProgress = false, duration = 4_000 } = {}) {
  clearTimeout(feedbackTimer);
  busy = showProgress;
  status = message;
  updateInstallButtons();
  if (duration > 0) {
    feedbackTimer = setTimeout(() => {
      busy = false;
      status = '';
      updateInstallButtons();
    }, duration);
  }
}

export async function requestMobileInstall() {
  if (busy || installed) return null;
  if (pendingInstall) {
    const install = pendingInstall;
    pendingInstall = undefined;
    showFeedback('Confirm installation in your browser.', { showProgress: true, duration: 0 });
    try {
      const choice = await install.prompt() ?? await install.userChoice;
      if (!installed) {
        if (choice?.outcome === 'dismissed') showFeedback('Installation canceled.');
        else showFeedback('Installation requested. Check your home screen.', { showProgress: true, duration: 10_000 });
      }
      return null;
    } catch { /* Show the browser-menu instructions if the native prompt is unavailable. */ }
  }
  if (installed) return null;
  showFeedback('Follow the instructions to add Goodtime to your home screen.');
  return appleMobile
    ? 'In Safari, tap Share, then Add to Home Screen. If offered, turn on Open as Web App.'
    : 'Open the browser menu and tap Install app or Add to Home screen.';
}

window.addEventListener('beforeinstallprompt', event => {
  event.preventDefault();
  pendingInstall = event;
  updateInstallButtons();
});
window.addEventListener('appinstalled', () => {
  pendingInstall = undefined;
  installed = true;
  showFeedback('Goodtime is being added. Look for it on your home screen.', { showProgress: true });
});
standalone.addEventListener('change', updateInstallButtons);
mobileViewport.addEventListener('change', updateInstallButtons);

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('/goodtime-worker.js').catch(() => {
    // The site can still be used online if the browser blocks service workers.
  });
}
