import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import Navbar from './Navbar';
import { userManagementService } from '../services/api';
import { getUserRole } from '../utils/roleUtils';
import './IaDelegations.css';

export default function IaDelegations() {
  const navigate = useNavigate();
  const [users, setUsers] = useState([]);
  const [delegations, setDelegations] = useState([]);
  const [email, setEmail] = useState('');
  const [validUntil, setValidUntil] = useState('');
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      const [u, d] = await Promise.all([
        userManagementService.getAllUsers(),
        userManagementService.getIaDelegations(),
      ]);
      setUsers(u || []);
      setDelegations(d || []);
    } catch (e) {
      setError(e.message || 'Could not load delegation data');
    }
  }, []);

  useEffect(() => {
    if (getUserRole() !== 'DIRECTOR_IA') {
      navigate('/home', { replace: true });
      return;
    }
    load();
  }, [load, navigate]);

  const grant = async () => {
    try {
      await userManagementService.grantIaDelegation(email, validUntil ? `${validUntil}:00` : '');
      setEmail('');
      setValidUntil('');
      setError('');
      await load();
    } catch (e) {
      setError(e.message || 'Could not grant authority');
    }
  };

  const revoke = async (id) => {
    try {
      await userManagementService.revokeIaDelegation(id);
      await load();
    } catch (e) {
      setError(e.message || 'Could not revoke authority');
    }
  };

  const candidates = users.filter((u) =>
    ['INTERNAL_AUDITOR', 'QMS_AUDITOR'].includes(u.role) && !u.deleted
  );

  return (
    <Navbar activePage="ia-delegations">
      <main className="delegations-page">
        <div className="delegations-card">
          <header className="delegations-card-header">
            <div>
              <h1>IA Director Delegations</h1>
              <p>Grant an auditor authority to dispatch IA/EA recommendations. This does not change their permanent role.</p>
            </div>
            <div className="delegations-card-header-actions">
              <span className="delegations-status">{delegations.length} active</span>
            </div>
          </header>

          <div className="delegations-grant">
            <label>
              Delegate (auditor)
              <select
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="delegations-select"
              >
                <option value="">Select auditor</option>
                {candidates.map((u) => (
                  <option key={u.email} value={u.email}>
                    {u.fullName || u.userId || u.email} · {u.email}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Optional expiry date
              <input
                type="datetime-local"
                value={validUntil}
                onChange={(e) => setValidUntil(e.target.value)}
                className="delegations-input"
              />
            </label>
            <button
              className="delegations-btn-primary"
              disabled={!email}
              onClick={grant}
            >
              Grant IA dispatch authority
            </button>
            {error && <p className="delegations-error">{error}</p>}
          </div>

          <div className="delegations-section">
            <h2>Active delegations</h2>
            {delegations.length === 0 ? (
              <p className="delegations-empty">No active IA dispatch delegations.</p>
            ) : (
              <ul className="delegations-list">
                {delegations.map((d) => (
                  <li key={d.id} className="delegations-item">
                    <div className="delegations-item-main">
                      <span className="delegations-item-name">{d.delegateEmail}</span>
                      <span className="delegations-item-meta">
                        {d.authority} · granted by {d.grantedBy} at {d.grantedAt}
                      </span>
                    </div>
                    <div className="delegations-item-extra">
                      {d.validUntil ? (
                        <span className="delegations-item-expiry">
                          Expires {d.validUntil}
                        </span>
                      ) : (
                        <span className="delegations-item-nofx">No expiry</span>
                      )}
                      <button
                        className="delegations-btn-ghost"
                        onClick={() => revoke(d.id)}
                      >
                        Revoke
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      </main>
    </Navbar>
  );
}
