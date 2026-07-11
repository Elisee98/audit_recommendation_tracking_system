import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { evidenceService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserRole, canUploadRecommendations, canSubmitDepartmentEvidence, getUserEmail } from '../utils/roleUtils';
import Navbar from './Navbar';
import './DepartmentEvidencePage.css';

const AuditorSentEvidencePage = () => {
  const navigate = useNavigate();
  const userRole = getUserRole();
  const userEmail = useMemo(() => getUserEmail() || localStorage.getItem('userEmail') || '', []);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [items, setItems] = useState([]);
  const [openId, setOpenId] = useState(null);
  const [departmentFilter, setDepartmentFilter] = useState('');

  const preview = (s, n = 180) => {
    if (!s) return '';
    const t = String(s).trim();
    if (t.length <= n) return t;
    return `${t.slice(0, n)}…`;
  };

  const isAuditorView = userRole && canUploadRecommendations(userRole) && !canSubmitDepartmentEvidence(userRole);

  const load = async () => {
    try {
      setLoading(true);
      setError('');
      const list = await evidenceService.getAllDepartmentEvidenceForAuditors(departmentFilter || null);
      setItems(Array.isArray(list) ? list : []);
    } catch (e) {
      setError(e?.message || 'Failed to load evidence');
      setItems([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!isAuditorView) return;
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isAuditorView, departmentFilter]);

  if (!isAuditorView) {
    return (
      <div className="dep-evidence-page">
        <main className="dep-evidence-main">
          <div className="dep-evidence-banner dep-evidence-banner-error">
            Access denied.
          </div>
          <button type="button" className="dep-evidence-btn-secondary" onClick={() => navigate('/home')}>
            Back to Home
          </button>
        </main>
      </div>
    );
  }

  return (
    <Navbar activePage="sent-evidence">
        {/* Compact header */}
        <header className="dep-ev-compact-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <img src="/Logo.jpeg" alt="RRA" style={{ height: '44px', width: 'auto', cursor: 'pointer', flexShrink: 0 }} onClick={() => navigate('/home')} title="Home" />
            <div className="dep-ev-compact-header-title">
              <h1>Department evidence</h1>
              <p>Auditor view — {userRole}</p>
            </div>
          </div>
          <NotificationBell userEmail={userEmail} />
        </header>

      <main className="dep-evidence-main">
        {error && <div className="dep-evidence-banner dep-evidence-banner-error">{error}</div>}

        <section className="dep-evidence-intro">
          <h2>All department submissions</h2>
          <div className="dep-evidence-field" style={{ marginBottom: 0 }}>
            <label htmlFor="deptFilter">Filter by department</label>
            <select
              id="deptFilter"
              value={departmentFilter}
              onChange={(e) => setDepartmentFilter(e.target.value)}
              style={{ width: '100%' }}
            >
              <option value="">All departments</option>
              <option>Commissioner General Office (CG Office)</option>
              <option>Domestic Taxes Department (DTD)</option>
              <option>Customs Services Department (CSD)</option>
              <option>Finance Department (FIND)</option>
              <option>Information Technology &amp; Digital Transformation Department (ITDTD)</option>
              <option>Legal Services and Board Affairs Department (LSBAD)</option>
              <option>Strategy and Risk Analysis Department (SRAD)</option>
              <option>Internal audit and Integrity Department (IAID)</option>
              <option>Administration and Logistics Division (ALD)</option>
              <option>Human Resource (HR)</option>
              <option>Strategic Intelligence and Investigation Division (SIID)</option>
              <option>Taxpayer Service and Communication Division (TPS)</option>
              <option>Taxpayer Audit Division (TAD)</option>
              <option>Provincial and Decentralized Revenue Division (PDRD)</option>
              <option>Debt Management Division (DMD)</option>
              <option>Registration, filing and Payment Division (RFPD)</option>
              <option>Tax Control and Operational Support Division (TCOSD)</option>
              <option>Customs Operations Divisions (COD)</option>
              <option>Customs Operations Support Division (COSD)</option>
              <option>Single Project Implementation Unit (SPIU)</option>
              <option>Compliance Risk Analysis and Data Analytics Division (CRADAD)</option>
              <option>Planning, Research and Statistics Division (PRSD)</option>
              <option>Revenue Accounting Division (RAD)</option>
            </select>
          </div>
        </section>

        <section className="dep-evidence-intro" style={{ marginTop: '1rem' }}>
          {loading && <p className="dep-evidence-hint">Loading…</p>}
          {!loading && items.length === 0 && <p className="dep-evidence-hint">No evidence found.</p>}

          {!loading && items.length > 0 && (
            <ul className="dep-evidence-standalone-list">
              {items.map((ev) => (
                <li key={ev.id}>
                  <div className="dep-evidence-sent-header">
                    <strong>{ev.fileName || 'Text only (no file attachment)'}</strong>
                    {!ev.auditRecommendationId ? (
                      <span className="dep-evidence-status dep-evidence-status-pending">Pending — awaiting recommendation</span>
                    ) : (
                      <span className="dep-evidence-status dep-evidence-status-linked">
                        Linked to recommendation {ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`}
                      </span>
                    )}
                  </div>

                  <div className="dep-evidence-standalone-desc" style={{ marginTop: 0 }}>
                    <strong>Department:</strong> {ev.submitterDepartment || '—'}
                  </div>

                  {ev.uploadedAt && (
                    <span className="dep-evidence-hint">Submitted {new Date(ev.uploadedAt).toLocaleString()}</span>
                  )}

                  <div style={{ marginTop: '0.35rem' }}>
                    {ev.fileName && (
                      <>
                        <button
                          type="button"
                          className="dep-evidence-btn-secondary"
                          style={{ fontSize: '0.85rem', padding: '0.25rem 0.6rem' }}
                          onClick={() => evidenceService.openFile(ev.id)}
                        >
                          Open
                        </button>
                        <button
                          type="button"
                          className="dep-evidence-btn-secondary"
                          style={{ fontSize: '0.85rem', padding: '0.25rem 0.6rem', marginLeft: '0.5rem' }}
                          onClick={() => evidenceService.downloadFile(ev.id, ev.fileName)}
                        >
                          Download
                        </button>
                      </>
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

                    {!ev.auditRecommendationId && (
                      <button
                        type="button"
                        className="dep-evidence-btn-secondary"
                        style={{ fontSize: '0.85rem', padding: '0.25rem 0.6rem', marginLeft: '0.5rem' }}
                        onClick={() => navigate(`/audit-entry?standaloneEvidenceId=${ev.id}`)}
                      >
                        Create recommendation
                      </button>
                    )}

                    {ev.auditRecommendationId && (
                      <button
                        type="button"
                        className="dep-evidence-btn-secondary"
                        style={{ fontSize: '0.85rem', padding: '0.25rem 0.6rem', marginLeft: '0.5rem' }}
                        onClick={() => navigate(`/reports?highlight=${ev.auditRecommendationId}`)}
                      >
                        View recommendation
                      </button>
                    )}
                  </div>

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
{`Department: ${ev.submitterDepartment || '—'}
Submitted: ${ev.uploadedAt ? new Date(ev.uploadedAt).toLocaleString() : '—'}
File: ${ev.fileName || 'Text only'}
Status: ${ev.auditRecommendationId ? `Linked (${ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`})` : 'Pending'}
Submitted by: ${ev.uploadedBy || '—'}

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

export default AuditorSentEvidencePage;

