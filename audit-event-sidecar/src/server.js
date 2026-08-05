const express = require('express');
const cors = require('cors');
const { Pool } = require('pg');
const fs = require('fs');
const path = require('path');
const EventQueue = require('./queue');

const PORT = Number(process.env.PORT || 8090);
const DATABASE_URL = process.env.DATABASE_URL || 'postgresql://postgres:changeme@localhost:5432/auditdb';
const FRONTEND_ORIGIN = process.env.FRONTEND_ORIGIN || 'http://localhost:3000';
const FLUSH_INTERVAL_MS = Number(process.env.FLUSH_INTERVAL_MS || 1000);
const BATCH_SIZE = Number(process.env.BATCH_SIZE || 100);
const MAX_QUEUE_SIZE = Number(process.env.MAX_QUEUE_SIZE || 5000);

const app = express();
const pool = new Pool({ connectionString: DATABASE_URL });
const queue = new EventQueue({ maxSize: MAX_QUEUE_SIZE });

// Prometheus metric state (exposed at /metrics)
const flushLatencyMsTotal = { value: 0, count: 0 };
const startedAt = Date.now();

app.use(cors({ origin: FRONTEND_ORIGIN, credentials: true }));
app.use(express.json({ limit: '64kb' }));

function nowIso() {
  return new Date().toISOString();
}

function normalizeEvent(body, req) {
  return {
    user_id: stringOrNull(body.user_id || body.userId),
    user_email: stringOrNull(body.user_email || body.userEmail),
    action: String(body.action || 'unknown').slice(0, 160),
    event_timestamp: body.timestamp || body.event_timestamp || nowIso(),
    source: String(body.source || 'frontend').slice(0, 40),
    page_url: stringOrNull(body.page_url || body.pageUrl),
    metadata: body.metadata && typeof body.metadata === 'object' ? body.metadata : {},
    ip_address: req.headers['x-forwarded-for']?.split(',')[0]?.trim() || req.socket.remoteAddress || null,
    user_agent: req.headers['user-agent'] || null,
  };
}

function stringOrNull(value) {
  if (value === undefined || value === null || value === '') {
    return null;
  }
  return String(value).slice(0, 2000);
}

async function ensureSchema() {
  const schemaPath = path.join(__dirname, '..', 'schema.sql');
  const schema = fs.readFileSync(schemaPath, 'utf8');
  await pool.query(schema);
}

async function flushBatch() {
  const batch = queue.drain(BATCH_SIZE);
  if (batch.length === 0) {
    return;
  }

  const values = [];
  const placeholders = batch.map((event, index) => {
    const base = index * 9;
    values.push(
      event.user_id,
      event.user_email,
      event.action,
      event.event_timestamp,
      event.source,
      event.page_url,
      JSON.stringify(event.metadata),
      event.ip_address,
      event.user_agent
    );
    return `($${base + 1}, $${base + 2}, $${base + 3}, $${base + 4}, $${base + 5}, $${base + 6}, $${base + 7}::jsonb, $${base + 8}, $${base + 9})`;
  });

  const flushStart = Date.now();
  try {
    await pool.query(
      `INSERT INTO audit_event_logs
       (user_id, user_email, action, event_timestamp, source, page_url, metadata, ip_address, user_agent)
       VALUES ${placeholders.join(', ')}`,
      values
    );
    queue.markFlushed(batch.length);
    flushLatencyMsTotal.value += Date.now() - flushStart;
    flushLatencyMsTotal.count += 1;
  } catch (error) {
    for (const event of batch.reverse()) {
      queue.enqueue(event, { countAccepted: false });
    }
    queue.markFlushFailed(batch.length);
    console.error('[event-sidecar] flush failed:', error.message);
  }
}

app.post('/events', (req, res) => {
  queue.enqueue(normalizeEvent(req.body || {}, req));
  res.status(202).json({ accepted: true });
});

app.get('/api/events', async (req, res) => {
  const limit = Math.min(Number(req.query.limit || 100), 500);
  const { rows } = await pool.query(
    `SELECT id, user_id, user_email, action, event_timestamp, source, page_url, metadata, ip_address, user_agent, created_at
     FROM audit_event_logs
     ORDER BY created_at DESC
     LIMIT $1`,
    [limit]
  );
  res.json(rows);
});

