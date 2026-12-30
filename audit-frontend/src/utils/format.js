// Display helpers for recommendation fields.

/**
 * Format a semicolon-separated responsible-staff value into a readable,
 * de-duplicated, comma-joined list. Historical records joined names on every
 * save, so the same person can appear multiple times with stray `;;` gaps.
 */
export const formatResponsibleStaff = (value) => {
  if (!value) return null;
  const names = value
    .split(';')
    .map((s) => s.trim())
    .filter(Boolean);
  const seen = new Set();
  const unique = [];
  for (const name of names) {
    const key = name.toLowerCase();
    if (!seen.has(key)) {
      seen.add(key);
      unique.push(name);
    }
  }
  return unique.length ? unique.join(', ') : null;
};