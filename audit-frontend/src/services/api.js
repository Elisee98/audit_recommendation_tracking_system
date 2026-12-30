import { buildMatrixParams } from '../utils/summaryMatrix';

export const API_BASE_URL = process.env.REACT_APP_API_BASE_URL || '/api';

// ── Auth helpers ────────────────────────────────────────────────

const getAuthHeader = () => {
  const token = localStorage.getItem('jwtToken');
  return token ? { Authorization: `Bearer ${token}` } : {};
};

const getHeaders = (includeContentType = true) => {
  const headers = { ...getAuthHeader() };
  // Identity hints for department-scoped backend rules (dashboard stats,
  // exports). Server-side these are never trusted blindly: JwtAuthFilter
  // overrides them with the verified JWT values, and ReportController
  // prefers the JWT department claim over anything sent here.
  const department = localStorage.getItem('userDepartment');
  const role = localStorage.getItem('userRole');
  if (department) headers['X-User-Department'] = department;
  if (role) headers['X-User-Role'] = role;
  if (includeContentType) headers['Content-Type'] = 'application/json';
  return headers;
};

// ── Centralized fetch helper ────────────────────────────────────

/**
 * Shared request executor. Every API call flows through here so error
 * handling, header construction and response parsing are consistent.
 *
 * @param {string}  endpoint   – path segment appended to API_BASE_URL (e.g. '/auth/login')
 * @param {object}  options
 * @param {string}  options.method   – HTTP verb (default GET)
 * @param {object}  options.body     – plain object (auto-serialised) or FormData
 * @param {boolean} options.sendJson – false to omit Content-Type (binary GETs)
 * @param {boolean} options.rawBody  – true to pass body as-is (already stringified)
 * @param {boolean} options.okThrows – if false, returns null on non-ok instead of throwing (for void endpoints)
 * @param {string}  options.fallbackMsg – default error message
 */
const apiRequest = async (endpoint, {
  method = 'GET',
  body,
  sendJson = true,
  rawBody = false,
  okThrows = true,
  fallbackMsg = 'Request failed',
} = {}) => {
  const headers = sendJson ? getHeaders(true) : getHeaders(false);
  const init = { method, headers };

  if (body !== undefined) {
    init.body = rawBody ? body : JSON.stringify(body);
  }

  const response = await fetch(`${API_BASE_URL}${endpoint}`, init);

  if (!response.ok) {
    if (!okThrows) return null;
    const errorMessage = await extractErrorMessage(response, fallbackMsg);
    throw new Error(errorMessage);
  }

  // Some endpoints return 200 with no body (PUT/POST voids)
  const contentType = response.headers.get('content-type');
  if (contentType && contentType.includes('application/json')) {
    return response.json();
  }
  const text = await response.text();
  if (!text) return null;
  return JSON.parse(text);
};

/**
 * For FormData uploads – skips the JSON Content-Type header.
 * Attaches the caller's department (when known) so the evidence service can
 * notify only the responsible auditors for that department.
 */
const apiUpload = async (endpoint, formData, { method = 'POST', fallbackMsg = 'Upload failed' } = {}) => {
  const headers = getAuthHeader();
  const department = localStorage.getItem('userDepartment');
  if (department) headers['X-User-Department'] = department;
  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    method,
    headers,
    body: formData,
  });

  if (!response.ok) {
    const errorMessage = await extractErrorMessage(response, fallbackMsg);
    throw new Error(errorMessage);
  }

  return response.json();
};

// ── Internal utilities ──────────────────────────────────────────

const extractErrorMessage = async (response, fallback) => {
  try {
    const text = await response.text();
    if (!text || !text.trim()) return `${fallback} (HTTP ${response.status})`;
    const json = JSON.parse(text);
    const detail = json.message || fallback;
    const code = json.errorCode ? ` [${json.errorCode}]` : '';
    return `${detail}${code} (HTTP ${response.status})`;
  } catch {
    return `${fallback} (HTTP ${response.status})`;
  }
};

