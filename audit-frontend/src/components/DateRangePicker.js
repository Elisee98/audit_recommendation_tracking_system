import React, { useEffect, useRef, useState } from 'react';
import { actionIcons } from './actionIcons';
import './DateRangePicker.css';

const fmt = (d) => {
  if (!d) return '';
  const dt = new Date(`${d}T00:00:00`);
  if (Number.isNaN(dt.getTime())) return d;
  return dt.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
};

const DateRangePicker = ({ from, to, max = '', onFromChange, onToChange }) => {
  const [open, setOpen] = useState(false);
  const wrapRef = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const onOutside = (ev) => {
      if (wrapRef.current && !wrapRef.current.contains(ev.target)) setOpen(false);
    };
    const onKey = (ev) => {
      if (ev.key === 'Escape') {
        ev.preventDefault();
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', onOutside);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onOutside);
      document.removeEventListener('keydown', onKey);
    };
  }, [open]);

  const label = from && to
    ? `${fmt(from)} – ${fmt(to)}`
    : from ? `From ${fmt(from)}`
    : to ? `Until ${fmt(to)}`
    : 'Select a date range';

  return (
    <div className="date-range-picker" ref={wrapRef}>
      <button
        type="button"
        className="date-range-trigger"
        onClick={() => setOpen(!open)}
        aria-haspopup="dialog"
        aria-expanded={open}
      >
        <span className="date-range-trigger-icon">{actionIcons.calendar}</span>
        <span className={`date-range-trigger-label ${from || to ? 'has-value' : ''}`}>
          {label}
        </span>
        <span className={`date-range-trigger-chevron ${open ? 'is-open' : ''}`}>
          {actionIcons.chevronDown}
        </span>
      </button>

      {open && (
        <div className="date-range-pop" role="dialog" aria-label="Filter by date range">
          <div className="date-range-pop-header">Date period</div>
          <div className="date-range-pop-fields">
            <label className="date-range-pop-field">
              <span>From</span>
              <input
                type="date"
                className="date-range-input"
                value={from}
                max={max}
                onChange={(e) => onFromChange(e.target.value)}
              />
            </label>
            <label className="date-range-pop-field">
              <span>To</span>
              <input
                type="date"
                className="date-range-input"
                value={to}
                min={from || undefined}
                max={max}
                onChange={(e) => onToChange(e.target.value)}
              />
            </label>
          </div>
          <div className="date-range-pop-actions">
            <button
              type="button"
              className="date-range-clear"
              onClick={() => {
                onFromChange('');
                onToChange('');
              }}
              disabled={!from && !to}
            >
              Clear
            </button>
            <button type="button" className="date-range-done" onClick={() => setOpen(false)}>
              Done
            </button>
          </div>
        </div>
      )}
    </div>
  );
};

export default DateRangePicker;