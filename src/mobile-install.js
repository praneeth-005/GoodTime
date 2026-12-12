import { t } from './i18n.js';

let pendingInstall;
let installed = false;
let prompting = false;
let status = '';
const standalone = matchMedia('(display-mode: standalone)');
const mobileViewport = matchMedia('(pointer: coarse)');
const appleMobile = /iPhone|iPad|iPod/i.test(navigator.userAgent)
  || (/Macintosh/i.test(navigator.userAgent) && navigator.maxTouchPoints > 1);

export function updateInstallButtons() {
  const canInstall = !installed && !standalone.matches && !navigator.standalone
    && (pendingInstall || prompting || status || appleMobile || mobileViewport.matches);
  document.querySelectorAll('[data-install-control]').forEach(control => {
    control.hidden = !canInstall && !status;
    const button = control.querySelector('[data-mobile-install]');
    button.hidden = !canInstall;
    button.disabled = prompting;
    const message = control.querySelector('[data-install-status]');
    const label = t(status);
    if (message.textContent !== label) message.textContent = label;
  });
}

function setStatus(message) {
  status = message;
  updateInstallButtons();
}

export async function requestMobileInstall() {
  if (prompting || installed) return null;
  if (pendingInstall) {
    const install = pendingInstall;
    pendingInstall = undefined;
    prompting = true;
    setStatus('Confirm installation in your browser.');
    try {
      const choice = await install.prompt() ?? await install.userChoice;
      if (!installed) {
        setStatus(choice?.outcome === 'dismissed'
          ? 'Installation canceled.'
          : 'Installation requested. Check your home screen.');
      }
      return null;
    } catch { /* Show the browser-menu instructions if the native prompt is unavailable. */ }
    finally {
      prompting = false;
      updateInstallButtons();
    }
  }
  setStatus('Follow the instructions to add Goodtime to your home screen.');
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
  setStatus('Goodtime is being added. Look for it on your home screen.');
});
standalone.addEventListener('change', updateInstallButtons);
mobileViewport.addEventListener('change', updateInstallButtons);

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('/goodtime-worker.js').catch(() => {
    // The site can still be used online if the browser blocks service workers.
  });
}