const sanitizeFilename = (name) => name.replaceAll(/[^a-zA-Z0-9]/g, '_');

const downloadBlob = (blob, response, fallbackFilename) => {
  if (!blob || blob.size === 0) {
    throw new Error('Export returned an empty file. Please try again.');
  }
  const blobUrl = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = blobUrl;
  anchor.download = extractFilename(response, fallbackFilename);
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  URL.revokeObjectURL(blobUrl);
};

const extractFilename = (response, fallback) => {
  const cd = response.headers.get('Content-Disposition');
  if (!cd) return fallback;

  const utf8Match = cd.match(/filename\*=UTF-8''([^;\s]+)/i);
  if (utf8Match) {
    try { return decodeURIComponent(utf8Match[1]); } catch { return utf8Match[1]; }
  }

  const plainMatch = cd.match(/filename="?([^";\n]+)"?/i);
  return plainMatch ? plainMatch[1].trim() : fallback;
};

const buildExportParams = (department, opts = {}) => {
  const params = new URLSearchParams();
  if (department) params.append('department', department);
  if (opts.auditScope && opts.auditScope !== 'ALL') params.append('auditScope', opts.auditScope);
  params.append('sortBy', opts.sortBy || 'CREATED');
  params.append('sortDir', opts.sortDir || 'DESC');
  if (opts.dateFrom) params.append('dateFrom', opts.dateFrom);
  if (opts.dateTo) params.append('dateTo', opts.dateTo);
  return params;
};

const buildExportUrl = (basePath, department, opts) => {
  const params = buildExportParams(department, opts);
  const qs = params.toString();
  return `${API_BASE_URL}${basePath}${qs ? `?${qs}` : ''}`;
};

const fetchAndDownload = async (url, fallbackFilename, errorMessage) => {
  const response = await fetch(url, { method: 'GET', headers: getHeaders(false) });
  if (!response.ok) {
    const msg = await extractErrorMessage(response, errorMessage);
    throw new Error(msg);
  }
  const blob = await response.blob();
  downloadBlob(blob, response, fallbackFilename);
};

// ═════════════════════════════════════════════════════════════════
//  Service modules
// ═════════════════════════════════════════════════════════════════

export const authService = {
  login: (credentials) => apiRequest('/auth/login', { method: 'POST', body: credentials, fallbackMsg: 'Login failed' }),
  signup: (payload) => apiRequest('/auth/signup', { method: 'POST', body: payload, fallbackMsg: 'Signup failed' }),
  forgotPassword: (email) => apiRequest('/auth/forgot-password', { method: 'POST', body: { email }, fallbackMsg: 'Failed to send temporary password' }),
  verifyOtp: (email, otp) => apiRequest('/auth/verify-otp', { method: 'POST', body: { email, otp }, fallbackMsg: 'OTP verification failed' }),
  resendOtp: (credentials) => apiRequest('/auth/resend-otp', { method: 'POST', body: credentials, fallbackMsg: 'Failed to resend OTP' }),
  resetPassword: (email, newPassword, confirmPassword) =>
    apiRequest(`/auth/reset-password?email=${encodeURIComponent(email)}`, {
      method: 'POST', body: { newPassword, confirmPassword }, fallbackMsg: 'Failed to reset password',
    }),
  getOtpPreference: () => apiRequest('/auth/otp-preference', { fallbackMsg: 'Failed to load OTP preference' }),
  setOtpPreference: (enabled) =>
    apiRequest('/auth/otp-preference', { method: 'PATCH', body: { otpEnabled: enabled }, fallbackMsg: 'Failed to update OTP preference' }),
};

export const dashboardService = {
  getDashboardStats: (department = null) => {
    const qs = department ? `?department=${encodeURIComponent(department)}` : '';
    return apiRequest(`/dashboard/stats${qs}`, { sendJson: false, fallbackMsg: 'Failed to fetch dashboard stats' });
  },
};

