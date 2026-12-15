import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import '../App.css';
import { authService } from '../services/api';
import { userFacingMessage } from '../utils/userFacingMessage';
import { ALL_DEPARTMENTS, getSubUnitsForDepartment, getDivisionsForDepartment, departmentHasDivisions, INTERNAL_AUDIT_DEPARTMENT } from '../utils/departments';
import ForgotPassword from './ForgotPassword';
import PasswordReset from './PasswordReset';
import Toast, { useToast } from './Toast';
import RedirectAlert, { showRedirectAlert } from './RedirectAlert';

const IconUser = () => (
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <path
      fill="currentColor"
      d="M12 12a5 5 0 1 0-5-5 5 5 0 0 0 5 5Zm0 2c-4.42 0-8 2-8 4.5A1.5 1.5 0 0 0 5.5 20h13a1.5 1.5 0 0 0 1.5-1.5C20 16 16.42 14 12 14Z"
    />
  </svg>
);

const IconMail = () => (
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <path
      fill="currentColor"
      d="M4 6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2Zm0 2 8 5 8-5v-.01L12 13 4 8Z"
    />
  </svg>
);

const IconPhone = () => (
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <path
      fill="currentColor"
      d="M16.6 14.2a1.33 1.33 0 0 0-1.88 0l-.6.6a14.75 14.75 0 0 1-5.9-5.9l.6-.6a1.33 1.33 0 0 0 0-1.88l-2-2a1.33 1.33 0 0 0-1.88 0L3.2 4.1a2.83 2.83 0 0 0-.36 3C4.54 12.52 8.49 16.47 12.9 18.16a2.83 2.83 0 0 0 3-.36l1.68-1.68a1.33 1.33 0 0 0 0-1.88Z"
    />
  </svg>
);

const IconLock = () => (
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <path
      fill="currentColor"
      d="M17 8h-1V6a4 4 0 0 0-8 0v2H7a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-8a2 2 0 0 0-2-2Zm-8-2a3 3 0 0 1 6 0v2H9Zm8 12H7v-8h10Z"
    />
  </svg>
);

const IconBuilding = () => (
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <path
      fill="currentColor"
      d="M12 2L2 7v10c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V7l-10-5z"
    />
  </svg>
);

const IconEye = () => (
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <path fill="currentColor" d="M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5C21.27 7.61 17 4.5 12 4.5ZM12 17a5 5 0 1 1 0-10 5 5 0 0 1 0 10Zm0-8a3 3 0 1 0 0 6 3 3 0 0 0 0-6Z" />
  </svg>
);

const IconEyeOff = () => (
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <path fill="currentColor" d="M12 7a5 5 0 0 1 5 5c0 .64-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75C21.27 7.11 17 4 12 4c-1.27 0-2.49.2-3.64.57l2.17 2.17C11.12 6.63 11.55 7 12 7ZM2 4.27l2.28 2.28.46.46A11.8 11.8 0 0 0 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27ZM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65a3 3 0 0 0 3 3c.22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53a5 5 0 0 1-5-5c0-.79.2-1.53.53-2.2Zm4.31-.78 3.15 3.15.02-.16a3 3 0 0 0-3-3l-.17.01Z" />
  </svg>
);

