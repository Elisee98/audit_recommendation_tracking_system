import { useEffect, useRef, useState } from 'react';
import './RedirectAlert.css';

const DEFAULT_DURATION_MS = 2000;

let showSubscriber = null;

/**
 * Imperative trigger — call from the login success path ONLY.
 *   showRedirectAlert('/home', { userLabel, durationMs, onRedirect })
 */
export const showRedirectAlert = (targetUrl, opts = {}) => {
  if (!showSubscriber) {
    console.warn('[RedirectAlert] <RedirectAlert /> is not mounted.');
    return;
  }
  showSubscriber({
    targetUrl,
    userLabel: opts.userLabel || '',
    durationMs: opts.durationMs || DEFAULT_DURATION_MS,
    onRedirect: opts.onRedirect || null,
  });
};

const RedirectAlert = () => {
  const [alert, setAlert] = useState(null);
  const [entered, setEntered] = useState(false);
  const [leaving, setLeaving] = useState(false);
  const [seconds, setSeconds] = useState(0);
  const timers = useRef([]);

  const clearTimers = () => {
    timers.current.forEach((t) => clearTimeout(t));
    timers.current = [];
  };

  useEffect(() => {
    showSubscriber = (payload) => {
      clearTimers();
      setLeaving(false);
      setEntered(false);
      setSeconds(Math.ceil(payload.durationMs / 1000));
      setAlert(payload);
      requestAnimationFrame(() => {
        requestAnimationFrame(() => setEntered(true));
      });
    };
    return () => {
      showSubscriber = null;
      clearTimers();
    };
  }, []);

  useEffect(() => {
    if (!alert) return undefined;

    const { targetUrl, durationMs, onRedirect } = alert;
    const startedAt = performance.now();

    const tick = setInterval(() => {
      setSeconds(Math.max(0, Math.ceil((durationMs - (performance.now() - startedAt)) / 1000)));
    }, 200);

    timers.current.push(setTimeout(() => {
      clearInterval(tick);
      setLeaving(true);
      timers.current.push(setTimeout(() => setAlert(null), 200));
      const redirect = () => (
        typeof onRedirect === 'function'
          ? onRedirect(targetUrl)
          : window.location.assign(targetUrl)
      );
      if (targetUrl) redirect();
    }, durationMs));

    return () => clearInterval(tick);
  }, [alert]);

  useEffect(() => () => clearTimers(), []);

  if (!alert) return null;

  return (
    <div className="ra-root" aria-live="polite">
      <div
        className={`ra-toast${entered ? ' ra-in' : ''}${leaving ? ' ra-out' : ''}`}
        role="status"
      >
        <span className="ra-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <path d="M20 6 9 17l-5-5" />
          </svg>
        </span>
        <div className="ra-body">
          <p className="ra-title">Login successful</p>
          <p className="ra-message">
            Authenticated as <strong className="ra-user">{alert.userLabel || 'user'}</strong>.
            {' '}Redirecting in <strong className="ra-count">{seconds}</strong>s…
          </p>
        </div>
        <span className="ra-progress">
          <span
            className="ra-progress-fill"
            style={{ transitionDuration: `${alert.durationMs}ms` }}
          />
        </span>
      </div>
    </div>
  );
};

export default RedirectAlert;
