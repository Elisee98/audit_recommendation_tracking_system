import React, { useCallback, useEffect, useRef, useState } from 'react';
import './Toast.css';

/**
 * Toast notification component.
 *
 * Props:
 *   toasts  – array of { id, message, type, subMessage }
 *   remove  – function(id) to dismiss a toast
 */
const Toast = ({ toasts = [], remove }) => {
  return (
    <div className="toast-container" aria-live="polite">
      {toasts.map((t) => (
        <ToastItem key={t.id} toast={t} onClose={() => remove(t.id)} />
      ))}
    </div>
  );
};

const ICONS = {
  success: (
    <svg className="toast-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10" />
      <polyline points="9 12 11 14 15 10" />
    </svg>
  ),
  error: (
    <svg className="toast-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10" />
      <line x1="15" y1="9" x2="9" y2="15" />
      <line x1="9" y1="9" x2="15" y2="15" />
    </svg>
  ),
  info: (
    <svg className="toast-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10" />
      <line x1="12" y1="8" x2="12" y2="12" />
      <line x1="12" y1="16" x2="12.01" y2="16" />
    </svg>
  ),
  warning: (
    <svg className="toast-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" />
      <line x1="12" y1="9" x2="12" y2="13" />
      <line x1="12" y1="17" x2="12.01" y2="17" />
    </svg>
  ),
};

const AUTO_DISMISS_MS = {
  success: 4000,
  info: 5000,
  warning: 6000,
  error: 0, // errors stay until dismissed manually
};

const ToastItem = ({ toast, onClose }) => {
  const { message, subMessage, type = 'info' } = toast;
  const autoDismiss = AUTO_DISMISS_MS[type] || 0;

  const [paused, setPaused] = useState(false);
  const [leaving, setLeaving] = useState(false);

  const remainingRef = useRef(autoDismiss);
  const startRef = useRef(0);
  const timerRef = useRef(null);

  /* New toast (fresh id) → reset the remaining budget. */
  useEffect(() => {
    remainingRef.current = autoDismiss;
    startRef.current = 0;
  }, [toast.id, autoDismiss]);

  const stopTimer = useCallback(() => {
    if (timerRef.current) clearTimeout(timerRef.current);
    timerRef.current = null;
    if (startRef.current) {
      remainingRef.current = Math.max(0, remainingRef.current - (performance.now() - startRef.current));
      startRef.current = 0;
    }
  }, []);

  /* Always animate out before asking the parent to unmount. */
  const handleDismiss = useCallback(() => {
    stopTimer();
    setLeaving(true);
    timerRef.current = setTimeout(onClose, 220);
  }, [onClose, stopTimer]);

  useEffect(() => {
    if (autoDismiss <= 0) return undefined;

    if (paused) {
      stopTimer();
      return undefined;
    }

    startRef.current = performance.now();
    timerRef.current = setTimeout(handleDismiss, remainingRef.current);
    return stopTimer;
  }, [paused, autoDismiss, handleDismiss, stopTimer]);

  return (
    <div
      className={`toast-item toast-${type}${leaving ? ' toast-leaving' : ''}`}
      role="alert"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
    >
      <div className="toast-body">
        <span className={`toast-icon-badge toast-icon-badge--${type}`}>
          {ICONS[type]}
          {type === 'success' && <span className="toast-burst" aria-hidden="true" />}
        </span>
        <div className="toast-text">
          <p className="toast-message">{message}</p>
          {subMessage && <p className="toast-sub">{subMessage}</p>}
        </div>
      </div>
      <button className="toast-close" onClick={handleDismiss} aria-label="Close">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round">
          <line x1="18" y1="6" x2="6" y2="18" />
          <line x1="6" y1="6" x2="18" y2="18" />
        </svg>
      </button>
      {autoDismiss > 0 && (
        <div
          className="toast-progress"
          style={{ animationDuration: `${autoDismiss}ms` }}
        />
      )}
    </div>
  );
};

export default Toast;

/**
 * useToast hook — manages a list of toasts.
 *
 * Returns:
 *   toasts      – current list (pass to <Toast>)
 *   showToast   – function({ message, subMessage, type })
 *   removeToast – function(id)
 */
export const useToast = () => {
  const [toasts, setToasts] = React.useState([]);

  const showToast = React.useCallback(({ message, subMessage, type = 'info' }) => {
    const id = Date.now() + Math.random();
    setToasts((prev) => [...prev, { id, message, subMessage, type }]);
  }, []);

  const removeToast = React.useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  return { toasts, showToast, removeToast };
};