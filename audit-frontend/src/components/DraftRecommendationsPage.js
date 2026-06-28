import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import {
  getUserRole,
  getUserDepartment,
  canUploadRecommendations,
  canSubmitDepartmentEvidence,
} from '../utils/roleUtils';
import Navbar from './Navbar';
import './DepartmentEvidencePage.css';
import './Reports.css';

const DraftRecommendationsPage = () => {
  const navigate = useNavigate();
  const userRole = getUserRole();
  const userDepartment = useMemo(() => getUserDepartment() || '', []);
  const userEmail = useMemo(() => localStorage.getItem('userEmail') || '', []);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [drafts, setDrafts] = useState([]);

  const allowed = userRole && canUploadRecommendations(userRole);

  const load = async () => {
    try {
      setLoading(true);
      setError('');
      const data = await auditRecommendationService.getAllRecommendations();
      let list = Array.isArray(data) ? data : [];
      list = list.filter((rec) => (rec.workflowStatus || '').toUpperCase() === 'DRAFT');
      // Only dept staff are scoped to their department — auditors see all their own drafts
      if (canSubmitDepartmentEvidence(userRole) && userDepartment) {
        list = list.filter((rec) => rec.responsibleDepartment === userDepartment);
      }
      list.sort((a, b) => {
        const ta = new Date(b.updatedAt || b.createdAt || 0).getTime();
        const tb = new Date(a.updatedAt || a.createdAt || 0).getTime();
        return ta - tb;
      });
      setDrafts(list);
    } catch (e) {
      setError(e?.message || 'Failed to load drafts');
      setDrafts([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!allowed) return;
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [allowed]);

  if (!allowed) {
    return (
      <div className="dep-evidence-page">
        <main className="dep-evidence-main">
          <div className="dep-evidence-banner dep-evidence-banner-error">Access denied.</div>
          <button type="button" className="dep-evidence-btn-secondary" onClick={() => navigate('/home')}>
            Back to Home
          </button>
        </main>
      </div>
    );
  }

  return (
    <Navbar activePage="drafts">
        {/* Compact header */}
        <header className="dep-ev-compact-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <img src="/Logo.jpeg" alt="RRA" style={{ height: '44px', width: 'auto', cursor: 'pointer', flexShrink: 0 }} onClick={() => navigate('/home')} title="Home" />
            <div className="dep-ev-compact-header-title">
              <h1>Saved Drafts</h1>
              <p>Recommendations saved with "Save Draft" — not yet submitted for validation</p>
            </div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
            <button
              type="button"
              onClick={() => navigate('/audit-entry')}
              style={{
                display: 'flex', alignItems: 'center', gap: '0.4rem',
                padding: '0.5rem 1rem', borderRadius: '8px', border: 'none',
                background: 'var(--color-primary)', color: 'var(--color-on-primary)',
                fontWeight: 600, fontSize: '0.88rem', cursor: 'pointer',
                whiteSpace: 'nowrap',
              }}
            >
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                <line x1="12" y1="5" x2="12" y2="19"></line>
                <line x1="5" y1="12" x2="19" y2="12"></line>
              </svg>
              New Finding
            </button>
            <NotificationBell userEmail={userEmail} />
          </div>
        </header>

      <main className="dep-evidence-main">
        {error && <div className="dep-evidence-banner dep-evidence-banner-error">{error}</div>}

        <section className="dep-evidence-intro">
          <p className="dep-evidence-hint" style={{ marginBottom: '1rem' }}>
            Open any row to continue editing. When you are ready, use <strong>Submit</strong> on the Audit Entry form to send the
            recommendation for validation.
          </p>
          <button type="button" className="dep-evidence-btn-primary" onClick={load} disabled={loading}>
            {loading ? 'Refreshing…' : 'Refresh'}
          </button>
        </section>

        <section className="dep-evidence-intro" style={{ marginTop: '1rem' }}>
          {loading && <p className="dep-evidence-hint">Loading…</p>}
          {!loading && drafts.length === 0 && (
            <p className="dep-evidence-hint">No draft recommendations. Use Audit Entry → Save Draft to create one.</p>
          )}

          {!loading && drafts.length > 0 && (
            <div className="reports-inbox-table-wrap" style={{ overflowX: 'auto' }}>
              <table className="reports-inbox-table" style={{ width: '100%', minWidth: '640px' }}>
                <thead>
                  <tr>
                    <th>Finding ID</th>
                    <th>Audit engagement title</th>
                    <th>Audit finding</th>
                    <th>Department</th>
                    <th>Last updated</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {drafts.map((rec) => (
                    <tr key={rec.id}>
                      <td>{rec.recommendationNumber || '—'}</td>
                      <td style={{ maxWidth: '220px', wordBreak: 'break-word' }}>{rec.auditEngagementTitle || '—'}</td>
                      <td style={{ maxWidth: '280px', wordBreak: 'break-word' }}>{rec.findingTitle || '—'}</td>
                      <td style={{ maxWidth: '200px', wordBreak: 'break-word' }}>{rec.responsibleDepartment || '—'}</td>
                      <td>
                        {rec.updatedAt
                          ? new Date(rec.updatedAt).toLocaleString()
                          : rec.createdAt
                            ? new Date(rec.createdAt).toLocaleString()
                            : '—'}
                      </td>
                      <td>
                        <button
                          type="button"
                          className="dep-evidence-btn-primary"
                          onClick={() => navigate(`/audit-entry/${rec.id}`)}
                        >
                          Continue editing
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </Navbar>
  );
};

export default DraftRecommendationsPage;
