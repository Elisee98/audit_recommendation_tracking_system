/**
 * statusTokens.js — single JS source of truth for status colors.
 *
 * Mirrors the semantic status tokens in src/styles/tokens.css. Use this in
 * place of the old, divergent `getStatusColor` (Reports.js) and `statusColor`
 * (RecommendationDetailModal.js) helpers so badges, charts and pills stay in
 * sync everywhere. Raw hex is exported (not CSS var()) because some call sites
 * concatenate alpha suffixes (e.g. color + '20'), which only works on hex.
 *
 * Semantic role mapping (one value per role):
 *   FULLY_IMPLEMENTED            -> success (green)
 *   PARTIALLY_IMPLEMENTED / IN_PROGRESS -> warning (amber)
 *   NOT_IMPLEMENTED             -> danger  (red)
 *   NOT_APPLICABLE             -> info    (blue)   — distinct, on-brand
 *   BEYOND_RRA_MANAGEMENT_CONTROL / PENDING -> neutral (slate gray)
 */

export const STATUS_PALETTE = {
  success: { solid: '#16a34a', bg: '#dcfce7', border: '#bbf7d0', ink: '#166534' },
  warning: { solid: '#d97706', bg: '#fef3c7', border: '#fde68a', ink: '#92400e' },
  danger:  { solid: '#dc2626', bg: '#fee2e2', border: '#fecaca', ink: '#991b1b' },
  info:    { solid: '#1976d2', bg: '#eff6fe', border: '#bfdbfe', ink: '#0d3f7d' },
  neutral: { solid: '#475569', bg: '#f1f5f9', border: '#e2e8f0', ink: '#334155' },
};

/**
 * Resolve any status string (enum form like "FULLY_IMPLEMENTED" or the short
 * camelCase chart keys like "fullyImplemented"/"beyondControl") to a role.
 */
export function statusRole(status) {
  if (!status) return 'neutral';
  const s = String(status).toUpperCase();
  if (s.includes('FULLY')) return 'success';
  if (s.includes('PARTIALLY') || s.includes('IN_PROGRESS') || s.includes('INPROGRESS')) return 'warning';
  if (s.includes('NOT_IMPLEMENTED') || s.includes('NOTIMPLEMENTED')) return 'danger';
  if (s.includes('NOT_APPLICABLE') || s.includes('NOTAPPLICABLE')) return 'info';
  if (s.includes('BEYOND')) return 'neutral';
  if (s.includes('PENDING')) return 'neutral';
  return 'info';
}

/** Full {solid, bg, border, ink} object for a status. */
export const statusStyle = (status) => STATUS_PALETTE[statusRole(status)];

/** Solid hex for a status — safe for chart fills and `+ '20'` alpha concatenation. */
export const statusColor = (status) => STATUS_PALETTE[statusRole(status)].solid;

export default STATUS_PALETTE;
