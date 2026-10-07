import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import Navbar from './Navbar';
import { userManagementService } from '../services/api';
import { getUserRole } from '../utils/roleUtils';
export default function IaDelegations() {
  const navigate = useNavigate(); const [users, setUsers] = useState([]); const [delegations, setDelegations] = useState([]);
  const [email, setEmail] = useState(''); const [validUntil, setValidUntil] = useState(''); const [error, setError] = useState('');
  const load = useCallback(async () => { try { const [u,d] = await Promise.all([userManagementService.getAllUsers(), userManagementService.getIaDelegations()]); setUsers(u || []); setDelegations(d || []); } catch(e) { setError(e.message || 'Could not load delegation data'); } }, []);
  useEffect(() => { if (getUserRole() !== 'DIRECTOR_IA') { navigate('/home', { replace: true }); return; } load(); }, [load, navigate]);
  const grant = async () => { try { await userManagementService.grantIaDelegation(email, validUntil ? `${validUntil}:00` : ''); setEmail(''); setValidUntil(''); setError(''); await load(); } catch(e) { setError(e.message || 'Could not grant authority'); } };
  const revoke = async id => { try { await userManagementService.revokeIaDelegation(id); await load(); } catch(e) { setError(e.message || 'Could not revoke authority'); } };
  const candidates = users.filter(u => ['INTERNAL_AUDITOR','QMS_AUDITOR'].includes(u.role) && !u.deleted);
  return <><Navbar/><main style={{maxWidth:900,margin:'2rem auto',padding:'1rem'}}><h1>IA Director Delegations</h1><p>Grant an auditor authority to dispatch IA/EA recommendations. This does not change their permanent role.</p>{error&&<p role="alert">{error}</p>}
    <label>Delegate<select value={email} onChange={e=>setEmail(e.target.value)} style={{display:'block',width:'100%',padding:10,margin:'8px 0'}}><option value="">Select auditor</option>{candidates.map(u=><option key={u.email} value={u.email}>{u.fullName||u.userId||u.email} — {u.email}</option>)}</select></label>
    <label>Valid until (optional)<input type="datetime-local" value={validUntil} onChange={e=>setValidUntil(e.target.value)} style={{display:'block',padding:10,margin:'8px 0 16px'}}/></label><button disabled={!email} onClick={grant}>Grant IA dispatch authority</button>
    <h2>Active delegations</h2>{delegations.map(d=><div key={d.id} style={{padding:'12px 0',borderBottom:'1px solid var(--color-border)'}}>{d.delegateEmail} · {d.authority} · granted by {d.grantedBy} at {d.grantedAt}{d.validUntil&&` · until ${d.validUntil}`} <button onClick={()=>revoke(d.id)}>Revoke</button></div>)}</main></>;
}
