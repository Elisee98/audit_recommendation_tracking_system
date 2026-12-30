import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { evidenceService, auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserDepartment, getUserRole, getUserEmail } from '../utils/roleUtils';
import Navbar from './Navbar';
import ActionMenu from './ActionMenu';
import { actionIcons } from './actionIcons';

const fmtDate = (s) => {
  if (!s) return '—';
  return new Date(s).toLocaleString('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  });
};

const DepartmentSentEvidencePage = () => {
  const navigate   = useNavigate();
  const userDepartment = getUserDepartment() || '';
  const userRole   = getUserRole();
  const userEmail  = useMemo(() => getUserEmail() || localStorage.getItem('userEmail') || '', []);

  const [loading, setLoading]     = useState(true);
  const [error, setError]         = useState('');
  const [items, setItems]         = useState([]);
  const [recStatusMap, setRecStatusMap] = useState({});
  const [expandedId, setExpandedId]   = useState(null);
  const [search, setSearch]       = useState('');

  useEffect(() => {
    if (!userDepartment) { setLoading(false); return; }
    let cancelled = false;
    (async () => {
      try {
        setLoading(true); setError('');
        const [list, allRecs] = await Promise.all([
          evidenceService.getMyDepartmentEvidenceAll(),
          auditRecommendationService.getAllRecommendations().catch(() => []),
        ]);
        if (!cancelled) {
          setItems(Array.isArray(list) ? list : []);
          const map = {};
          (allRecs || []).forEach((r) => { if (r.id) map[r.id] = { status: r.workflowStatus, returnComment: r.auditorReturnComment }; });
          setRecStatusMap(map);
        }
      } catch (e) {
        if (!cancelled) setError(e?.message || 'Failed to load sent evidence');
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => { cancelled = true; };
  }, [userDepartment]);

  const filtered = useMemo(() => {
    const q = search.toLowerCase();
    if (!q) return items;
    return items.filter((ev) =>
      (ev.fileName || '').toLowerCase().includes(q) ||
      (ev.implementationActivities || '').toLowerCase().includes(q) ||
      (ev.description || '').toLowerCase().includes(q)
    );
  }, [items, search]);

  const pending  = filtered.filter((ev) => !ev.auditRecommendationId);
  const linked   = filtered.filter((ev) =>  ev.auditRecommendationId);

  return (
    <Navbar activePage="department-sent">
      <div style={{ maxWidth: 1100, margin: '0 auto', padding: '1.5rem 1.25rem' }}>

        {/* Page header */}
        <header style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '1.75rem', flexWrap: 'wrap', gap: '0.75rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <img src="/Logo.jpeg" alt="RRA" style={{ height: 44, width: 'auto', cursor: 'pointer', borderRadius: 6 }} onClick={() => navigate('/home')} title="Home" />
            <div>
              <h1 style={{ margin: 0, fontSize: '1.35rem', fontWeight: 700, color: 'var(--color-heading)' }}>Sent Evidence</h1>
              <p style={{ margin: 0, fontSize: '0.85rem', color: 'var(--color-text-muted)' }}>
                {userDepartment || 'Your department'} — submissions to the audit team
              </p>
            </div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <NotificationBell userEmail={userEmail} />
            <button
              onClick={() => navigate('/department/evidence')}
              style={{ padding: '0.45rem 1rem', borderRadius: 8, border: '1.5px solid var(--color-primary)', background: 'var(--color-primary)', color: '#fff', cursor: 'pointer', fontSize: '0.9rem', fontWeight: 600 }}
            >
              + Submit New
            </button>
            <button
              onClick={() => navigate('/home')}
              style={{ padding: '0.45rem 1rem', borderRadius: 8, border: '1.5px solid var(--color-border)', background: 'var(--color-surface)', color: 'var(--color-text)', cursor: 'pointer', fontSize: '0.9rem' }}
            >
              ← Home
            </button>
          </div>
        </header>

        {!userDepartment && (
          <div style={{ padding: '0.85rem 1rem', borderRadius: 8, background: 'var(--danger-bg)', color: 'var(--danger)', border: '1px solid var(--danger)', marginBottom: '1rem' }}>
            Your account has no department assigned. Contact an administrator.
          </div>
        )}
        {error && (
          <div style={{ padding: '0.85rem 1rem', borderRadius: 8, background: 'var(--danger-bg)', color: 'var(--danger)', border: '1px solid var(--danger)', marginBottom: '1rem' }}>
            {error}
          </div>
        )}

        {/* Search */}
        <div style={{ marginBottom: '1.5rem' }}>
          <input
            type="text"
            placeholder="Search by file name, activities, description…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            style={{ width: '100%', padding: '0.55rem 0.85rem', borderRadius: 8, border: '1.5px solid var(--color-border)', background: 'var(--color-surface)', color: 'var(--color-text)', fontSize: '0.9rem', outline: 'none', boxSizing: 'border-box' }}
          />
        </div>

        {loading && (
          <div style={{ textAlign: 'center', padding: '3rem', color: 'var(--color-text-muted)' }}>Loading…</div>
        )}

        {!loading && filtered.length === 0 && (
          <div style={{ textAlign: 'center', padding: '3rem', color: 'var(--color-text-muted)', fontSize: '0.95rem' }}>
            {items.length === 0 ? 'No submissions yet. Use "Submit New" to send your first evidence.' : 'No submissions match your search.'}
          </div>
        )}

        {/* Pending */}
        {!loading && pending.length > 0 && (
          <DeptEvidenceTable
            title={`Pending — awaiting recommendation (${pending.length})`}
            accentColor="var(--warning)"
            accentBg="var(--warning-bg)"
            items={pending}
            recStatusMap={recStatusMap}
            expandedId={expandedId}
            setExpandedId={setExpandedId}
            navigate={navigate}
          />
        )}

        {/* Linked */}
        {!loading && linked.length > 0 && (
          <DeptEvidenceTable
            title={`Linked to recommendations (${linked.length})`}
            accentColor="var(--color-primary)"
            accentBg="var(--color-primary-bg, #e3f0ff)"
            items={linked}
            recStatusMap={recStatusMap}
            expandedId={expandedId}
            setExpandedId={setExpandedId}
            navigate={navigate}
          />
        )}
      </div>
    </Navbar>
  );
};

const DeptEvidenceTable = ({ title, accentColor, accentBg, items, recStatusMap, expandedId, setExpandedId, navigate }) => (
  <section style={{ marginBottom: '2rem' }}>
    <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', marginBottom: '0.85rem' }}>
      <span style={{ display: 'inline-block', width: 4, height: 20, borderRadius: 2, background: accentColor }} />
      <h2 style={{ margin: 0, fontSize: '1rem', fontWeight: 700, color: 'var(--color-heading)' }}>{title}</h2>
    </div>
    <div style={{ borderRadius: 14, border: '1px solid var(--color-border)', overflow: 'hidden', background: 'var(--color-surface)' }}>
      <div className="table-scrollbar-safe" style={{ overflowX: 'auto' }}>
        <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.875rem' }}>
          <thead>
            <tr style={{ background: 'var(--color-surface-alt)' }}>
              {['File / Attachment', 'Date Submitted', 'Status', 'Actions'].map((h) => (
                <th key={h} style={{ padding: '0.625rem 1rem', textAlign: 'left', fontWeight: 600, fontSize: '0.6875rem', textTransform: 'uppercase', letterSpacing: '0.06em', color: 'var(--color-text-secondary)', whiteSpace: 'nowrap', borderBottom: '1px solid var(--color-border-strong, #cbd5e1)' }}>
                  {h}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {items.map((ev, idx) => {
              const isOpen = expandedId === ev.id;
              const recInfo = recStatusMap[ev.auditRecommendationId] || {};
              const isReturned = recInfo.status === 'RETURNED_BY_AUDITOR' || recInfo.status === 'RETURNED_TO_FOCAL_PERSON';
              const returnComment = recInfo.returnComment;

              let statusBadge;
              if (!ev.auditRecommendationId) {
                statusBadge = <span style={{ display: 'inline-block', padding: '0.2rem 0.6rem', borderRadius: 20, fontSize: '0.78rem', fontWeight: 700, background: 'var(--warning-bg)', color: 'var(--warning)', border: '1px solid var(--warning-border)' }}>Pending</span>;
              } else if (isReturned) {
                statusBadge = <span style={{ display: 'inline-block', padding: '0.2rem 0.6rem', borderRadius: 20, fontSize: '0.78rem', fontWeight: 700, background: 'var(--danger-bg)', color: 'var(--danger)', border: '1px solid var(--danger)' }}>Returned — revise &amp; resubmit</span>;
              } else {
                statusBadge = <span style={{ display: 'inline-block', padding: '0.2rem 0.6rem', borderRadius: 20, fontSize: '0.78rem', fontWeight: 700, background: accentBg, color: accentColor, border: `1px solid ${accentColor}` }}>Linked — {ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`}</span>;
              }

              return (
                <React.Fragment key={ev.id}>
                  <tr style={{ borderBottom: '1px solid var(--color-border)' }}>
                    <td style={{ padding: '0.625rem 1rem', color: 'var(--color-text)', fontSize: '0.8125rem' }}>
                      {ev.fileName
                        ? <span style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                            <FileIcon />
                            <span style={{ maxWidth: 240, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={ev.fileName}>{ev.fileName}</span>
                          </span>
                        : <span style={{ color: 'var(--color-text-muted)', fontStyle: 'italic' }}>Text only (no attachment)</span>}
                    </td>
                    <td style={{ padding: '0.625rem 1rem', color: 'var(--color-text-muted)', whiteSpace: 'nowrap', fontSize: '0.8125rem' }}>
                      {fmtDate(ev.uploadedAt)}
                    </td>
                    <td style={{ padding: '0.625rem 1rem', fontSize: '0.8125rem' }}>{statusBadge}</td>
                    <td style={{ padding: '0.625rem 1rem', whiteSpace: 'nowrap', fontSize: '0.8125rem' }}>
                      <div style={{ display: 'flex', justifyContent: 'center' }}>
                        <ActionMenu actions={(() => {
                          const acts = [];
                          if (ev.fileName) {
                            acts.push({ key: 'open', label: 'Open file', icon: actionIcons.openFile, onClick: () => evidenceService.openFile(ev.id) });
                            acts.push({ key: 'download', label: 'Download', icon: actionIcons.download, onClick: () => evidenceService.downloadFile(ev.id, ev.fileName) });
                          }
                          acts.push({ key: 'details', label: isOpen ? 'Hide details' : 'Show details', icon: isOpen ? actionIcons.hideDetails : actionIcons.showDetails, onClick: () => setExpandedId(isOpen ? null : ev.id) });
                          acts.push({ key: 'edit', label: 'Edit', icon: actionIcons.edit, divider: true, onClick: () => navigate(`/department/evidence?edit=${ev.id}`) });
                          if (ev.auditRecommendationId) {
                            acts.push({ key: 'linked', label: 'View in Reports', icon: actionIcons.openRec, onClick: () => navigate(`/reports?highlight=${ev.auditRecommendationId}`) });
                          }
                          return acts;
                        })()} />
                      </div>
                    </td>
                  </tr>

                  {isOpen && (
                    <tr style={{ background: 'var(--color-surface-alt)' }}>
                      <td colSpan={4} style={{ padding: '1rem 1.25rem', borderBottom: '1px solid var(--color-border)' }}>
                        {isReturned && returnComment && (
                          <div style={{ marginBottom: '1rem', padding: '0.75rem 1rem', borderRadius: 8, background: 'var(--danger-bg)', border: '1.5px solid var(--danger)', borderLeft: '4px solid var(--danger)' }}>
                            <div style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--danger)', textTransform: 'uppercase', letterSpacing: '0.04em', marginBottom: '0.3rem' }}>Reason for return (from auditor)</div>
                            <p style={{ margin: 0, color: 'var(--color-text)', fontSize: '0.9rem', whiteSpace: 'pre-wrap', lineHeight: 1.5 }}>{returnComment}</p>
                          </div>
                        )}
                        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))', gap: '0.75rem 2rem' }}>
                          <DetailField label="File" value={ev.fileName || 'Text only'} />
                          <DetailField label="Submitted" value={fmtDate(ev.uploadedAt)} />
                          <DetailField label="Status" value={ev.auditRecommendationId ? `Linked (${ev.linkedRecommendationNumber || `#${ev.auditRecommendationId}`})` : 'Pending'} />
                        </div>
                        {ev.implementationActivities && <DetailField label="Implementation Activities" value={ev.implementationActivities} block />}
                        {ev.personCarriedOut && <DetailField label="Person Carried Out" value={ev.personCarriedOut} block />}
                        {ev.description && <DetailField label="Description" value={ev.description} block />}
                        {ev.comment && <DetailField label="Your Notes" value={ev.comment} block />}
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

const Btn = ({ children, onClick, title, primary }) => (
  <button
    type="button"
    onClick={onClick}
    title={title}
    style={{
      padding: '0.28rem 0.6rem',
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
    <span style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--color-text-muted)', textTransform: 'uppercase', letterSpacing: '0.04em' }}>{label}</span>
    <p style={{ margin: '0.2rem 0 0', color: 'var(--color-text)', fontSize: '0.88rem', whiteSpace: 'pre-wrap', lineHeight: 1.5 }}>{value || '—'}</p>
  </div>
);

const FileIcon = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" style={{ flexShrink: 0, color: 'var(--color-primary)' }}>
    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/>
  </svg>
);

export default DepartmentSentEvidencePage;
