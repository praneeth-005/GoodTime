export const acceptedAccuracy = 5000;
const positionOptions = { timeout: 10_000, maximumAge: 60_000 };

export function accuracyLabel(meters) {
  return meters >= 1000 ? `${(meters / 1000).toFixed(1)} km` : `${Math.ceil(meters)} m`;
}

export function normalizeTimeZone(zone) {
  return zone === 'Asia/Calcutta' ? 'Asia/Kolkata' : zone;
}

function getPosition(geolocation, signal, enableHighAccuracy) {
  return new Promise((resolve, reject) => {
    const finish = (callback, value) => {
      signal.removeEventListener('abort', abort);
      callback(value);
    };
    const abort = () => finish(reject, new DOMException('Location lookup canceled.', 'AbortError'));
    if (signal.aborted) { abort(); return; }
    signal.addEventListener('abort', abort, { once: true });
    try {
      geolocation.getCurrentPosition(({ coords }) => {
        if ([coords.latitude, coords.longitude, coords.accuracy].every(Number.isFinite) && coords.accuracy >= 0) {
          finish(resolve, coords);
        } else {
          finish(reject, new Error('Your device returned an invalid location reading.'));
        }
      }, error => finish(reject, error), { ...positionOptions, enableHighAccuracy });
    } catch (error) {
      finish(reject, error);
    }
  });
}

export async function findDevicePosition(signal) {
  if (!window.isSecureContext || !navigator.geolocation) {
    throw new Error('Live location needs a supported browser on HTTPS or localhost. Search for a city or town instead.');
  }
  try {
    return await getPosition(navigator.geolocation, signal, true);
  } catch (error) {
    if (signal.aborted) throw error;
    return getPosition(navigator.geolocation, signal, false);
  }
}