export const auditRecommendationService = {
  createRecommendation: (data) =>
    apiRequest('/audit-recommendations', { method: 'POST', body: data, fallbackMsg: 'Failed to create audit recommendation' }),

  createBulkRecommendations: (data) =>
    apiRequest('/audit-recommendations/bulk', { method: 'POST', body: data, fallbackMsg: 'Failed to create bulk audit recommendations' }),

  updateRecommendation: (id, data) =>
    apiRequest(`/audit-recommendations/${id}`, { method: 'PUT', body: data, fallbackMsg: 'Failed to update audit recommendation' }),

  getRecommendation: (id) =>
    apiRequest(`/audit-recommendations/${id}`, { fallbackMsg: 'Failed to fetch audit recommendation' }),

  /** Alias – kept for backward compatibility with callers using getRecommendationById. */
  getRecommendationById: (id) =>
    apiRequest(`/audit-recommendations/${id}`, { fallbackMsg: 'Failed to fetch audit recommendation' }),

  getAllRecommendations: () =>
    apiRequest('/audit-recommendations', { fallbackMsg: 'Failed to fetch audit recommendations' }),

  updateWorkflowStatus: (id, data) =>
    apiRequest(`/audit-recommendations/${id}/workflow`, { method: 'PUT', body: data, fallbackMsg: 'Failed to update workflow status' }),

  dispatchToDepartment: (id, data) =>
    apiRequest(`/audit-recommendations/${id}/dispatch`, { method: 'POST', body: data, fallbackMsg: 'Failed to dispatch recommendation' }),

  dispatchIaReview: (id, data) =>
    apiRequest(`/audit-recommendations/${id}/dispatch-ia-review`, { method: 'POST', body: data, fallbackMsg: 'Failed to dispatch via Internal Audit review' }),

  reassignRecommendation: (id, targetDepartment, reason = '', subUnit = null) =>
    apiRequest(`/audit-recommendations/${id}/reassign`, {
      method: 'POST', body: { targetDepartment, reason, subUnit }, fallbackMsg: 'Failed to reassign recommendation',
    }),

  getChangeLogs: (id) =>
    apiRequest(`/audit-recommendations/${id}/change-logs`, { fallbackMsg: 'Failed to fetch change logs' }),

  updateDeadline: (recommendationId, deadline, reason = '') =>
    apiRequest(`/audit-recommendations/${recommendationId}/deadline`, {
      method: 'PUT', body: { deadline, reason }, fallbackMsg: 'Failed to update deadline',
    }),
};

export const summaryMatrixService = {
  getMatrix: (dateFrom = '', dateTo = '') => {
    const params = buildMatrixParams(dateFrom, dateTo);
    const qs = params.toString() ? `?${params.toString()}` : '';
    return apiRequest(`/reports/summary-matrix${qs}`, {
      sendJson: false, fallbackMsg: 'Failed to load Summary Matrix',
    });
  },

  async exportToExcel(dateFrom = '', dateTo = '') {
    const params = buildMatrixParams(dateFrom, dateTo);
    const qs = params.toString() ? `?${params.toString()}` : '';
    const response = await fetch(`${API_BASE_URL}/reports/summary-matrix/export/xlsx${qs}`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const msg = await extractErrorMessage(response, 'Failed to export Summary Matrix');
      throw new Error(msg);
    }
    const blob = await response.blob();
    const from = params.get('dateFrom') || '';
    const to = params.get('dateTo') || '';
    const range = from || to ? `_${from || 'start'}_to_${to || 'now'}` : '_all_periods';
    downloadBlob(blob, response, `ARTS_Summary_Matrix${range}.xlsx`);
  },
};

// ── Report exports ──────────────────────────────────────────────

