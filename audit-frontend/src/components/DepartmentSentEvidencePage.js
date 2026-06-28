import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { evidenceService, auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserDepartment, getUserRole, logout } from '../utils/roleUtils';
import Navbar from './Navbar';
import './DepartmentEvidencePage.css';

const DepartmentSentEvidencePage = () => {
  const navigate = useNavigate();
  const userDepartment = getUserDepartment() || '';
  const userRole = getUserRole();
  const [userEmail, setUserEmail] = useState('');
  const [sidebarHidden, setSidebarHidden] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [items, setItems] = useState([]);
  const [openId, setOpenId] = useState(null);
  const [recStatusMap, setRecStatusMap] = useState({});

  const preview = (s, n = 180) => {
    if (!s) return '';
    const t = String(s).trim();
    if (t.length <= n) return t;
    return `${t.slice(0, n)}…`;
  };

  useEffect(() => {
    setUserEmail(localStorage.getItem('userEmail') || '');
  }, []);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      if (!userDepartment) {
        setLoading(false);
        return;
      }
      try {
        setLoading(true);
        setError('');
        const [list, allRecs] = await Promise.all([
          evidenceService.getMyDepartmentEvidenceAll(),
          auditRecommendationService.getAllRecommendations().catch(() => []),
        ]);
        if (!cancelled) {
          setItems(Array.isArray(list) ? list : []);
          const map = {};
          (allRecs || []).forEach((r) => { if (r.id) map[r.id] = r.workflowStatus; });
          setRecStatusMap(map);
        }
      } catch (e) {
        if (!cancelled) setError(e?.message || 'Failed to load sent evidence');
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [userDepartment]);

  return (
    <Navbar activePage="department-sent">
        {/* Compact header */}
        <header className="dep-ev-compact-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <img src="/Logo.jpeg" alt="RRA" style={{ height: '44px', width: 'auto', cursor: 'pointer', flexShrink: 0 }} onClick={() => navigate('/home')} title="Home" />
            <div className="dep-ev-compact-header-title">
              <h1>Sent evidence</h1>
              <p>{userDepartment || 'Your department'} — {userRole}</p>
            </div>
          </div>
          <NotificationBell userEmail={userEmail} />
        </header>

      <main className="dep-evidence-main">
        {!userDepartment && (
          <div className="dep-evidence-banner dep-evidence-banner-error">
            Your account has no department assigned. Contact an administrator.
          </div>
        )}

        {error && <div className="dep-evidence-banner dep-evidence-banner-error">{error}</div>}

        <section className="dep-evidence-intro">
          <h2>All submissions</h2>
          <p className="dep-evidence-hint" style={{ marginBottom: '0' }}>
            Evidence your department submitted to the audit team. Pending items are waiting for auditors to create and link
            a formal recommendation.
          </p>
        </section>

        <section className="dep-evidence-intro" style={{ marginTop: '1rem' }}>
          {loading && <p className="dep-evidence-hint">Loading…</p>}
          {!loading && items.length === 0 && (
            <p className="dep-evidence-hint">No submissions yet.</p>
          )}
          {!loading && items.length > 0 && (
            <ul className="dep-evidence-standalone-list">
              {items.map((ev) => (
                <li key={ev.id}>
                  <div className="dep-evidence-sent-header">
                    <strong>{ev.fileName || 'Text only (no file attachment)'}</strong>
                    {!ev.auditRecommendationId ? (
                      <span className="dep-evidence-status dep-evidence-status-pending">Pending — awaiting recommendation</span>
                    ) : recStatusMap[ev.auditRecommendationId] === 'RETURNED_BY_AUDITOR' ? (
                      <span className="dep-evidence-status" style={{ background: 'var(--warning-bg)', color: 'var(--warning-ink)', borderColor: 'var(--warning-border)', fontWeight: 700 }}>
                        Returned for revision — please resubmit
                      </span>
                    ) : (
                      <span className="dep-evidence-status dep-evidence-status-linked">
                        Linked to recommendation {ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`}
                      </span>
                    )}
                  </div>
                  {ev.uploadedAt && (
                    <span className="dep-evidence-hint">Submitted {new Date(ev.uploadedAt).toLocaleString()}</span>
                  )}
                  <div style={{ marginTop: '0.35rem' }}>
                    {ev.fileName && (
                      <button
                        type="button"
                        className="dep-evidence-btn-secondary"
                        style={{ fontSize: '0.85rem', padding: '0.25rem 0.6rem' }}
                        onClick={() => evidenceService.openFile(ev.id)}
                      >
                        Open / download file
                      </button>
                    )}
                    <button
                      type="button"
                      className="dep-evidence-btn-secondary"
                      style={{
                        fontSize: '0.85rem',
                        padding: '0.25rem 0.6rem',
                        marginLeft: ev.fileName ? '0.5rem' : 0,
                      }}
                      onClick={() => setOpenId((prev) => (prev === ev.id ? null : ev.id))}
                    >
                      {openId === ev.id ? 'Hide details' : 'View details'}
                    </button>
                    <button
                      type="button"
                      className="dep-evidence-btn-primary"
                      style={{
                        fontSize: '0.85rem',
                        padding: '0.25rem 0.6rem',
                        marginLeft: '0.5rem',
                      }}
                      onClick={() => navigate(`/department/evidence?edit=${ev.id}`)}
                      title={
                        ev.auditRecommendationId
                          ? 'Edit description and comment (linked to a recommendation)'
                          : 'Edit this submission'
                      }
                    >
                      Edit
                    </button>
                    {ev.auditRecommendationId && (
                      <button
                        type="button"
                        className="dep-evidence-btn-secondary"
                        style={{
                          fontSize: '0.85rem',
                          padding: '0.25rem 0.6rem',
                          marginLeft: '0.5rem',
                        }}
                        onClick={() => navigate(`/reports?highlight=${ev.auditRecommendationId}`)}
                      >
                        View recommendation in Reports
                      </button>
                    )}
                  </div>
                  {/* Keep the list compact — full text is in View details */}
                  {ev.implementationActivities && (
                    <div className="dep-evidence-standalone-desc">
                      <strong>Activities:</strong> {preview(ev.implementationActivities)}
                    </div>
                  )}
                  {ev.personCarriedOut && (
                    <div className="dep-evidence-standalone-desc">
                      <strong>Person:</strong> {preview(ev.personCarriedOut, 120)}
                    </div>
                  )}
                  {ev.description && (
                    <div className="dep-evidence-standalone-desc">
                      <strong>Description:</strong> {preview(ev.description)}
                    </div>
                  )}
                  {ev.comment && (
                    <div className="dep-evidence-standalone-desc">
                      <strong>Comment:</strong> {preview(ev.comment)}
                    </div>
                  )}

                  {openId === ev.id && (
                    <div className="dep-evidence-details">
                      <div className="dep-evidence-standalone-desc" style={{ marginTop: 0 }}>
                        <strong>Full details</strong>
                      </div>
                      <pre>
{`Department: ${userDepartment || '—'}
Submitted: ${ev.uploadedAt ? new Date(ev.uploadedAt).toLocaleString() : '—'}
File: ${ev.fileName || 'Text only'}
Status: ${ev.auditRecommendationId ? `Linked (${ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`})` : 'Pending'}

Activities:
${ev.implementationActivities || '—'}

Person:
${ev.personCarriedOut || '—'}

Description:
${ev.description || '—'}

Comment:
${ev.comment || '—'}
`}
                      </pre>
                    </div>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>
      </main>

      <footer className="dep-evidence-footer">
        <p>&copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department</p>
      </footer>
    </Navbar>
  );
};

export default DepartmentSentEvidencePage;

