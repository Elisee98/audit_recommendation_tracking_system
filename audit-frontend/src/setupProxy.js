/**
 * Create React App dev-server proxy shim.
 *
 * Why this exists:
 * The browser calls the SPA at localhost:3000 and `fetch()` defaults to
 * `mode: 'cors'`, so the browser attaches an `Origin: http://localhost:3000`
 * header even though the request is same-origin. CRA's built-in dev proxy then
 * rewrites that header to the proxy target in its `onProxyReq` hook:
 *
 *   react-dev-utils/WebpackDevServerUtils.js
 *     onProxyReq: proxyReq => {
 *       if (proxyReq.getHeader('origin')) proxyReq.setHeader('origin', target);
 *     }
 *
 * The backend (audit-service and friends) runs Spring's `CorsFilter`, which
 * sees `Origin: http://localhost:8085`, finds it absent from its allowlist, and
 * rejects the request with a 403 "Invalid CORS request" and an empty body -
 * surfaced in the UI as a generic "Failed to create audit recommendation
 * (HTTP 403)".
 *
 * The fix below strips Origin ONLY for genuinely same-origin requests, so the
 * rewrite never happens for them and CORS never engages. A cross-origin request
 * arriving at the dev server keeps its Origin, so CRA still rewrites it to the
 * proxy target and the backend's allowlist still rejects it - the existing
 * security restriction is left intact.
 *
 * This middleware is registered from webpackDevServer.config.js
 * `onBeforeSetupMiddleware`, i.e. ahead of the package.json `proxy` middleware.
 * The `"proxy"` field in package.json is intentionally left in place because it
 * is also what enables the dev server's DNS-rebinding host check.
 */

/** Hosts that all denote this machine's loopback interface. */
const LOOPBACK_HOSTS = new Set(['localhost', '127.0.0.1', '::1']);

/**
 * True when `origin` addresses this dev server. `localhost` and `127.0.0.1` are
 * treated as equivalent because both are loopback and both are on the backend
 * CORS allowlist; a page opened as either spelling must keep working.
 */
function isSameOrigin(origin, host) {
  if (!origin || !host) return false;
  try {
    const originHost = new URL(origin).hostname.replace(/^\[|\]$/g, '');
    const requestHost = host.replace(/:\d+$/, '').replace(/^\[|\]$/g, '');
    if (originHost === requestHost) return true;
    return LOOPBACK_HOSTS.has(originHost) && LOOPBACK_HOSTS.has(requestHost);
  } catch (e) {
    return false;
  }
}

module.exports = function setupProxy(app) {
  app.use((req, res, next) => {
    if (isSameOrigin(req.headers.origin, req.headers.host)) {
      delete req.headers.origin;
    }
    next();
  });
};
