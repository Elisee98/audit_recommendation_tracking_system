import React, { useState } from 'react';
import { authService } from '../services/api';
import './ForgotPassword.css';

const ForgotPassword = ({ onBack, onOtpReceived }) => {
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [step, setStep] = useState('email'); // 'email' | 'otp'
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const handleSendCode = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    setMessage('');

    try {
      await authService.forgotPassword(email);
      setMessage('If an account exists for this email, a verification code has been sent. It expires in 5 minutes.');
      setStep('otp');
    } catch (err) {
      setError(err.message || 'Failed to send verification code');
    } finally {
      setLoading(false);
    }
  };

  const handleVerify = async (e) => {
    e.preventDefault();
    setError('');
    if (otp.trim().length !== 6) {
      setError('Please enter the 6-digit verification code');
      return;
    }
    onOtpReceived(email.trim(), otp.trim());
  };

  return (
    <div className="forgot-password-container">
      <div className="forgot-password-form">
        <h2>Forgot Password</h2>
        {step === 'email' ? (
          <>
            <p>Enter your email address to receive a verification code</p>
            {error && <div className="error-message">{error}</div>}
            {message && <div className="success-message">{message}</div>}
            <form onSubmit={handleSendCode}>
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
                {loading ? 'Sending...' : 'Send Verification Code'}
              </button>
            </form>
          </>
        ) : (
          <>
            <p>Enter the 6-digit code sent to <strong>{email}</strong></p>
            {error && <div className="error-message">{error}</div>}
            {message && <div className="success-message">{message}</div>}
            <form onSubmit={handleVerify}>
              <div className="form-group">
                <input
                  type="text"
                  inputMode="numeric"
                  placeholder="••••••"
                  value={otp}
                  onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  maxLength={6}
                  required
                />
              </div>
              <button type="submit" disabled={loading}>
                Continue
              </button>
            </form>
            <button
              type="button"
              className="back-button"
              onClick={() => { setStep('email'); setOtp(''); setError(''); }}
            >
              Change email
            </button>
          </>
        )}

        <button className="back-button" onClick={onBack}>
          Back to Login
        </button>
      </div>
    </div>
  );
};

export default ForgotPassword;
