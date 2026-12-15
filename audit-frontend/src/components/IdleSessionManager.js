import { useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { logout } from '../utils/roleUtils';

const IDLE_TIMEOUT_MS = 4 * 60 * 1000;
const LAST_ACTIVITY_KEY = 'sessionLastActivity';
const ACTIVITY_WRITE_INTERVAL_MS = 10 * 1000;

/** Logs the current browser session out after four minutes without activity. */
const IdleSessionManager = () => {
  const navigate = useNavigate();

  useEffect(() => {
    let lastWriteAt = 0;
    let hasLoggedOut = false;

    const expireSession = () => {
      if (hasLoggedOut) return;
      hasLoggedOut = true;
      logout(navigate);
    };

    const recordActivity = () => {
      // A delayed background-tab timer must not let the next mouse/key event
      // revive a session that has already passed the idle deadline.
      checkSession();
      if (!localStorage.getItem('jwtToken')) return;
      const now = Date.now();
      if (now - lastWriteAt < ACTIVITY_WRITE_INTERVAL_MS) return;
      lastWriteAt = now;
      localStorage.setItem(LAST_ACTIVITY_KEY, String(now));
    };

    const checkSession = () => {
      if (!localStorage.getItem('jwtToken')) return;
      hasLoggedOut = false;

      const lastActivity = Number(localStorage.getItem(LAST_ACTIVITY_KEY));
      if (!Number.isFinite(lastActivity) || lastActivity <= 0) {
        localStorage.setItem(LAST_ACTIVITY_KEY, String(Date.now()));
        return;
      }
      if (Date.now() - lastActivity >= IDLE_TIMEOUT_MS) expireSession();
    };

    const handleStorage = (event) => {
      if (event.key === 'jwtToken' && !event.newValue) expireSession();
      if (event.key === LAST_ACTIVITY_KEY) checkSession();
    };

    const activityEvents = ['pointerdown', 'keydown', 'touchstart', 'scroll', 'mousemove'];
    activityEvents.forEach((eventName) => window.addEventListener(eventName, recordActivity, { passive: true }));
    window.addEventListener('storage', handleStorage);
    const intervalId = window.setInterval(checkSession, 1000);
    checkSession();

    return () => {
      activityEvents.forEach((eventName) => window.removeEventListener(eventName, recordActivity));
      window.removeEventListener('storage', handleStorage);
      window.clearInterval(intervalId);
    };
  }, [navigate]);

  return null;
};

export default IdleSessionManager;