export const reportExportService = {
  exportToExcel(department = null, opts = {}) {
    const scope = opts.auditScope && opts.auditScope !== 'ALL' ? `_${opts.auditScope.toLowerCase()}` : '';
    const fallback = `RRA_ARTS_${department ? sanitizeFilename(department) : 'all'}${scope}_${new Date().toISOString().slice(0, 10)}.xlsx`;
    return fetchAndDownload(buildExportUrl('/reports/export/excel', department, opts), fallback, 'Failed to export to Excel');
  },

  exportToPDF(department = null, opts = {}) {
    const scope = opts.auditScope && opts.auditScope !== 'ALL' ? `_${opts.auditScope.toLowerCase()}` : '';
    const fallback = `RRA_ARTS_${department ? sanitizeFilename(department) : 'all'}${scope}_${new Date().toISOString().slice(0, 10)}.pdf`;
    return fetchAndDownload(buildExportUrl('/reports/export/pdf', department, opts), fallback, 'Failed to export to PDF');
  },
};

// ── Notifications ───────────────────────────────────────────────

export const notificationService = {
  /** Full history (read + unread), newest first. */
  getNotifications: (email) =>
    apiRequest(`/notifications/${encodeURIComponent(email)}`, { fallbackMsg: 'Failed to fetch notifications' }),

  /** Back-compat alias for the history view. */
  getAllNotifications: (email) =>
    apiRequest(`/notifications/${encodeURIComponent(email)}`, { fallbackMsg: 'Failed to fetch notification history' }),

  getUnreadNotifications: (email) =>
    apiRequest(`/notifications/${encodeURIComponent(email)}/unread`, { fallbackMsg: 'Failed to fetch unread notifications' }),

  getUnreadCount: (email) =>
    apiRequest(`/notifications/${encodeURIComponent(email)}/unread-count`, { fallbackMsg: 'Failed to fetch unread count' }),

  markAsRead: (id) =>
    apiRequest(`/notifications/${id}/read`, { method: 'PUT', sendJson: false, fallbackMsg: 'Failed to mark notification as read' }),

  markAllAsRead: (email) =>
    apiRequest(`/notifications/${encodeURIComponent(email)}/read-all`, { method: 'PUT', sendJson: false, fallbackMsg: 'Failed to mark all notifications as read' }),
};

// ── Evidence ────────────────────────────────────────────────────

