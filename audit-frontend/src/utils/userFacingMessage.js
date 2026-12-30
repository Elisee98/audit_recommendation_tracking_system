/**
 * Formats API error messages for end users.
 *
 * The API layer appends technical context to failures, e.g.
 * "Invalid email or password [INVALID_CREDENTIALS] (HTTP 401)". That is useful
 * in logs but noisy in the UI — login must show only the plain message.
 */
export const userFacingMessage = (raw, fallback = 'An error occurred. Please try again.') => {
  if (!raw) return fallback;
  const message = String(raw)
    // "… [ERROR_CODE] (HTTP 401)" or "… (HTTP 401)"
    .replace(/\s*\[[A-Z0-9_]+\]\s*\(HTTP \d+\)/g, '')
    .replace(/\s*\(HTTP \d+\)/g, '')
    .trim();
  return message || fallback;
};

export default userFacingMessage;
