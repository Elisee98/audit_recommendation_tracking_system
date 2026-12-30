import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { summaryMatrixService } from '../services/api';
import DateRangePicker from './DateRangePicker';
import Navbar from './Navbar';
import Toast, { useToast } from './Toast';
import { canAccessSummaryMatrix, getUserRole } from '../utils/roleUtils';
import { statusStyle } from '../styles/statusTokens';
import { MATRIX_COLUMNS, fmtPct, periodError, todayIso } from '../utils/summaryMatrix';
import './Reports.css';
import './SummaryMatrix.css';

/** Translate backend/HTTP failures into plain user language (no raw codes). */
const friendlyMatrixError = (err) => {
  const raw = err?.message || '';
  if (/403/.test(raw)) return 'You do not have permission to view the Summary Matrix for this period.';
  if (/401/.test(raw)) return 'Your session expired. Please log in again.';
  if (/400|BAD_REQUEST|invalid/i.test(raw)) {
    return 'That reporting period could not be used. Check the start and end dates, then try again.';
  }
  if (/502|AUDIT_SERVICE_UNAVAILABLE|unavailable|network|fetch|failed/i.test(raw)) {
    return 'The report service is temporarily unavailable. Please try again shortly.';
  }
  return raw || 'Failed to load Summary Matrix';
};

const SummaryMatrix = () => {
  const navigate = useNavigate();
  const role = getUserRole();
  const { toasts, showToast, dismissToast } = useToast();
  const [dateFrom, setDateFrom] = useState('2025-07-01');
  const [dateTo, setDateTo] = useState('2026-06-30');
  const [matrix, setMatrix] = useState(null);
  const [loading, setLoading] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [error, setError] = useState('');

  const authorized = useMemo(() => canAccessSummaryMatrix(role), [role]);

  const load = useCallback(async () => {
    const validation = periodError(dateFrom, dateTo);
    if (validation) {
      // Client-side guard: never send an invalid range (avoids HTTP 400 entirely).
      setError(validation);
      return;
    }
    setLoading(true);
    setError('');
    try {
      const data = await summaryMatrixService.getMatrix(dateFrom, dateTo);
      setMatrix(data);
    } catch (err) {
      setError(friendlyMatrixError(err));
    } finally {
      setLoading(false);
    }
  }, [dateFrom, dateTo]);

  useEffect(() => {
    if (!authorized) return;
    load();
  }, [authorized, load]);

  const handleExport = async () => {
    const validation = periodError(dateFrom, dateTo);
    if (validation) {
      showToast({ type: 'error', message: validation });
      return;
    }
    setExporting(true);
    try {
      await summaryMatrixService.exportToExcel(dateFrom, dateTo);
      showToast({ type: 'success', message: 'Summary Matrix downloaded successfully' });
    } catch (err) {
      showToast({ type: 'error', message: friendlyMatrixError(err) || 'Failed to export Summary Matrix' });
    } finally {
      setExporting(false);
    }
  };

  if (!authorized) {
    return (
      <Navbar>
        <div className="reports-page">
          <Toast toasts={toasts} onDismiss={dismissToast} />
          <h2>Summary Matrix</h2>
          <p>You do not have permission to view the Summary Matrix.</p>
          <button type="button" className="btn-secondary" onClick={() => navigate('/home')}>Back to Home</button>
        </div>
      </Navbar>
    );
  }

  return (
    <Navbar activePage="reports">
      <div className="reports-page matrix-page">
        <Toast toasts={toasts} onDismiss={dismissToast} />
        <div className="matrix-hero">
          <div className="matrix-hero-text">
            <p className="matrix-eyebrow">Audit Tracking System · Summary Matrix</p>
            <h2>Excel Summary Matrix</h2>
            <p className="reports-sub">
              {matrix?.period?.label ? `Reporting period: ${matrix.period.label}` : 'Select a reporting period'}
              {matrix?.scope ? ` · Scope: ${matrix.scope === 'ORGANIZATION' ? 'Rwanda Revenue Authority' : matrix.scope}` : ''}
            </p>
          </div>
          <div className="matrix-hero-actions">
            <button type="button" className="btn-primary matrix-export" onClick={handleExport} disabled={exporting || loading}>
              {exporting ? 'Exporting…' : 'Export Excel'}
            </button>
          </div>
        </div>

        <div className="matrix-period-card">
          <div className="matrix-period-head">
            <div>
              <h3>Select a reporting period</h3>
              <p>Choose the start and end dates. The same period filters the preview and the Excel export.</p>
            </div>
            <button type="button" className="btn-primary" onClick={load} disabled={loading}>
              {loading ? 'Loading…' : 'Apply'}
            </button>
          </div>
          <div className="matrix-period-body">
            <DateRangePicker from={dateFrom} to={dateTo} max={todayIso()} onFromChange={setDateFrom} onToChange={setDateTo} />
          </div>
          {periodError(dateFrom, dateTo) && (
            <p className="matrix-hint matrix-hint--error" role="alert">{periodError(dateFrom, dateTo)}</p>
          )}
        </div>

        {error && (
          <div className="matrix-alert" role="alert">
            <strong>Could not load the matrix.</strong>
            <span>{error}</span>
            <button type="button" className="btn-secondary" onClick={load}>Try again</button>
          </div>
        )}
        {loading && (
          <div className="matrix-skeleton" aria-live="polite">
            {[0, 1, 2].map((i) => (<div key={i} className="matrix-skeleton-row" />))}
            <p>Loading Summary Matrix…</p>
          </div>
        )}

        {!loading && !error && matrix?.sections?.map((section) => (
          <section key={section.key} className="matrix-section">
            <h3>{section.title}</h3>
            <div className="table-wrap">
              <table className="reports-table matrix-table">
                <thead>
                  <tr>
                    {MATRIX_COLUMNS.map((col) => (
                      <th key={col.key}>{col.label}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {(section.rows || []).map((row, idx) => (
                    <tr key={`${row.label}-${idx}`}>
                      {MATRIX_COLUMNS.map((col) => {
                        if (col.key === 'label') return <td key={col.key}>{row.label}</td>;
                        if (col.pct) return <td key={col.key} className="td-num">{fmtPct(row[col.key])}</td>;
                        const style = col.status ? statusStyle(col.status) : null;
                        return (
                          <td
                            key={col.key}
                            className="td-num"
                            style={style ? { background: style.bg, color: style.ink, fontWeight: 600 } : undefined}
                          >
                            {row[col.key] ?? 0}
                          </td>
                        );
                      })}
                    </tr>
                  ))}
                  {(!section.rows || section.rows.length === 0) && (
                    <tr><td colSpan={MATRIX_COLUMNS.length}>No records in this period (0%)</td></tr>
                  )}
                  {section.total && (
                    <tr className="matrix-total">
                      {MATRIX_COLUMNS.map((col) => {
                        if (col.key === 'label') return <td key={col.key}>Total</td>;
                        if (col.pct) return <td key={col.key} className="td-num">{fmtPct(section.total[col.key])}</td>;
                        return <td key={col.key} className="td-num">{section.total[col.key] ?? 0}</td>;
                      })}
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </section>
        ))}
      </div>
    </Navbar>
  );
};

export default SummaryMatrix;
