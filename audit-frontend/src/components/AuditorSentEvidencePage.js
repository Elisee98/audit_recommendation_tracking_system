import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { evidenceService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserRole, canUploadRecommendations, canSubmitDepartmentEvidence, getUserEmail } from '../utils/roleUtils';
import Navbar from './Navbar';

const STATUS_PENDING = 'Pending — awaiting recommendation';

const fmtDate = (s) => {
  if (!s) return '—';
  return new Date(s).toLocaleString('en-GB', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
};

const AuditorSentEvidencePage = () => {
  const navigate = useNavigate();
  const userRole = getUserRole();
  const userEmail = useMemo(() => getUserEmail() || localStorage.getItem('userEmail') || '', []);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [items, setItems] = useState([]);
  const [expandedId, setExpandedId] = useState(null);
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [search, setSearch] = useState('');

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

  const filtered = useMemo(() => {
    const q = search.toLowerCase();
    if (!q) return items;
    return items.filter((ev) =>
      (ev.fileName || '').toLowerCase().includes(q) ||
      (ev.submitterDepartment || '').toLowerCase().includes(q) ||
      (ev.uploadedBy || '').toLowerCase().includes(q) ||
      (ev.implementationActivities || '').toLowerCase().includes(q)
    );
  }, [items, search]);

  const pending = filtered.filter((ev) => !ev.auditRecommendationId);
  const linked  = filtered.filter((ev) =>  ev.auditRecommendationId);

  if (!isAuditorView) {
    return (
      <Navbar activePage="sent-evidence">
        <main style={{ padding: '2rem', textAlign: 'center', color: 'var(--color-text)' }}>
          Access denied.
          <br />
          <button style={{ marginTop: '1rem' }} onClick={() => navigate('/home')}>Back to Home</button>
        </main>
      </Navbar>
    );
  }

  const DEPTS = [
    'Commissioner General Office (CG Office)',
    'Domestic Taxes Department (DTD)',
    'Customs Services Department (CSD)',
    'Finance Department (FIND)',
    'Information Technology & Digital Transformation Department (ITDTD)',
    'Legal Services and Board Affairs Department (LSBAD)',
    'Strategy and Risk Analysis Department (SRAD)',
    'Internal audit and Integrity Department (IAID)',
    'Administration and Logistics Division (ALD)',
    'Human Resource (HR)',
    'Strategic Intelligence and Investigation Division (SIID)',
    'Taxpayer Service and Communication Division (TPS)',
    'Taxpayer Audit Division (TAD)',
    'Provincial and Decentralized Revenue Division (PDRD)',
    'Debt Management Division (DMD)',
    'Registration, filing and Payment Division (RFPD)',
    'Tax Control and Operational Support Division (TCOSD)',
    'Customs Operations Divisions (COD)',
    'Customs Operations Support Division (COSD)',
    'Single Project Implementation Unit (SPIU)',
    'Compliance Risk Analysis and Data Analytics Division (CRADAD)',
    'Planning, Research and Statistics Division (PRSD)',
    'Revenue Accounting Division (RAD)',
  ];

  return (
    <Navbar activePage="sent-evidence">
      <div style={{ maxWidth: 1200, margin: '0 auto', padding: '1.5rem 1.25rem' }}>

        {/* Page header */}
        <header style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '1.75rem', flexWrap: 'wrap', gap: '0.75rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <img src="/Logo.jpeg" alt="RRA" style={{ height: 44, width: 'auto', cursor: 'pointer', borderRadius: 6 }} onClick={() => navigate('/home')} title="Home" />
            <div>
              <h1 style={{ margin: 0, fontSize: '1.35rem', fontWeight: 700, color: 'var(--color-heading)' }}>Department Evidence</h1>
              <p style={{ margin: 0, fontSize: '0.85rem', color: 'var(--color-text-muted)' }}>Auditor review — all submissions</p>
            </div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <NotificationBell userEmail={userEmail} />
            <button onClick={() => navigate('/home')} style={{ padding: '0.45rem 1rem', borderRadius: 8, border: '1.5px solid var(--color-border)', background: 'var(--color-surface)', color: 'var(--color-text)', cursor: 'pointer', fontSize: '0.9rem' }}>
              ← Home
            </button>
          </div>
        </header>

        {error && (
          <div style={{ padding: '0.85rem 1rem', borderRadius: 8, background: 'var(--danger-bg)', color: 'var(--danger)', border: '1px solid var(--danger)', marginBottom: '1rem', fontSize: '0.9rem' }}>
            {error}
          </div>
        )}

        {/* Filters */}
        <div style={{ display: 'flex', gap: '0.75rem', marginBottom: '1.5rem', flexWrap: 'wrap' }}>
          <input
            type="text"
            placeholder="Search by file, department, person…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            style={{ flex: '1 1 220px', padding: '0.55rem 0.85rem', borderRadius: 8, border: '1.5px solid var(--color-border)', background: 'var(--color-surface)', color: 'var(--color-text)', fontSize: '0.9rem', outline: 'none' }}
          />
          <select
            value={departmentFilter}
            onChange={(e) => setDepartmentFilter(e.target.value)}
            style={{ flex: '1 1 260px', padding: '0.55rem 0.85rem', borderRadius: 8, border: '1.5px solid var(--color-border)', background: 'var(--color-surface)', color: 'var(--color-text)', fontSize: '0.9rem' }}
          >
            <option value="">All departments</option>
            {DEPTS.map((d) => <option key={d}>{d}</option>)}
          </select>
          <button onClick={load} disabled={loading} style={{ padding: '0.55rem 1.1rem', borderRadius: 8, border: '1.5px solid var(--color-primary)', background: 'var(--color-primary)', color: '#fff', fontWeight: 600, cursor: 'pointer', fontSize: '0.9rem', opacity: loading ? 0.6 : 1 }}>
            {loading ? 'Loading…' : 'Refresh'}
          </button>
        </div>

        {loading && (
          <div style={{ textAlign: 'center', padding: '3rem', color: 'var(--color-text-muted)' }}>Loading submissions…</div>
        )}

        {!loading && filtered.length === 0 && (
          <div style={{ textAlign: 'center', padding: '3rem', color: 'var(--color-text-muted)', fontSize: '0.95rem' }}>
            No evidence found{search || departmentFilter ? ' for the selected filters' : ''}.
          </div>
        )}

        {/* ── Pending submissions (not yet linked to a recommendation) ── */}
        {!loading && pending.length > 0 && (
          <EvidenceTable
            title={`Pending — awaiting recommendation (${pending.length})`}
            accentColor="var(--warning)"
            accentBg="var(--warning-bg)"
            items={pending}
            expandedId={expandedId}
            setExpandedId={setExpandedId}
            navigate={navigate}
          />
        )}

        {/* ── Linked submissions ── */}
        {!loading && linked.length > 0 && (
          <EvidenceTable
            title={`Linked to recommendations (${linked.length})`}
            accentColor="var(--color-primary)"
            accentBg="var(--color-primary-bg, #e3f0ff)"
            items={linked}
            expandedId={expandedId}
            setExpandedId={setExpandedId}
            navigate={navigate}
          />
        )}
      </div>
    </Navbar>
  );
};

const EvidenceTable = ({ title, accentColor, accentBg, items, expandedId, setExpandedId, navigate }) => (
  <section style={{ marginBottom: '2rem' }}>
    <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', marginBottom: '0.85rem' }}>
      <span style={{ display: 'inline-block', width: 4, height: 20, borderRadius: 2, background: accentColor }} />
      <h2 style={{ margin: 0, fontSize: '1rem', fontWeight: 700, color: 'var(--color-heading)' }}>{title}</h2>
    </div>

    <div style={{ borderRadius: 12, border: '1.5px solid var(--color-border)', overflow: 'hidden', background: 'var(--color-surface)' }}>
      <div className="table-scrollbar-safe" style={{ overflowX: 'auto' }}>
        <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.88rem' }}>
          <thead>
            <tr style={{ background: 'var(--color-surface-alt)' }}>
              {['Department', 'File / Type', 'Submitted by', 'Date', 'Status', 'Actions'].map((h) => (
                <th key={h} style={{ padding: '0.7rem 1rem', textAlign: 'left', fontWeight: 600, color: 'var(--color-text-muted)', whiteSpace: 'nowrap', borderBottom: '1.5px solid var(--color-border)' }}>
                  {h}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {items.map((ev, idx) => {
              const isOpen = expandedId === ev.id;
              return (
                <React.Fragment key={ev.id}>
                  <tr style={{ borderBottom: '1px solid var(--color-border)', background: idx % 2 === 0 ? 'transparent' : 'var(--color-surface-alt)' }}>
                    <td style={{ padding: '0.75rem 1rem', color: 'var(--color-text)', fontWeight: 500 }}>
                      {ev.submitterDepartment || '—'}
                    </td>
                    <td style={{ padding: '0.75rem 1rem', color: 'var(--color-text)' }}>
                      {ev.fileName
                        ? <span style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                            <FileIcon />
                            <span style={{ maxWidth: 180, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={ev.fileName}>{ev.fileName}</span>
                          </span>
                        : <span style={{ color: 'var(--color-text-muted)', fontStyle: 'italic' }}>Text only</span>}
                    </td>
                    <td style={{ padding: '0.75rem 1rem', color: 'var(--color-text)' }}>
                      {ev.uploadedBy || '—'}
                    </td>
                    <td style={{ padding: '0.75rem 1rem', color: 'var(--color-text-muted)', whiteSpace: 'nowrap' }}>
                      {fmtDate(ev.uploadedAt)}
                    </td>
                    <td style={{ padding: '0.75rem 1rem' }}>
                      {ev.auditRecommendationId
                        ? <span style={{ display: 'inline-block', padding: '0.2rem 0.6rem', borderRadius: 20, fontSize: '0.78rem', fontWeight: 700, background: accentBg, color: accentColor, border: `1px solid ${accentColor}` }}>
                            Linked — {ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`}
                          </span>
                        : <span style={{ display: 'inline-block', padding: '0.2rem 0.6rem', borderRadius: 20, fontSize: '0.78rem', fontWeight: 700, background: 'var(--warning-bg)', color: 'var(--warning)', border: '1px solid var(--warning-border)' }}>
                            Pending
                          </span>}
                    </td>
                    <td style={{ padding: '0.6rem 1rem', whiteSpace: 'nowrap' }}>
                      <div style={{ display: 'flex', gap: '0.35rem', alignItems: 'center' }}>
                        {ev.fileName && <ActionBtn onClick={() => evidenceService.openFile(ev.id)} title="Open file">Open</ActionBtn>}
                        {ev.fileName && <ActionBtn onClick={() => evidenceService.downloadFile(ev.id, ev.fileName)} title="Download file">↓</ActionBtn>}
                        <ActionBtn onClick={() => setExpandedId(isOpen ? null : ev.id)} title="Show/hide details">
                          {isOpen ? '▲' : '▼'}
                        </ActionBtn>
                        {!ev.auditRecommendationId && (
                          <ActionBtn primary onClick={() => navigate(`/audit-entry?standaloneEvidenceId=${ev.id}`)} title="Create recommendation">
                            + Rec
                          </ActionBtn>
                        )}
                        {ev.auditRecommendationId && (
                          <ActionBtn onClick={() => navigate(`/reports?highlight=${ev.auditRecommendationId}`)} title="View linked recommendation">
                            → Rec
                          </ActionBtn>
                        )}
                      </div>
                    </td>
                  </tr>

                  {isOpen && (
                    <tr style={{ background: 'var(--color-surface-alt)' }}>
                      <td colSpan={6} style={{ padding: '1rem 1.25rem', borderBottom: '1px solid var(--color-border)' }}>
                        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: '0.75rem 2rem' }}>
                          <DetailField label="Submitted by" value={ev.uploadedBy} />
                          <DetailField label="Date" value={fmtDate(ev.uploadedAt)} />
                          <DetailField label="Department" value={ev.submitterDepartment} />
                          <DetailField label="File" value={ev.fileName || 'Text only (no attachment)'} />
                          <DetailField label="Status" value={ev.auditRecommendationId ? `Linked (${ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`})` : 'Pending'} />
                        </div>
                        {ev.implementationActivities && <DetailField label="Activities" value={ev.implementationActivities} block />}
                        {ev.personCarriedOut && <DetailField label="Person carried out" value={ev.personCarriedOut} block />}
                        {ev.description && <DetailField label="Description" value={ev.description} block />}
                        {ev.comment && <DetailField label="Comment" value={ev.comment} block />}
                      </td>
                    </tr>
                  )}
                </React.Fragment>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  </section>
);

const ActionBtn = ({ children, onClick, primary }) => (
  <button
    type="button"
    onClick={onClick}
    style={{
      padding: '0.3rem 0.65rem',
      borderRadius: 6,
      border: primary ? '1.5px solid var(--color-primary)' : '1.5px solid var(--color-border)',
      background: primary ? 'var(--color-primary)' : 'transparent',
      color: primary ? '#fff' : 'var(--color-text)',
      fontSize: '0.8rem',
      fontWeight: 600,
      cursor: 'pointer',
      whiteSpace: 'nowrap',
    }}
  >
    {children}
  </button>
);

const DetailField = ({ label, value, block }) => (
  <div style={block ? { marginTop: '0.75rem' } : {}}>
    <span style={{ fontSize: '0.78rem', fontWeight: 700, color: 'var(--color-text-muted)', textTransform: 'uppercase', letterSpacing: '0.04em' }}>{label}</span>
    <p style={{ margin: '0.2rem 0 0', color: 'var(--color-text)', fontSize: '0.88rem', whiteSpace: 'pre-wrap', lineHeight: 1.5 }}>{value || '—'}</p>
  </div>
);

const FileIcon = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" style={{ flexShrink: 0, color: 'var(--color-primary)' }}>
    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/>
  </svg>
);

export default AuditorSentEvidencePage;
