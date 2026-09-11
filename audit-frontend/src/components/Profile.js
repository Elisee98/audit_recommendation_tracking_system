import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { userManagementService } from '../services/api';
import Navbar from './Navbar';
import { getUserEmail, getUserRole } from '../utils/roleUtils';
import './Profile.css';

const Profile = () => {
  const navigate = useNavigate();
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const email = getUserEmail();
    if (!email) {
      navigate('/login', { replace: true });
      return;
    }
    let alive = true;
    (async () => {
      try {
        const data = await userManagementService.getUserByEmail(email);
        if (alive) setUser(data);
      } catch (e) {
        if (alive) setError(e.message || 'Could not load your profile.');
      } finally {
        if (alive) setLoading(false);
      }
    })();
    return () => { alive = false; };
  }, [navigate]);

  const role = (user && user.role) || getUserRole() || '';

  return (
    <Navbar activePage="profile">
      <div className="profile-page">
        <div className="profile-card">
          <div className="profile-header">
            <div className="profile-avatar">
              {((user && user.email) || getUserEmail() || 'U').charAt(0).toUpperCase()}
            </div>
            <h1 className="profile-title">My Profile</h1>
            <p className="profile-sub">{user ? user.email : getUserEmail()}</p>
          </div>

          {loading ? (
            <div className="loading-message">Loading profile…</div>
          ) : error ? (
            <div className="error-message">{error}</div>
          ) : user ? (
            <dl className="profile-rows">
              <div className="profile-row">
                <dt>Email</dt>
                <dd>{user.email || '—'}</dd>
              </div>
              <div className="profile-row">
                <dt>Role</dt>
                <dd>{(role || '').replace(/_/g, ' ')}</dd>
              </div>
              <div className="profile-row">
                <dt>Department / Unit</dt>
                <dd>{user.department || '—'}</dd>
              </div>
              <div className="profile-row">
                <dt>Phone</dt>
                <dd>{user.phone || '—'}</dd>
              </div>
              <div className="profile-row">
                <dt>User ID</dt>
                <dd>{user.userId || '—'}</dd>
              </div>
              <div className="profile-row">
                <dt>Member since</dt>
                <dd>
                  {user.createdAt
                    ? new Date(user.createdAt).toLocaleDateString()
                    : '—'}
                </dd>
              </div>
            </dl>
          ) : null}
        </div>
      </div>
    </Navbar>
  );
};

export default Profile;