app.get('/health', (_req, res) => {
  res.json({
    ok: true,
    uptimeSeconds: Math.floor((Date.now() - startedAt) / 1000),
    queued: queue.size(),
    dropped: queue.droppedCount(),
  });
});

// Prometheus text-format metrics for scrape by Prometheus/Grafana.
app.get('/metrics', (_req, res) => {
  const avgFlushMs = flushLatencyMsTotal.count > 0
    ? (flushLatencyMsTotal.value / flushLatencyMsTotal.count).toFixed(2)
    : 0;
  const lines = [
    '# HELP event_sidecar_uptime_seconds Sidecar process uptime',
    '# TYPE event_sidecar_uptime_seconds gauge',
    `event_sidecar_uptime_seconds ${Math.floor((Date.now() - startedAt) / 1000)}`,
    '# HELP event_sidecar_events_accepted_total Events enqueued for batching',
    '# TYPE event_sidecar_events_accepted_total counter',
    `event_sidecar_events_accepted_total ${queue.acceptedCount()}`,
    '# HELP event_sidecar_events_flushed_total Events successfully written to audit_event_logs',
    '# TYPE event_sidecar_events_flushed_total counter',
    `event_sidecar_events_flushed_total ${queue.flushedCount()}`,
    '# HELP event_sidecar_events_flush_failed_total Events whose batch insert failed',
    '# TYPE event_sidecar_events_flush_failed_total counter',
    `event_sidecar_events_flush_failed_total ${queue.flushFailedCount()}`,
    '# HELP event_sidecar_events_dropped_total Events dropped because the queue overflowed',
    '# TYPE event_sidecar_events_dropped_total counter',
    `event_sidecar_events_dropped_total ${queue.droppedCount()}`,
    '# HELP event_sidecar_queue_size Current in-memory queue depth',
    '# TYPE event_sidecar_queue_size gauge',
    `event_sidecar_queue_size ${queue.size()}`,
    '# HELP event_sidecar_flush_duration_ms Average flush duration per batch',
    '# TYPE event_sidecar_flush_duration_ms gauge',
    `event_sidecar_flush_duration_ms ${avgFlushMs}`,
  ];
  res.type('text/plain; version=0.0.4').send(lines.join('\n') + '\n');
});

app.get('/tracker.js', (_req, res) => {
  res.type('application/javascript').send(trackerScript());
});

app.get('/dashboard', (_req, res) => {
  res.type('html').send(dashboardHtml());
});