export const evidenceService = {
  uploadStandaloneDepartmentEvidence(file, implementationActivities, personCarriedOut, description, comment, track) {
    const formData = new FormData();
    if (file) formData.append('file', file);
    formData.append('implementationActivities', implementationActivities);
    formData.append('personCarriedOut', personCarriedOut);
    formData.append('description', description || '');
    if (comment) formData.append('comment', comment);
    if (track) formData.append('track', track);
    return apiUpload('/evidence/department/upload', formData, { fallbackMsg: 'Failed to submit evidence' });
  },

  updateStandaloneDepartmentEvidence(id, file, implementationActivities, personCarriedOut, description, comment) {
    const formData = new FormData();
    if (file) formData.append('file', file);
    formData.append('implementationActivities', implementationActivities ?? '');
    formData.append('personCarriedOut', personCarriedOut ?? '');
    formData.append('description', description || '');
    if (comment !== undefined && comment !== null) formData.append('comment', comment);
    return apiUpload(`/evidence/standalone/${id}`, formData, { method: 'PUT', fallbackMsg: 'Failed to update evidence' });
  },

  getMyStandaloneEvidence: () =>
    apiRequest('/evidence/standalone/my', { sendJson: false, fallbackMsg: 'Failed to load your evidence' }),

  getMyDepartmentEvidenceAll: () =>
    apiRequest('/evidence/standalone/my-all', { sendJson: false, fallbackMsg: 'Failed to load your evidence' }),

  getStandaloneEvidenceById: (id) =>
    apiRequest(`/evidence/standalone/${id}`, { sendJson: false, fallbackMsg: 'Failed to load evidence' }),

  getPendingStandaloneEvidence: (department) => {
    const qs = department ? `?department=${encodeURIComponent(department)}` : '';
    return apiRequest(`/evidence/standalone/pending${qs}`, { sendJson: false, fallbackMsg: 'Failed to load pending evidence' });
  },

  getAllDepartmentEvidenceForAuditors: (department) => {
    const qs = department ? `?department=${encodeURIComponent(department)}` : '';
    return apiRequest(`/evidence/standalone/all${qs}`, { sendJson: false, fallbackMsg: 'Failed to load evidence' });
  },

  uploadEvidence(recommendationId, file, description) {
    const formData = new FormData();
    formData.append('file', file);
    if (description) formData.append('description', description);
    return apiUpload(`/evidence/${recommendationId}/upload`, formData, { fallbackMsg: 'Failed to upload evidence' });
  },

  /**
   * Multi-file evidence upload against one recommendation. Lets the focal person
   * attach several files in a single submission. Each file is stored as its own
   * evidence row server-side; oversized/empty files come back under `rejected`.
   * Resolves to { uploaded: [...], rejected: [{ fileName, reason }] }.
   */
  uploadEvidenceMultiple(recommendationId, files, description) {
    const formData = new FormData();
    (Array.isArray(files) ? files : []).forEach((f) => formData.append('files', f));
    if (description) formData.append('description', description);
    return apiUpload(`/evidence/${recommendationId}/upload-multiple`, formData, { fallbackMsg: 'Failed to upload evidence' });
  },

  getEvidence: (recommendationId) =>
    apiRequest(`/evidence/${recommendationId}`, { sendJson: false, fallbackMsg: 'Failed to fetch evidence' }),

  getSupportingFiles: (recommendationId) =>
    apiRequest(`/supporting-files/recommendation/${recommendationId}`, { sendJson: false, fallbackMsg: 'Failed to fetch attachments' }),

  async openSupportingFile(id, fileName) {
    try {
      const response = await fetch(`${API_BASE_URL}/supporting-files/${id}/download`, {
        method: 'GET',
        headers: getAuthHeader(),
      });
      if (!response.ok) throw new Error('Failed to fetch file');
      const blob = await response.blob();
      const blobUrl = URL.createObjectURL(new Blob([blob], { type: blob.type || this.mimeForFile(fileName) }));
      window.open(blobUrl, '_blank');
      setTimeout(() => URL.revokeObjectURL(blobUrl), 120000);
    } catch {
      window.open(`${API_BASE_URL}/supporting-files/${id}/download`, '_blank', 'noopener,noreferrer');
    }
  },

  async downloadSupportingFile(id, fileName) {
    try {
      const response = await fetch(`${API_BASE_URL}/supporting-files/${id}/download`, {
        method: 'GET',
        headers: getAuthHeader(),
      });
      if (!response.ok) throw new Error('Download failed');
      const blob = await response.blob();
      const blobUrl = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = blobUrl;
      anchor.download = fileName || 'attachment';
      document.body.appendChild(anchor);
      anchor.click();
      document.body.removeChild(anchor);
      setTimeout(() => URL.revokeObjectURL(blobUrl), 5000);
    } catch {
      window.open(`${API_BASE_URL}/supporting-files/${id}/download`, '_blank', 'noopener,noreferrer');
    }
  },

  deleteEvidence: (id) =>
    apiRequest(`/evidence/${id}`, { method: 'DELETE', fallbackMsg: 'Failed to delete evidence' }),

  getDownloadUrl: (id) => `${API_BASE_URL}/evidence/${id}/download`,

  /** Best-effort MIME type for a file name — lets browsers preview it inline in a tab. */
  mimeForFile(fileName) {
    if (!fileName) return 'application/octet-stream';
    const ext = fileName.split('.').pop().toLowerCase();
    const map = {
      pdf: 'application/pdf',
      png: 'image/png',
      jpg: 'image/jpeg',
      jpeg: 'image/jpeg',
      gif: 'image/gif',
      svg: 'image/svg+xml',
      webp: 'image/webp',
      bmp: 'image/bmp',
      ico: 'image/x-icon',
      txt: 'text/plain',
      log: 'text/plain',
      md: 'text/plain',
      csv: 'text/csv',
      html: 'text/html',
      htm: 'text/html',
      xml: 'text/xml',
      doc: 'application/msword',
      dot: 'application/msword',
      docx: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
      xls: 'application/vnd.ms-excel',
      xlsx: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      ppt: 'application/vnd.ms-powerpoint',
      pptx: 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
      rtf: 'application/rtf',
      zip: 'application/zip',
      '7z': 'application/x-7z-compressed',
      gz: 'application/gzip',
    };
    return map[ext] || 'application/octet-stream';
  },

  /**
   * Open an evidence file for viewing. The blob is re-typed from the file name so
   * the browser can render it inline (PDFs, images, plain text) in a new tab
   * instead of always treating it as a download. Non-viewable types still
   * fall back to the browser's native download behaviour.
   */
  async openFile(evidenceId, fileName) {
    try {
      const response = await fetch(`${API_BASE_URL}/evidence/${evidenceId}/download`, {
        method: 'GET',
        headers: getAuthHeader(),
      });
      if (!response.ok) throw new Error('Failed to fetch file');
      const blob = await response.blob();
      const mime = blob.type || this.mimeForFile(fileName);
      const viewable = new Blob([blob], { type: mime });
      const blobUrl = URL.createObjectURL(viewable);
      window.open(blobUrl, '_blank');
      setTimeout(() => URL.revokeObjectURL(blobUrl), 120000);
    } catch {
      if (fileName) {
        await this.downloadFile(evidenceId, fileName);
      }
    }
  },

  async downloadFile(evidenceId, fileName) {
    try {
      const response = await fetch(`${API_BASE_URL}/evidence/${evidenceId}/download`, {
        method: 'GET',
        headers: getAuthHeader(),
      });
      if (!response.ok) throw new Error('Download failed');
      const blob = await response.blob();
      const blobUrl = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = blobUrl;
      anchor.download = fileName || 'attachment';
      document.body.appendChild(anchor);
      anchor.click();
      document.body.removeChild(anchor);
      setTimeout(() => URL.revokeObjectURL(blobUrl), 5000);
    } catch {
      window.open(`${API_BASE_URL}/evidence/${evidenceId}/download`, '_blank', 'noopener,noreferrer');
    }
  },

  /** Legacy alias — delegates to downloadFile. */
  async openOrDownload(evidenceId, fileName) {
    await this.downloadFile(evidenceId, fileName);
  },
};

