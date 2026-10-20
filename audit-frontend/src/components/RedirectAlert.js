import { useCallback, useEffect, useRef, useState } from 'react';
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
  const [paused, setPaused] = useState(false);

  const tickRef = useRef(null);
  const redirectRef = useRef(null);
  const startRef = useRef(0);
  const remainingRef = useRef(0);
  const lastAlertRef = useRef(null);

  /* Clear the countdown + redirect timers (caller decides when). */
  const clearTracking = useCallback(() => {
    if (tickRef.current) clearInterval(tickRef.current);
    if (redirectRef.current) clearTimeout(redirectRef.current);
    tickRef.current = null;
    redirectRef.current = null;
  }, []);

  /* Stop the clock and fold the elapsed time into the remaining budget. */
  const suspendTracking = useCallback(() => {
    clearTracking();
    if (startRef.current) {
      remainingRef.current = Math.max(0, remainingRef.current - (performance.now() - startRef.current));
      startRef.current = 0;
    }
  }, [clearTracking]);

  useEffect(() => {
    showSubscriber = (payload) => {
      suspendTracking();
      setLeaving(false);
      setEntered(false);
      setPaused(false);
      remainingRef.current = payload.durationMs;
      setSeconds(Math.ceil(payload.durationMs / 1000));
      setAlert(payload);
      requestAnimationFrame(() => {
        requestAnimationFrame(() => setEntered(true));
      });
    };
    return () => {
      showSubscriber = null;
      clearTracking();
    };
  }, [clearTracking, suspendTracking]);

  useEffect(() => {
    if (!alert) return undefined;

    const { durationMs, targetUrl, onRedirect } = alert;

    /* Reset the remaining budget only for a brand-new alert,
       not for pause/resume toggles. */
    if (lastAlertRef.current !== alert) {
      lastAlertRef.current = alert;
      remainingRef.current = durationMs;
      startRef.current = 0;
    }

    const tick = () => {
      if (!startRef.current) return;
      const elapsed = performance.now() - startRef.current;
      setSeconds(Math.max(0, Math.ceil((remainingRef.current - elapsed) / 1000)));
    };

    const fire = () => {
      clearTracking();
      setLeaving(true);
      redirectRef.current = setTimeout(() => setAlert(null), 230);
      const redirect = () => (
        typeof onRedirect === 'function'
          ? onRedirect(targetUrl)
          : window.location.assign(targetUrl)
      );
      if (targetUrl) redirect();
    };

    if (paused) {
      suspendTracking();
    } else {
      startRef.current = performance.now();
      tickRef.current = setInterval(tick, 100);
      redirectRef.current = setTimeout(fire, remainingRef.current);
    }

    /* Effect-level teardown only stops the ticking clock; the
       redirect timer is owned explicitly by suspend/fire paths. */
    return () => {
      if (tickRef.current) clearInterval(tickRef.current);
      tickRef.current = null;
    };
  }, [alert, paused, clearTracking, suspendTracking]);

  useEffect(() => () => clearTracking(), [clearTracking]);

  /* Manual dismiss — cancels the pending auto-redirect entirely. */
  const handleDismiss = () => {
    suspendTracking();
    setLeaving(true);
    redirectRef.current = setTimeout(() => setAlert(null), 230);
  };

  if (!alert) return null;

  return (
    <div className="ra-root" aria-live="polite">
      <div
        className={`ra-toast${entered ? ' ra-in' : ''}${leaving ? ' ra-out' : ''}${paused ? ' ra-paused' : ''}`}
        role="status"
        onMouseEnter={() => setPaused(true)}
        onMouseLeave={() => setPaused(false)}
      >
        <span className="ra-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
            <path className="ra-check" d="M20 6 9 17l-5-5" />
          </svg>
          <span className="ra-burst" />
        </span>

        <div className="ra-body">
          <p className="ra-title">Login successful</p>
          <p className="ra-message">
            Authenticated as <strong className="ra-user">{alert.userLabel || 'user'}</strong>.
            {' '}
            <span className="ra-redirect">
              Redirecting in
              <span className="ra-ring-wrap">
                <svg className="ra-ring" viewBox="0 0 18 18" style={{ animationDuration: `${alert.durationMs}ms` }}>
                  <circle className="ra-ring-track" cx="9" cy="9" r="7" />
                  <circle className="ra-ring-fill" cx="9" cy="9" r="7" />
                </svg>
                <strong className="ra-count" key={seconds}>{seconds}</strong>
              </span>
              s…
            </span>
          </p>
        </div>

        <button className="ra-close" onClick={handleDismiss} aria-label="Dismiss" title="Dismiss">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round">
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
        </button>

        <span className="ra-progress" aria-hidden="true">
          <span
            className="ra-progress-fill"
            style={{ animationDuration: `${alert.durationMs}ms` }}
          />
        </span>
      </div>
    </div>
  );
};

export default RedirectAlert;