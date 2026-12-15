import React, { useCallback, useEffect, useMemo, useState } from 'react';
import Navbar from './Navbar';
import { ALL_DEPARTMENTS } from '../utils/departments';
import { userManagementService } from '../services/api';
import './DepartmentAuditorAssignments.css';

/**
 * Admin management of department → responsible auditor assignments.
 *
 * Assignments are department-level by design: the unit on a recommendation only
 * drives Unit Director visibility, and some departments have a single
 * department-wide focal person with no unit.
 *
 * The overview reads every assignment in one request rather than fanning out
 * per department.
 */
const DepartmentAuditorAssignments = () => {
  const [department, setDepartment] = useState(ALL_DEPARTMENTS[0] || '');
  const [auditors, setAuditors] = useState([]);
  const [assignments, setAssignments] = useState([]);
  const [selected, setSelected] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [search, setSearch] = useState('');

  const refresh = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [options, all] = await Promise.all([
        userManagementService.getAuditors(),
        userManagementService.getAllResponsibleAuditorAssignments(),
      ]);
      setAuditors(options || []);
      setAssignments(all || []);
    } catch (e) {
      setError(e.message || 'Could not load auditor assignments');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { refresh(); }, [refresh]);

  const current = useMemo(
    () => assignments.filter(a => a.department === department),
    [assignments, department],
  );
  const assignedEmails = useMemo(
    () => new Set(current.map(a => (a.auditorEmail || '').toLowerCase())),
    [current],
  );
  const available = useMemo(
    () => auditors.filter(a => !a.deleted && !assignedEmails.has((a.email || '').toLowerCase())),
    [auditors, assignedEmails],
  );

  const grouped = useMemo(() => {
    const term = search.trim().toLowerCase();
    const byDepartment = new Map();
    assignments.forEach(a => {
      if (term && !`${a.department} ${a.auditorName || ''} ${a.auditorEmail}`.toLowerCase().includes(term)) return;
      if (!byDepartment.has(a.department)) byDepartment.set(a.department, []);
      byDepartment.get(a.department).push(a);
    });
    return [...byDepartment.entries()].sort((a, b) => a[0].localeCompare(b[0]));
  }, [assignments, search]);

  const add = async () => {
    if (!selected || !department) return;
    setSaving(true);
    setError('');
    setNotice('');
    try {
      await userManagementService.assignDepartmentAuditor(department, selected);
      setSelected('');
      setNotice(`${department} now has an additional responsible auditor.`);
      await refresh();
    } catch (e) {
      setError(e.message || 'Could not assign auditor');
    } finally {
      setSaving(false);
    }
  };

  const remove = async (email) => {
    setSaving(true);
    setError('');
    setNotice('');
    try {
      await userManagementService.removeDepartmentAuditor(department, email);
      setNotice(`${email} is no longer responsible for ${department}.`);
      await refresh();
    } catch (e) {
      setError(e.message || 'Could not remove auditor');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Navbar activePage="department-auditors">
      <main className="draa-page">
        <header className="draa-header">
          <h1>Department Responsible Auditors</h1>
          <p>
            Responsible auditors receive an FYI when a recommendation is dispatched to their department, and an
            action-required notification when that department submits its evidence.
          </p>
        </header>

        {error && <div className="draa-alert error" role="alert">{error}</div>}
        {notice && <div className="draa-alert ok" role="status">{notice}</div>}

        <section className="draa-card">
          <h2>Assign a responsible auditor</h2>
          <div className="draa-grid">
            <label className="draa-field">
              <span>Department</span>
              <select value={department} onChange={e => setDepartment(e.target.value)}>
                {ALL_DEPARTMENTS.map(d => <option key={d} value={d}>{d}</option>)}
              </select>
            </label>
            <label className="draa-field">
              <span>Auditor</span>
              <select value={selected} onChange={e => setSelected(e.target.value)} disabled={!available.length}>
                <option value="">
                  {available.length ? 'Select an active auditor' : 'No auditors available to assign'}
                </option>
                {available.map(a => (
                  <option key={a.email} value={a.email}>{a.fullName || a.userId || a.email} — {a.email}</option>
                ))}
              </select>
            </label>
            <button className="draa-btn" onClick={add} disabled={!selected || saving || loading}>
              {saving ? 'Saving…' : 'Assign'}
            </button>
          </div>

          <div className="draa-current">
            <h3>Currently responsible for {department}</h3>
            {current.length === 0 ? (
              <p className="draa-muted">
                {loading ? 'Loading…' : 'No responsible auditor assigned. Evidence submitted by this department cannot be routed for validation.'}
              </p>
            ) : (
              <ul className="draa-chips">
                {current.map(a => (
                  <li key={a.auditorEmail} className="draa-chip">
                    <span className="draa-chip-name">{a.auditorName || a.auditorEmail}</span>
                    <span className="draa-chip-email">{a.auditorEmail}</span>
                    <button
                      type="button"
                      onClick={() => remove(a.auditorEmail)}
                      disabled={saving}
                      aria-label={`Remove ${a.auditorEmail} from ${department}`}
                    >
                      ✕
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>

        <section className="draa-card">
          <div className="draa-card-head">
            <h2>All assignments</h2>
            <input
              className="draa-search"
              type="search"
              placeholder="Filter by department, name or email…"
              value={search}
              onChange={e => setSearch(e.target.value)}
            />
          </div>

          {loading ? (
            <p className="draa-muted">Loading assignments…</p>
          ) : grouped.length === 0 ? (
            <p className="draa-muted">
              {assignments.length === 0
                ? 'No department has a responsible auditor yet.'
                : 'No assignment matches your filter.'}
            </p>
          ) : (
            <div className="draa-table-wrap">
              <table className="draa-table">
                <thead>
                  <tr>
                    <th>Department</th>
                    <th>Responsible auditor</th>
                    <th>Assigned by</th>
                    <th>Assigned</th>
                  </tr>
                </thead>
                <tbody>
                  {grouped.map(([dept, rows]) => rows.map((a, i) => (
                    <tr key={`${dept}-${a.auditorEmail}`}>
                      {i === 0 && (
                        <td rowSpan={rows.length} className="draa-dept">{dept}</td>
                      )}
                      <td>
                        <span className="draa-name">{a.auditorName || '—'}</span>
                        <span className="draa-email">{a.auditorEmail}</span>
                      </td>
                      <td>{a.assignedBy || '—'}</td>
                      <td>{a.assignedAt ? new Date(a.assignedAt).toLocaleDateString() : '—'}</td>
                    </tr>
                  )))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </Navbar>
  );
};

export default DepartmentAuditorAssignments;