// ── Department responses ────────────────────────────────────────

export const departmentResponseService = {
  saveResponse: (recommendationId, body) =>
    apiRequest(`/department-responses/recommendation/${recommendationId}`, {
      method: 'POST', body, fallbackMsg: 'Failed to save department response',
    }),

  submitToAuditor: (recommendationId) =>
    apiRequest(`/department-responses/recommendation/${recommendationId}/submit`, {
      method: 'POST', sendJson: false, fallbackMsg: 'Failed to submit to Internal Audit',
    }),

  validate(responseId, approved, implementationStatus, comment) {
    const params = new URLSearchParams();
    params.append('approved', approved ? 'true' : 'false');
    if (implementationStatus) params.append('implementationStatus', implementationStatus);
    if (comment) params.append('comment', comment);
    return apiRequest(`/department-responses/${responseId}/validate?${params}`, {
      method: 'POST', sendJson: false, fallbackMsg: 'Failed to validate response',
    });
  },

  validateByDirector(responseId, validationStatus, comment) {
    const params = new URLSearchParams();
    params.append('validationStatus', validationStatus);
    if (comment) params.append('comment', comment);
    return apiRequest(`/department-responses/${responseId}/validate-by-director?${params}`, {
      method: 'POST', sendJson: false, fallbackMsg: 'Failed to validate response',
    });
  },

  returnByDirector(responseId, comment) {
    const params = new URLSearchParams();
    if (comment) params.append('comment', comment);
    return apiRequest(`/department-responses/${responseId}/return-by-director?${params}`, {
      method: 'POST', sendJson: false, fallbackMsg: 'Failed to return response',
    });
  },

  getByRecommendation: (recommendationId) =>
    apiRequest(`/department-responses/recommendation/${recommendationId}`, {
      sendJson: false, fallbackMsg: 'Failed to load department response',
    }),
};