function Login() {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();
  const [mode, setMode] = useState('login'); // 'signup' | 'login' | 'otp' | 'forgot' | 'reset'
  const [resetEmail, setResetEmail] = useState('');
  const [pendingEmail, setPendingEmail] = useState('');
  const [pendingCredentials, setPendingCredentials] = useState(null);
  const [otpCode, setOtpCode] = useState('');
  const [formData, setFormData] = useState({
    fullName: '',
    userId: '',
    email: '',
    phone: '',
    password: '',
    department: '',
    division: '',
    subUnit: '',
    requestedRole: '',
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [userIdError, setUserIdError] = useState('');
  const [emailError, setEmailError] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [confirmPassword, setConfirmPassword] = useState('');
  const [confirmPasswordError, setConfirmPasswordError] = useState('');

  // Alphanumeric + underscore + hyphen, per qms-user-management UserID_Validator spec
  const USER_ID_PATTERN = /^[a-zA-Z0-9_-]+$/;
  const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  const PASSWORD_PATTERN = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/;

  const departments = ALL_DEPARTMENTS;

  const isSignup = mode === 'signup';
  const isOtp    = mode === 'otp';
  const isForgot = mode === 'forgot';
  const isReset  = mode === 'reset';
  const title      = isSignup ? 'Start your signup here' : 'Login to your account';
  const hint       = isSignup ? 'Submit your details for approval by the appropriate audit lead.' : 'Please enter your credentials';
  const buttonText = isSignup ? 'Submit' : 'Login';

  const AUDIT_DEPT = INTERNAL_AUDIT_DEPARTMENT;

  const handleInputChange = (e) => {
    const { name, value } = e.target;
    const normalizedValue = name === 'userId' && isSignup ? value.replace(/\D/g, '') : value;
    setFormData((prev) => {
      const updated = { ...prev, [name]: normalizedValue };
      // Reset role, division and subUnit whenever department changes so the selection stays valid
      if (name === 'department') {
        updated.requestedRole = '';
        updated.division = '';
        updated.subUnit = '';
      }
      // Reset subUnit when division changes
      if (name === 'division') {
        updated.subUnit = '';
      }
      return updated;
    });
    setError('');
    setSuccess('');
    if (name === 'userId') {
      if (normalizedValue && !USER_ID_PATTERN.test(normalizedValue)) {
        setUserIdError('User ID can only contain letters, digits, underscores (_), and hyphens (-)');
      } else {
        setUserIdError('');
      }
    }
    if (name === 'email' && isSignup) {
      if (value && !EMAIL_PATTERN.test(value)) {
        setEmailError('Please enter a valid email address');
      } else {
        setEmailError('');
      }
    }
    if (name === 'password' && isSignup) {
      if (value && !PASSWORD_PATTERN.test(value)) {
        setConfirmPasswordError('Password must be 8+ characters with an uppercase letter, a lowercase letter, and a number');
      } else if (!value || PASSWORD_PATTERN.test(value)) {
        setConfirmPasswordError('');
      }
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    setLoading(true);

    try {
      let response;
      if (isOtp) {
        // OTP verification step
        response = await authService.verifyOtp(pendingEmail, otpCode);
      } else if (isSignup) {
        // Validate department for signup
        if (!formData.department) {
          setError('Please select your department');
          setLoading(false);
          return;
        }

        // Validate password confirmation
        if (formData.password !== confirmPassword) {
          setConfirmPasswordError('Passwords do not match');
          setLoading(false);
          return;
        }

        response = await authService.signup({
          fullName: formData.fullName.trim(),
          userId: formData.userId,
          email: formData.email,
          phone: formData.phone,
          password: formData.password,
          department: formData.department,
          division: formData.division || null,
          subUnit: formData.subUnit || null,
          requestedRole: formData.requestedRole || null,
        });

        // All signups now go through pending approval
        if (response.message && response.message.includes('Awaiting approval')) {
          setSuccess('Your signup request has been submitted and is pending approval.');
          setFormData({ fullName: '', userId: '', email: '', phone: '', password: '', department: '', division: '', subUnit: '', requestedRole: '' });
          setConfirmPassword('');
          setConfirmPasswordError('');
          setLoading(false);
          return;
        }

      } else {
        const email = (formData.email || '').trim();
        const password = (formData.password || '').trim();

        // Trim credentials — trailing spaces make valid logins fail
        if (formData.email !== email || formData.password !== password) {
          setFormData((prev) => ({ ...prev, email, password }));
        }

        response = await authService.login({ email, password });

        // Credentials verified — OTP sent, switch to OTP screen
        if (response.message === 'OTP_SENT') {
          setPendingEmail(response.email);
          setPendingCredentials({ email, password });
          setMode('otp');
          setOtpCode('');
          setError('');
          setLoading(false);
          return;
        }
      }

      // Store user information in localStorage
      if (response.token) {
        localStorage.setItem('jwtToken', response.token);
        localStorage.setItem('sessionLastActivity', String(Date.now()));
      }
      if (response.email) {
        localStorage.setItem('userEmail', response.email);
      }
      if (response.role) {
        localStorage.setItem('userRole', response.role);
      }
      if (response.department) {
        localStorage.setItem('userDepartment', response.department);
      }
      if (response.division) {
        localStorage.setItem('userDivision', response.division);
      } else {
        localStorage.removeItem('userDivision');
      }
      if (response.subUnit) {
        localStorage.setItem('userSubUnit', response.subUnit);
      } else {
        localStorage.removeItem('userSubUnit');
      }
      if (response.userId) {
        localStorage.setItem('userId', response.userId);
      }
      if (typeof response.signupApprovalDelegated === 'boolean') {
        localStorage.setItem('signupApprovalDelegated', String(response.signupApprovalDelegated));
      } else {
        localStorage.removeItem('signupApprovalDelegated');
      }

      // Check if user has temporary password
      if (response.isTempPassword) {
        setResetEmail(response.email);
        setMode('reset');
        return;
      }

      // Clear form
      setFormData({
        fullName: '',
        userId: '',
        email: '',
        phone: '',
        password: '',
        department: '',
        division: '',
        subUnit: '',
        requestedRole: '',
      });
      setConfirmPassword('');
      setConfirmPasswordError('');

      // Success path — trigger the professional alert, redirect after the 2s countdown.
      // Runs ONLY after a successful server response (failures throw into the catch above).
      showRedirectAlert('/home', {
        userLabel: localStorage.getItem('userEmail') || '',
        durationMs: 500,
        onRedirect: (url) => navigate(url),
      });
    } catch (err) {
      // Strip technical suffixes ("[INVALID_CREDENTIALS] (HTTP 401)") — users
      // see only the plain message ("Invalid email or password").
      setError(userFacingMessage(err.message));
    } finally {
      setLoading(false);
    }
  };

  const handleResendOtp = async () => {
    if (!pendingCredentials) return;
    setLoading(true);
    setError('');
    try {
      await authService.resendOtp(pendingCredentials);
      setOtpCode('');
      showToast({ type: 'success', message: 'New code sent to your email.' });
    } catch (err) {
      setError(userFacingMessage(err.message, 'Failed to resend code. Please go back and log in again.'));
    } finally {
      setLoading(false);
    }
  };

  if (isOtp) {
    return (
      <div className="page">
        <Toast toasts={toasts} remove={removeToast} />
        <RedirectAlert />
        <div className="card">
          <img className="logo otp-logo" src="/Logo.jpeg" alt="RRA logo" />
          <h2 className="title">Check your email</h2>
          <div className="meta otp-meta">
            <span className="hint">A 6-digit code was sent to <strong>{pendingEmail}</strong></span>
            <span style={{ fontSize: '12px', color: 'var(--color-text-muted)' }}>Expires in 5 min</span>
          </div>

          {error && <div className="alert alert-error">{error}</div>}
          {success && <div className="alert alert-success">{success}</div>}

          <form className="form" onSubmit={handleSubmit}>
            <input
              className="otp-input"
              type="text"
              inputMode="numeric"
              placeholder="••••••"
              value={otpCode}
              onChange={e => { setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 6)); setError(''); }}
              maxLength={6}
              required
              disabled={loading}
              autoFocus
            />
            <button
              type="submit"
              className="submit-btn"
              disabled={loading || otpCode.length !== 6}
            >
              {loading ? 'Verifying…' : 'Verify code'}
            </button>
          </form>

          <div className="switch-row" style={{ marginTop: '12px' }}>
            <span>Didn't receive the code?</span>
            <button type="button" className="switch-btn" disabled={loading} onClick={handleResendOtp}>
              Resend
            </button>
          </div>
          <div className="switch-row" style={{ marginTop: '4px' }}>
            <button
              type="button"
              className="text-link"
              onClick={() => { setMode('login'); setOtpCode(''); setError(''); }}
            >
              ← Back to login
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (isForgot) {
    return (
      <ForgotPassword
        onBack={() => setMode('login')} 
        onTempPasswordReceived={(email, tempPassword) => {
          setResetEmail(email);
          showToast({ type: 'info', message: 'Temporary password sent', subMessage: `Your temporary password is: ${tempPassword} — use it to log in and reset your password.` });
          setMode('login');
        }}
      />
    );
  }

  if (isReset) {
    return (
      <PasswordReset 
        email={resetEmail}
        onBack={() => setMode('login')}
        onSuccess={() => {
          showToast({ type: 'success', message: 'Password reset successfully!', subMessage: 'You can now log in with your new password.' });
          setMode('login');
        }}
      />
    );
  }

  return (
    <div className="page">
      <Toast toasts={toasts} remove={removeToast} />
      <RedirectAlert />
      <div className="card">
        <img className="logo" src="/Logo.jpeg" alt="RRA logo" />
        <h2 className="title">{title}</h2>
        <div className="meta">
          <span className="hint">{hint}</span>
        </div>

        {error && (
          <div className="alert alert-error">
            {error}
          </div>
        )}
        {success && (
          <div className="alert alert-success">
            {success}
          </div>
        )}

        <form className="form" onSubmit={handleSubmit}>
          {isSignup && (
            <label className="field">
              <span className="icon"><IconUser /></span>
              <input
                type="text"
                name="fullName"
                placeholder="Full name*"
                value={formData.fullName}
                onChange={handleInputChange}
                required
                maxLength={120}
                disabled={loading}
              />
            </label>
          )}

          {isSignup && (
            <div>
              <label className="field">
                <span className="icon"><IconUser /></span>
                <input
                  type="text"
                  name="userId"
                  placeholder="User ID* (letters, digits, _ or -)"
                  value={formData.userId}
                  onChange={handleInputChange}
                  required
                  inputMode="numeric"
                  minLength={3}
                  maxLength={50}
                  disabled={loading}
                />
              </label>
              {userIdError && (
                <div style={{ color: '#dc2626', fontSize: '0.75rem', marginTop: '4px', marginBottom: '8px', paddingLeft: '4px' }}>
                  {userIdError}
                </div>
              )}
            </div>
          )}

          <div>
            <label className="field">
              <span className="icon">
                <IconMail />
              </span>
              <input
                type="text"
                name="email"
                placeholder={isSignup ? "Email*" : "Email or User ID*"}
                value={formData.email}
                onChange={handleInputChange}
                required
                disabled={loading}
              />
            </label>
            {emailError && isSignup && (
              <div style={{ color: '#dc2626', fontSize: '0.75rem', marginTop: '4px', marginBottom: '8px', paddingLeft: '4px' }}>
                {emailError}
              </div>
            )}
          </div>

          {isSignup && (
            <label className="field">
              <span className="icon">
                <IconPhone />
              </span>
              <input
                type="tel"
                name="phone"
                placeholder="Phone Number* (e.g. 0783000000)"
                value={formData.phone}
                onChange={handleInputChange}
                required
                disabled={loading}
                pattern="^07\d{8}$"
              />
            </label>
          )}

          {isSignup && (
            <label className="field">
              <span className="icon">
                <IconBuilding />
              </span>
              <select
                name="department"
                value={formData.department}
                onChange={handleInputChange}
                required
                disabled={loading}
                className="form-select"
              >
                <option value="">Select Your Department*</option>
                {departments.map((dept) => (
                  <option key={dept} value={dept}>
                    {dept}
                  </option>
                ))}
              </select>
            </label>
          )}

          {isSignup && formData.department !== '' && departmentHasDivisions(formData.department) && (
            <label className="field">
              <span className="icon">
                <IconBuilding />
              </span>
              <select
                name="division"
                value={formData.division}
                onChange={handleInputChange}
                disabled={loading}
                className="form-select"
              >
                <option value="">Select Your Division (Optional)</option>
                {getDivisionsForDepartment(formData.department).map((div) => (
                  <option key={div} value={div}>
                    {div}
                  </option>
                ))}
              </select>
            </label>
          )}

          {isSignup && formData.department === AUDIT_DEPT && getSubUnitsForDepartment(formData.department).length > 0 && (
            <label className="field">
              <span className="icon">
                <IconBuilding />
              </span>
              <select
                name="subUnit"
                value={formData.subUnit}
                onChange={handleInputChange}
                disabled={loading}
                className="form-select"
              >
                <option value="">Select Your Unit (Optional)</option>
                {getSubUnitsForDepartment(formData.department).map((sub) => (
                  <option key={sub} value={sub}>
                    {sub}
                  </option>
                ))}
              </select>
            </label>
          )}

          {isSignup && (
            <label className="field">
              <span className="icon"><IconBuilding /></span>
              <select
                name="requestedRole"
                value={formData.requestedRole}
                onChange={handleInputChange}
                disabled={loading}
                required={formData.department === AUDIT_DEPT}
                className="form-select"
              >
                {formData.department === AUDIT_DEPT ? (
                  <>
                    <option value="">Select your audit role*</option>
                    <option value="QMS_AUDITOR">QMS Auditor</option>
                    <option value="INTERNAL_AUDITOR">Internal Auditor</option>
                  </>
                ) : (
                  <option value="">Departmental Staff</option>
                )}
              </select>
            </label>
          )}

          <label className="field">
            <span className="icon">
              <IconLock />
            </span>
            <input
              type={showPassword ? 'text' : 'password'}
              name="password"
              placeholder="Password*"
              value={formData.password}
              onChange={handleInputChange}
              required
              disabled={loading}
              minLength={6}
              style={{ paddingRight: '42px' }}
            />
            <button
              type="button"
              className="eye-btn"
              tabIndex={-1}
              onClick={() => setShowPassword(v => !v)}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
            >
              {showPassword ? <IconEyeOff /> : <IconEye />}
            </button>
          </label>

          {isSignup && (
            <div>
              <label className="field">
                <span className="icon">
                  <IconLock />
                </span>
                <input
                  type={showConfirmPassword ? 'text' : 'password'}
                  name="confirmPassword"
                  placeholder="Confirm Password*"
                  value={confirmPassword}
                  onChange={e => {
                    setConfirmPassword(e.target.value);
                    setConfirmPasswordError(e.target.value && formData.password && e.target.value !== formData.password ? 'Passwords do not match' : '');
                  }}
                  required
                  disabled={loading}
                  style={{ paddingRight: '42px' }}
                />
                <button
                  type="button"
                  className="eye-btn"
                  tabIndex={-1}
                  onClick={() => setShowConfirmPassword(v => !v)}
                  aria-label={showConfirmPassword ? 'Hide password' : 'Show password'}
                >
                  {showConfirmPassword ? <IconEyeOff /> : <IconEye />}
                </button>
              </label>
              {confirmPasswordError && (
                <div style={{ color: '#dc2626', fontSize: '0.75rem', marginTop: '4px', paddingLeft: '4px' }}>
                  {confirmPasswordError}
                </div>
              )}
            </div>
          )}

          {!isSignup && !isForgot && !isReset && (
            <div className="helper-row">
              <button 
                type="button" 
                className="text-link"
                onClick={() => setMode('forgot')}
              >
                Forgot password?
              </button>
            </div>
          )}

          <button type="submit" className="submit-btn" disabled={loading || !!userIdError || !!emailError || !!confirmPasswordError}>
            {loading ? (
              <>
                <span className="submit-btn__icon submit-btn__spinner" aria-hidden="true">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round">
                    <path d="M21 12a9 9 0 1 1-6.219-8.56" />
                  </svg>
                </span>
                <span className="submit-btn__label">Processing…</span>
              </>
            ) : (
              <>
                <span className="submit-btn__icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M5 12h14" />
                    <path d="m12 5 7 7-7 7" />
                  </svg>
                </span>
                <span className="submit-btn__label">{buttonText}</span>
              </>
            )}
          </button>
        </form>

      </div>
    </div>
  );
}

export default Login;

