let pendingInstall;
let installed = false;
const standalone = matchMedia('(display-mode: standalone)');
const mobileViewport = matchMedia('(pointer: coarse)');
const appleMobile = /iPhone|iPad|iPod/i.test(navigator.userAgent)
  || (/Macintosh/i.test(navigator.userAgent) && navigator.maxTouchPoints > 1);

export function updateInstallButtons() {
  const canInstall = !installed && !standalone.matches && !navigator.standalone
    && (pendingInstall || appleMobile || mobileViewport.matches);
  document.querySelectorAll('[data-mobile-install]').forEach(button => { button.hidden = !canInstall; });
}

export async function requestMobileInstall() {
  if (pendingInstall) {
    const install = pendingInstall;
    pendingInstall = undefined;
    updateInstallButtons();
    try {
      await install.prompt();
      return null;
    } catch { /* Show the browser-menu instructions if the native prompt is unavailable. */ }
  }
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
  updateInstallButtons();
});
standalone.addEventListener('change', updateInstallButtons);
mobileViewport.addEventListener('change', updateInstallButtons);

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('/goodtime-worker.js').catch(() => {
    // The site can still be used online if the browser blocks service workers.
  });
}