// ── Comments ────────────────────────────────────────────────────

export const commentService = {
  addComment: (recommendationId, commentText) =>
    apiRequest(`/comments/${recommendationId}`, {
      method: 'POST', body: { commentText }, fallbackMsg: 'Failed to add comment',
    }),

  getComments: (recommendationId) =>
    apiRequest(`/comments/${recommendationId}`, { fallbackMsg: 'Failed to fetch comments' }),

  deleteComment: (commentId) =>
    apiRequest(`/comments/${commentId}`, { method: 'DELETE', fallbackMsg: 'Failed to delete comment' }),
};

// ── Reminders ───────────────────────────────────────────────────

export const reminderService = {
  sendReminder: (recommendationId, data) =>
    apiRequest(`/reminders/${recommendationId}`, {
      method: 'POST', body: data, fallbackMsg: 'Failed to send reminder',
    }),

  getRemindersByRecommendation: (recommendationId) =>
    apiRequest(`/reminders/recommendation/${recommendationId}`, { fallbackMsg: 'Failed to fetch reminders' }),

  getRemindersByRecipient: (email) =>
    apiRequest(`/reminders/recipient/${encodeURIComponent(email)}`, { fallbackMsg: 'Failed to fetch reminders' }),
};

// ── Meeting requests ────────────────────────────────────────────

export const meetingRequestService = {
  createMeetingRequest: (data) =>
    apiRequest('/meeting-requests', {
      method: 'POST', body: data, fallbackMsg: 'Failed to create meeting request',
    }),

  updateMeetingStatus: (id, status) =>
    apiRequest(`/meeting-requests/${id}/status?status=${encodeURIComponent(status)}`, {
      method: 'PUT', fallbackMsg: 'Failed to update meeting status',
    }),

  getMeetingRequestsByRecipient: (email) =>
    apiRequest(`/meeting-requests/recipient/${encodeURIComponent(email)}`, { fallbackMsg: 'Failed to fetch meeting requests' }),

  getMeetingRequestsByRequester: (email) =>
    apiRequest(`/meeting-requests/requester/${encodeURIComponent(email)}`, { fallbackMsg: 'Failed to fetch meeting requests' }),

  getMeetingRequestsByRecommendation: (id) =>
    apiRequest(`/meeting-requests/recommendation/${id}`, { fallbackMsg: 'Failed to fetch meeting requests' }),

  respondToMeeting: (id, data) =>
    apiRequest(`/meeting-requests/${id}/respond`, {
      method: 'PUT', body: data, fallbackMsg: 'Failed to respond to meeting request',
    }),

  requesterAction: (id, data) =>
    apiRequest(`/meeting-requests/${id}/requester-action`, {
      method: 'PUT', body: data, fallbackMsg: 'Failed to update meeting',
    }),
};

// ── User management ─────────────────────────────────────────────

