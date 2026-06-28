import React, { useState } from 'react';
import { authService } from '../services/api';
import './ForgotPassword.css';

const ForgotPassword = ({ onBack, onTempPasswordReceived }) => {
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    setMessage('');

    try {
      const response = await authService.forgotPassword(email);
      setMessage('Temporary password sent to your email. Please check your inbox.');
    } catch (err) {
      setError(err.message || 'Failed to send temporary password');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="forgot-password-container">
      <div className="forgot-password-form">
        <h2>Forgot Password</h2>
        <p>Enter your email address to receive a temporary password</p>
        
        {error && <div className="error-message">{error}</div>}
        {message && <div className="success-message">{message}</div>}
        
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <input
              type="email"
              placeholder="Email Address"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </div>
          
          <button type="submit" disabled={loading}>
            {loading ? 'Sending...' : 'Send Temporary Password'}
          </button>
        </form>
        
        <button className="back-button" onClick={onBack}>
          Back to Login
        </button>
      </div>
    </div>
  );
};

export default ForgotPassword;