function trackerScript() {
  return `
(function () {
  if (window.__auditSidecarTrackerInstalled) return;
  window.__auditSidecarTrackerInstalled = true;

  var endpoint = (window.auditTrackerConfig && window.auditTrackerConfig.endpoint) || 'http://localhost:${PORT}/events';

  function user() {
    return {
      userId: localStorage.getItem('userId') || localStorage.getItem('userEmail') || null,
      userEmail: localStorage.getItem('userEmail') || null,
      role: localStorage.getItem('userRole') || null,
      department: localStorage.getItem('userDepartment') || null
    };
  }

  function send(action, metadata) {
    var currentUser = user();
    var payload = JSON.stringify({
      userId: currentUser.userId,
      userEmail: currentUser.userEmail,
      action: action,
      timestamp: new Date().toISOString(),
      source: 'frontend-sidecar',
      pageUrl: location.href,
      metadata: Object.assign({
        role: currentUser.role,
        department: currentUser.department
      }, metadata || {})
    });

    if (navigator.sendBeacon) {
      var blob = new Blob([payload], { type: 'application/json' });
      if (navigator.sendBeacon(endpoint, blob)) return;
    }

    setTimeout(function () {
      fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: payload,
        keepalive: true
      }).catch(function () {});
    }, 0);
  }

  window.auditTrack = send;

  function labelFor(el) {
    if (!el) return 'unknown';
    return (
      el.getAttribute('data-audit-action') ||
      el.getAttribute('aria-label') ||
      el.innerText ||
      el.textContent ||
      el.value ||
      el.name ||
      el.id ||
      el.tagName ||
      'unknown'
    ).trim().replace(/\\s+/g, ' ').slice(0, 120);
  }

  document.addEventListener('click', function (event) {
    var target = event.target && event.target.closest
      ? event.target.closest('button, a, input[type="button"], input[type="submit"], [role="button"], [data-audit-action]')
      : null;
    if (!target) return;
    send('ui.click', {
      label: labelFor(target),
      tag: target.tagName ? target.tagName.toLowerCase() : null,
      href: target.getAttribute && target.getAttribute('href')
    });
  }, true);

  function pageView() {
    send('page.view', { title: document.title });
  }

  var pushState = history.pushState;
  history.pushState = function () {
    var result = pushState.apply(history, arguments);
    setTimeout(pageView, 0);
    return result;
  };
  window.addEventListener('popstate', pageView);
  pageView();

  if (window.fetch) {
    var originalFetch = window.fetch.bind(window);
    window.fetch = function (input, init) {
      var startedAt = Date.now();
      var url = typeof input === 'string' ? input : input && input.url;
      var method = ((init && init.method) || (input && input.method) || 'GET').toUpperCase();
      var shouldTrack = url && method !== 'GET' && String(url).indexOf(endpoint) !== 0;

      return originalFetch(input, init).then(function (response) {
        if (shouldTrack) {
          send('api.request', {
            method: method,
            url: String(url),
            status: response.status,
            ok: response.ok,
            durationMs: Date.now() - startedAt
          });
        }
        return response;
      }).catch(function (error) {
        if (shouldTrack) {
          send('api.request_failed', {
            method: method,
            url: String(url),
            message: error && error.message,
            durationMs: Date.now() - startedAt
          });
        }
        throw error;
      });
    };
  }
})();`;
}

function dashboardHtml() {
  return `<!doctype html>
<html>
<head>
  <meta charset="utf-8">
  <title>Event Logs Dashboard</title>
  <style>
    body { font-family: Arial, sans-serif; margin: 24px; background: #f7f8fa; color: #1f2937; }
    table { width: 100%; border-collapse: collapse; background: white; }
    th, td { padding: 10px; border-bottom: 1px solid #e5e7eb; text-align: left; vertical-align: top; }
    th { background: #111827; color: white; position: sticky; top: 0; }
    code { white-space: pre-wrap; font-size: 12px; }
    .bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    button { padding: 8px 12px; cursor: pointer; }
  </style>
</head>
<body>
  <div class="bar">
    <h1>Event Logs</h1>
    <button onclick="load()">Refresh</button>
  </div>
  <table>
    <thead>
      <tr><th>Time</th><th>User</th><th>Action</th><th>Source</th><th>Page</th><th>Metadata</th></tr>
    </thead>
    <tbody id="rows"></tbody>
  </table>
  <script>
    async function load() {
      const res = await fetch('/api/events?limit=200');
      const events = await res.json();
      document.getElementById('rows').innerHTML = events.map(e => '<tr>' +
        '<td>' + new Date(e.created_at).toLocaleString() + '</td>' +
        '<td>' + (e.user_email || e.user_id || '') + '</td>' +
        '<td>' + e.action + '</td>' +
        '<td>' + e.source + '</td>' +
        '<td>' + (e.page_url || '') + '</td>' +
        '<td><code>' + JSON.stringify(e.metadata || {}, null, 2) + '</code></td>' +
      '</tr>').join('');
    }
    load();
  </script>
</body>
</html>`;
}

async function start() {
  await ensureSchema();
  setInterval(flushBatch, FLUSH_INTERVAL_MS).unref();
  app.listen(PORT, () => {
    console.log(`[event-sidecar] listening on http://localhost:${PORT}`);
    console.log(`[event-sidecar] dashboard http://localhost:${PORT}/dashboard`);
  });
}

process.on('SIGINT', async () => {
  await flushBatch();
  await pool.end();
  process.exit(0);
});

start().catch((error) => {
  console.error('[event-sidecar] failed to start:', error);
  process.exit(1);
});