export const userManagementService = {
  getAllUsers: () => apiRequest('/users', { fallbackMsg: 'Failed to fetch users' }),
  /** Internal/QMS auditors who can carry out an audit (audit-team picker on the recommendation form). */
  getAuditors: () => apiRequest('/users/auditors', { fallbackMsg: 'Failed to load auditors' }),
  getUsersByDepartment: (department) => apiRequest(`/users/service/department/${encodeURIComponent(department)}`, { fallbackMsg: 'Failed to load department users' }),
  getIaDelegations: () => apiRequest('/ia-delegations', { fallbackMsg: 'Failed to load delegations' }),
  grantIaDelegation: (delegateEmail, validUntil = '') => apiRequest('/ia-delegations', { method: 'POST', body: { delegateEmail, authority: 'IA_DISPATCH', validUntil } }),
  revokeIaDelegation: (id) => apiRequest(`/ia-delegations/${id}`, { method: 'DELETE', sendJson: false }),
  getDepartmentAuditors: (department) => apiRequest(`/departments/${encodeURIComponent(department)}/responsible-auditors`),
  getAllResponsibleAuditorAssignments: () => apiRequest('/departments/responsible-auditors', { fallbackMsg: 'Failed to load responsible auditor assignments' }),
  assignDepartmentAuditor: (department, auditorEmail) => apiRequest(`/departments/${encodeURIComponent(department)}/responsible-auditors`, { method: 'PUT', body: { auditorEmail } }),
  removeDepartmentAuditor: (department, email) => apiRequest(`/departments/${encodeURIComponent(department)}/responsible-auditors/${encodeURIComponent(email)}`, { method: 'DELETE', sendJson: false }),
  getUserById: (id) => apiRequest(`/users/${id}`, { fallbackMsg: 'Failed to fetch user' }),
  getUserByEmail: (email) =>
    apiRequest(`/users/email/${encodeURIComponent(email)}`, { fallbackMsg: 'Failed to fetch user' }),

  updateUser: (id, data) =>
    apiRequest(`/users/${id}`, { method: 'PUT', body: data, fallbackMsg: 'Failed to update user' }),

  deleteUser: (id) => apiRequest(`/users/${id}`, { method: 'DELETE', fallbackMsg: 'Failed to delete user' }),

  activateUser: (id) =>
    apiRequest(`/users/${id}/activate`, { method: 'PUT', fallbackMsg: 'Failed to re-enable user' }),

  createUser: (data) =>
    apiRequest('/users', { method: 'POST', body: data, fallbackMsg: 'Failed to create user' }),

  resetPassword: (userId, newPassword, reason = '') =>
    apiRequest(`/users/${userId}/reset-password`, {
      method: 'POST', body: { newPassword: newPassword || '', reason }, fallbackMsg: 'Failed to reset password',
    }),

  getSignupRequests: () =>
    apiRequest('/users/signup-requests', { sendJson: false, fallbackMsg: 'Failed to fetch signup requests' }),

  approveSignupRequest: (id) =>
    apiRequest(`/users/signup-requests/${id}/approve`, {
      method: 'POST', sendJson: false, fallbackMsg: 'Failed to approve signup request',
    }),

  rejectSignupRequest: (id, reason) =>
    apiRequest(`/users/signup-requests/${id}/reject`, {
      method: 'POST', body: { reason }, fallbackMsg: 'Failed to reject signup request',
    }),

  assignSignupApprovalDelegation: (id) =>
    apiRequest(`/users/${id}/signup-approval-delegation`, {
      method: 'PUT', sendJson: false, fallbackMsg: 'Failed to assign signup approval delegation',
    }),

  removeSignupApprovalDelegation: (id) =>
    apiRequest(`/users/${id}/signup-approval-delegation`, {
      method: 'DELETE', sendJson: false, fallbackMsg: 'Failed to remove signup approval delegation',
    }),
};

// ── Backups ─────────────────────────────────────────────────────

export const backupService = {
  createBackup: (backupType = 'MANUAL', description = '') =>
    apiRequest('/backups', {
      method: 'POST', body: { backupType, description }, fallbackMsg: 'Failed to create backup',
    }),

  getAllBackups: () => apiRequest('/backups', { fallbackMsg: 'Failed to fetch backups' }),
  getBackupById: (id) => apiRequest(`/backups/${id}`, { fallbackMsg: 'Failed to fetch backup' }),

  async downloadBackup(id) {
    const response = await fetch(`${API_BASE_URL}/backups/${id}/download`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const msg = await extractErrorMessage(response, 'Failed to download backup');
      throw new Error(msg);
    }
    const blob = await response.blob();
    downloadBlob(blob, response, `backup_${id}.sql`);
  },

  restoreBackup: (id) =>
    apiRequest(`/backups/${id}/restore`, { method: 'POST', fallbackMsg: 'Failed to restore backup' }),

  deleteBackup: (id) =>
    apiRequest(`/backups/${id}`, { method: 'DELETE', fallbackMsg: 'Failed to delete backup' }),
};
