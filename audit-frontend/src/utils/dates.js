// Date + time, en-GB short form (e.g. "15 Jan 2026, 09:30").
export const fmtDateTime = (value) => {
  if (!value) return '—';
  return new Date(value).toLocaleString('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  });
};

// Date only, en-GB short form (e.g. "15 Jan 2026"). Falls back to the raw value
// when the date cannot be parsed.
export const fmtDate = (value) => {
  if (!value) return '—';
  const date = new Date(value);
  return isNaN(date) ? value : date.toLocaleDateString('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric',
  });
};