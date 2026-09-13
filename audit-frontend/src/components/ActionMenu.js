import React, { useCallback, useEffect, useRef, useState } from 'react';

/* Shared three-dot (⋮) action menu for table rows.
   One compact icon button per row opens a card-style dropdown listing that
   row's actions (each with icon + label). Handlers are passed in untouched —
   this component only changes HOW the actions are surfaced.

   actions: Array<{ key, label, icon?, onClick?, disabled?, divider?, danger?, confirm? }>
     divider — render a separator line above this item.
     danger  — render the item in the theme's danger/warning color.
     confirm — show a small confirm modal before running onClick.
*/

const MENU_WIDTH = 224;
const MENU_GAP = 6;
const CLOSE_MS = 150;          // fade-out duration
const MIN_FEEDBACK_MS = 240;   // minimum spinner time so clicks feel registered

/* Progressively-numbered instance ids so the "close all others" broadcast
   never self-closes the menu that just opened. */
let lastInstanceId = 0;

const Icons = {
  more: (
    <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" focusable="false">
      <circle cx="12" cy="5" r="1.7" />
      <circle cx="12" cy="12" r="1.7" />
      <circle cx="12" cy="19" r="1.7" />
    </svg>
  ),
};

const ActionMenu = ({ actions = [], triggerLabel = 'More actions' }) => {
  const [open, setOpen] = useState(false);
  const [closing, setClosing] = useState(false);
  const [pos, setPos] = useState({ left: 0, top: 0, up: false });
  const [activeIndex, setActiveIndex] = useState(-1);
  const [busyKey, setBusyKey] = useState(null);
  const [confirmAction, setConfirmAction] = useState(null);
  const wrapRef = useRef(null);
  const popRef = useRef(null);
  const idRef = useRef(++lastInstanceId);
  const closeTimerRef = useRef(null);
  const busyRef = useRef(false);
  const lastRectRef = useRef(null);
  const rowRef = useRef(null);
  const wasPopupFocusedRef = useRef(false);

  /* Tint the row this menu belongs to so it is obvious which row is active. */
  const setRowHighlight = useCallback((on) => {
    const tr = wrapRef.current ? wrapRef.current.closest('tr') : null;
    if (tr) {
      if (on) {
        rowRef.current = tr;
        tr.classList.add('has-open-menu');
      } else if (rowRef.current === tr) {
        tr.classList.remove('has-open-menu');
        rowRef.current = null;
      }
    }
  }, []);

  const close = useCallback(() => {
    setActiveIndex(-1);
    setRowHighlight(false);
    if (closeTimerRef.current) return;
    setClosing(true);
    closeTimerRef.current = window.setTimeout(() => {
      closeTimerRef.current = null;
      setClosing(false);
      setOpen(false);
      /* return focus to the trigger when the popup had it */
      if (wasPopupFocusedRef.current) {
        const trigger = wrapRef.current && wrapRef.current.querySelector('.btn-action');
        if (trigger) trigger.focus();
      }
      wasPopupFocusedRef.current = false;
    }, CLOSE_MS);
  }, [setRowHighlight]);

  useEffect(() => {
    if (!open) return undefined;

    const onMenuClose = (ev) => {
      if (ev.detail && ev.detail.id === idRef.current) return; /* ignore own broadcast */
      close();
    };
    const onOutside = (ev) => {
      if (busyRef.current) return;              /* don't close mid-processing */
      if (wrapRef.current && !wrapRef.current.contains(ev.target)) close();
    };
    const onKey = (ev) => {
      if (busyRef.current) return;
      if (ev.key === 'Escape') {
        ev.preventDefault();
        close();
      }
    };
    window.addEventListener('action-menu-close', onMenuClose);
    window.addEventListener('mousedown', onOutside);
    window.addEventListener('keydown', onKey);
    return () => {
      window.removeEventListener('action-menu-close', onMenuClose);
      window.removeEventListener('mousedown', onOutside);
      window.removeEventListener('keydown', onKey);
    };
  }, [open, close]);

  /* The popup is position:fixed, so it must track the trigger row while the
     surrounding table/viewport scrolls or resizes — otherwise it drifts away from
     the kebab button (the "menu moves between rows" symptom). Re-anchor it to the
     button's LIVE viewport rect on any scroll/resize. */
  useEffect(() => {
    if (!open) return undefined;

    const reanchor = (ev) => {
      if (busyRef.current) return;
      if (ev.type === 'scroll'
          && wrapRef.current
          && wrapRef.current.contains(ev.target)) return;
      const trigger = wrapRef.current && wrapRef.current.querySelector('.btn-action');
      if (trigger) openMenuAt(trigger.getBoundingClientRect());
    };
    window.addEventListener('scroll', reanchor, true);
    window.addEventListener('resize', reanchor, true);
    return () => {
      window.removeEventListener('scroll', reanchor, true);
      window.removeEventListener('resize', reanchor, true);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  /* give the list keyboard focus so arrow keys work immediately */
  useEffect(() => {
    if (open && popRef.current) popRef.current.focus();
  }, [open]);

  /* make sure a row highlight never leaks if the component unmounts */
  useEffect(() => () => setRowHighlight(false), [setRowHighlight]);

  const openMenuAt = (rect) => {
    lastRectRef.current = rect;

    /* announce to other open menus so only one stays open */
    window.dispatchEvent(
      new CustomEvent('action-menu-close', { detail: { id: idRef.current } })
    );

    /* estimate dropdown height to flip upward when there is no room below */
    const itemHeight = 38;
    const estHeight = 12 + actions.length * itemHeight + 12;
    const spaceBelow = window.innerHeight - rect.bottom - MENU_GAP;
    const spaceAbove = rect.top - MENU_GAP;
    const up = spaceBelow < estHeight && spaceAbove > spaceBelow;

    let left = rect.right - MENU_WIDTH;           /* right-aligned to the trigger */
    if (left < 8) left = 8;                       /* clamp against viewport edges */
    if (left + MENU_WIDTH > window.innerWidth - 8) {
      left = window.innerWidth - MENU_WIDTH - 8;
    }
    const top = up ? rect.top - estHeight - MENU_GAP : rect.bottom + MENU_GAP;

    if (closeTimerRef.current) {
      window.clearTimeout(closeTimerRef.current);
      closeTimerRef.current = null;
    }
    setPos({ left, top, up });
    setActiveIndex(actions.length ? 0 : -1);
    setClosing(false);
    setOpen(true);
    setRowHighlight(true);
  };

  const openMenu = (e) => {
    openMenuAt(e.currentTarget.getBoundingClientRect());
  };

  /* Run the handler with a brief spinner, then fade the menu out.
     `onClick` may be sync (navigation) or async (API call) — both are fine. */
  const beginAction = (action) => {
    setActiveIndex(-1);
    setBusyKey(action.key);
    busyRef.current = true;
    wasPopupFocusedRef.current = isPopupFocused();
    const started = Date.now();
    const finish = () => {
      const wait = Math.max(0, MIN_FEEDBACK_MS - (Date.now() - started));
      window.setTimeout(() => {
        busyRef.current = false;
        setBusyKey(null);
        setConfirmAction(null);
        close();
      }, wait);
    };
    const invoke = () => {
      if (action && typeof action.onClick === 'function') action.onClick();
    };
    try {
      const result = invoke();
      if (result && typeof result.then === 'function') {
        result.then(finish, finish);
      } else {
        finish();
      }
    } catch (err) {
      finish();
    }
  };

  function isPopupFocused() {
    return !!(popRef.current &&
      (document.activeElement === popRef.current || popRef.current.contains(document.activeElement)));
  }

  const handleItemClick = (action) => {
    if (busyRef.current) return;
    if (action.disabled) return;
    if (action.confirm) {
      setConfirmAction(action);
      close();                                  /* fade dropdown, show confirm */
    } else {
      beginAction(action);
    }
  };

  const onPopupKeyDown = (ev) => {
    if (busyRef.current) return;
    const last = actions.length - 1;
    switch (ev.key) {
      case 'ArrowDown':
        ev.preventDefault();
        setActiveIndex((i) => (i >= last ? 0 : i + 1));
        break;
      case 'ArrowUp':
        ev.preventDefault();
        setActiveIndex((i) => (i <= 0 ? last : i - 1));
        break;
      case 'Home':
        ev.preventDefault();
        setActiveIndex(0);
        break;
      case 'End':
        ev.preventDefault();
        setActiveIndex(last);
        break;
      case 'Enter':
      case ' ':
        if (activeIndex >= 0 && activeIndex < actions.length) {
          ev.preventDefault();
          const action = actions[activeIndex];
          if (!action.disabled) handleItemClick(action);
        }
        break;
      default:
        break;
    }
  };

  /* reopen the dropdown (used when the confirm modal is cancelled) */
  const cancelConfirm = () => {
    setConfirmAction(null);
    if (lastRectRef.current) openMenuAt(lastRectRef.current);
  };

  const confirmMessage = confirmAction
    ? confirmAction.confirmMessage
      || `Are you sure you want to ${(confirmAction.confirmText || confirmAction.label || 'continue').toLowerCase()}?`
    : '';

  return (
    <div className="actions-menu" ref={wrapRef}>
      <button
        type="button"
        className="btn-action btn-action--icon"
        aria-haspopup="menu"
        aria-expanded={open}
        aria-label={triggerLabel}
        title={triggerLabel}
        onClick={openMenu}
      >
        {Icons.more}
      </button>

      {open && !confirmAction && (
        <div
          ref={popRef}
          tabIndex={-1}
          className={`actions-menu-pop${pos.up ? ' actions-menu-pop--up' : ''}${closing ? ' actions-menu-pop--closing' : ''}`}
          role="menu"
          aria-orientation="vertical"
          style={{ left: pos.left, top: pos.top, minWidth: MENU_WIDTH, pointerEvents: busyRef.current ? 'none' : 'auto' }}
          onKeyDown={onPopupKeyDown}
        >
          {actions.map((action, i) => (
            <React.Fragment key={action.key}>
              {action.divider && <div className="actions-menu-divider" role="separator" />}
              <button
                type="button"
                role="menuitem"
                tabIndex={-1}
                className={`actions-menu-item${activeIndex === i ? ' actions-menu-item--active' : ''}${action.danger ? ' actions-menu-item--danger' : ''}`}
                onMouseEnter={() => !busyRef.current && setActiveIndex(i)}
                onClick={() => handleItemClick(action)}
                disabled={action.disabled || false}
              >
                <span className="actions-menu-item-icon">
                  {busyKey === action.key
                    ? <span className="actions-menu-item-spinner" aria-hidden="true" />
                    : action.icon}
                </span>
                {busyKey === action.key ? `${action.label}…` : action.label}
              </button>
            </React.Fragment>
          ))}
        </div>
      )}

      {confirmAction && (
        <div
          className="actions-confirm-overlay"
          onMouseDown={(e) => { if (e.target === e.currentTarget) cancelConfirm(); }}
          onKeyDown={(e) => { if (e.key === 'Escape') cancelConfirm(); }}
        >
          <div
            className="actions-confirm-modal"
            role="dialog"
            aria-modal="true"
            aria-label={confirmMessage}
          >
            <div className="actions-confirm-msg">{confirmMessage}</div>
            <div className="actions-confirm-actions">
              <button type="button" className="actions-confirm-btn" autoFocus onClick={cancelConfirm} disabled={busyRef.current}>
                Cancel
              </button>
              <button
                type="button"
                className={`actions-confirm-btn actions-confirm-btn--danger${busyKey === confirmAction.key ? ' is-loading' : ''}`}
                onClick={() => beginAction(confirmAction)}
                disabled={busyRef.current}
              >
                {busyKey === confirmAction.key && <span className="actions-confirm-spinner" aria-hidden="true" />}
                {busyKey === confirmAction.key ? 'Working…' : 'Confirm'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default ActionMenu;