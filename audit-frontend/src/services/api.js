const API_BASE_URL = 'http://localhost:8081/api';

// Returns Authorization: Bearer <token> from localStorage
const getAuthHeader = () => {
  const token = localStorage.getItem('jwtToken');
  return token ? { Authorization: `Bearer ${token}` } : {};
};

// Helper function to get headers — uses JWT, not the bare email header
const getHeaders = (includeBody = true) => {
  const headers = { ...getAuthHeader() };
  if (includeBody) {
    headers['Content-Type'] = 'application/json';
  }
  return headers;
};

export const authService = {
  async signup(userData) {
    const response = await fetch(`${API_BASE_URL}/auth/signup`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(userData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Signup failed');
    }

    return await response.json();
  },

  async login(credentials) {
    const response = await fetch(`${API_BASE_URL}/auth/login`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(credentials),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Login failed');
    }

    return await response.json();
  },

  async forgotPassword(email) {
    const response = await fetch(`${API_BASE_URL}/auth/forgot-password`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ email }),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to send temporary password');
    }

    return await response.json();
  },

  async verifyOtp(email, otp) {
    const response = await fetch(`${API_BASE_URL}/auth/verify-otp`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, otp }),
    });
    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'OTP verification failed');
    }
    return await response.json();
  },

  async resendOtp(credentials) {
    const response = await fetch(`${API_BASE_URL}/auth/resend-otp`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(credentials),
    });
    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to resend OTP');
    }
    return await response.json();
  },

  async resetPassword(email, newPassword, confirmPassword) {
    const response = await fetch(`${API_BASE_URL}/auth/reset-password?email=${encodeURIComponent(email)}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ newPassword, confirmPassword }),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to reset password');
    }

    return await response.json();
  },

  async getOtpPreference() {
    const response = await fetch(`${API_BASE_URL}/auth/otp-preference`, {
      headers: getHeaders(false),
    });
    if (!response.ok) throw new Error('Failed to load OTP preference');
    return await response.json();
  },

  async setOtpPreference(enabled) {
    const response = await fetch(`${API_BASE_URL}/auth/otp-preference`, {
      method: 'PATCH',
      headers: getHeaders(),
      body: JSON.stringify({ otpEnabled: enabled }),
    });
    if (!response.ok) throw new Error('Failed to update OTP preference');
    return await response.json();
  },
};

export const dashboardService = {
  async getDashboardStats(department = null) {
    const params = new URLSearchParams();
    if (department) {
      params.append('department', department);
    }
    const url = `${API_BASE_URL}/dashboard/stats${params.toString() ? '?' + params.toString() : ''}`;
    
    const response = await fetch(url, {
      method: 'GET',
      headers: getHeaders(false), // Include X-User-Email header
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch dashboard stats');
    }

    return await response.json();
  },
};

export const auditRecommendationService = {
  async createRecommendation(recommendationData) {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify(recommendationData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to create audit recommendation');
    }

    return await response.json();
  },

  async createBulkRecommendations(bulkData) {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/bulk`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify(bulkData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to create bulk audit recommendations');
    }

    return await response.json();
  },

  async updateRecommendation(id, recommendationData) {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${id}`, {
      method: 'PUT',
      headers: getHeaders(),
      body: JSON.stringify(recommendationData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to update audit recommendation');
    }

    return await response.json();
  },

  async getRecommendation(id) {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${id}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch audit recommendation');
    }

    return await response.json();
  },

  async getRecommendationById(id) {
    const headers = getHeaders();
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${id}`, {
      method: 'GET',
      headers: headers,
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch audit recommendation');
    }

    return await response.json();
  },

  async getAllRecommendations() {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to fetch audit recommendations');
      throw new Error(message);
    }

    return await response.json();
  },

  async updateWorkflowStatus(id, workflowData) {
    const headers = getHeaders();
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${id}/workflow`, {
      method: 'PUT',
      headers: headers,
      body: JSON.stringify(workflowData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to update workflow status');
    }

    return await response.json();
  },

  async dispatchToDepartment(id) {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${id}/dispatch`, {
      method: 'POST',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to dispatch recommendation');
    }
    return await response.json();
  },

  async reassignRecommendation(id, targetDepartment, reason = '') {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${id}/reassign`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify({ targetDepartment, reason }),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to reassign recommendation');
    }
    return await response.json();
  },

  async getChangeLogs(id) {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${id}/change-logs`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch change logs');
    }

    return await response.json();
  },

  async updateDeadline(recommendationId, deadline, reason = '') {
    const response = await fetch(`${API_BASE_URL}/audit-recommendations/${recommendationId}/deadline`, {
      method: 'PUT',
      headers: getHeaders(),
      body: JSON.stringify({ deadline, reason }),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to update deadline');
    }

    return await response.json();
  },
};

async function parseExportError(response, fallback) {
  try {
    const text = await response.text();
    if (!text || !text.trim()) {
      return fallback;
    }
    const json = JSON.parse(text);
    return json.message || fallback;
  } catch {
    return fallback;
  }
}

function filenameFromContentDisposition(response, fallback) {
  const cd = response.headers.get('Content-Disposition');
  if (!cd) return fallback;
  const star = cd.match(/filename\*=UTF-8''([^;\s]+)/i);
  if (star) {
    try {
      return decodeURIComponent(star[1]);
    } catch {
      return star[1];
    }
  }
  const plain = cd.match(/filename="?([^";\n]+)"?/i);
  return plain ? plain[1].trim() : fallback;
}

export const reportExportService = {
  /**
   * @param {string|null} department
   * @param {{ auditScope?: string, sortBy?: string, sortDir?: string, dateFrom?: string, dateTo?: string }} [opts]
   *   auditScope: ALL | INTERNAL | EXTERNAL
   *   sortBy: CREATED | UPLOADED | SUBMITTED (date field used for optional dateFrom/dateTo)
   *   sortDir: ASC | DESC
   *   dateFrom, dateTo: yyyy-MM-dd inclusive; omit or empty for no bound
   */
  async exportToExcel(department = null, opts = {}) {
    const params = new URLSearchParams();
    if (department) {
      params.append('department', department);
    }
    if (opts.auditScope && opts.auditScope !== 'ALL') {
      params.append('auditScope', opts.auditScope);
    }
    params.append('sortBy', opts.sortBy || 'CREATED');
    params.append('sortDir', opts.sortDir || 'DESC');
    if (opts.dateFrom) {
      params.append('dateFrom', opts.dateFrom);
    }
    if (opts.dateTo) {
      params.append('dateTo', opts.dateTo);
    }
    const url = `${API_BASE_URL}/reports/export/excel${params.toString() ? '?' + params.toString() : ''}`;
    
    const response = await fetch(url, {
      method: 'GET',
      headers: getHeaders(false), // Don't include Content-Type for binary
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to export to Excel');
      throw new Error(message);
    }

    const blob = await response.blob();
    if (!blob || blob.size === 0) {
      throw new Error('Export returned an empty file. Please try again.');
    }
    const url_blob = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url_blob;
    const scope = opts.auditScope && opts.auditScope !== 'ALL' ? `_${opts.auditScope.toLowerCase()}` : '';
    const fallback = `RRA_ARTS_${department ? department.replaceAll(/[^a-zA-Z0-9]/g, '_') : 'all'}${scope}_${new Date().toISOString().slice(0, 10)}.xlsx`;
    a.download = filenameFromContentDisposition(response, fallback);
    document.body.appendChild(a);
    a.click();
    window.URL.revokeObjectURL(url_blob);
    document.body.removeChild(a);
  },

  async exportToPDF(department = null, opts = {}) {
    const params = new URLSearchParams();
    if (department) {
      params.append('department', department);
    }
    if (opts.auditScope && opts.auditScope !== 'ALL') {
      params.append('auditScope', opts.auditScope);
    }
    params.append('sortBy', opts.sortBy || 'CREATED');
    params.append('sortDir', opts.sortDir || 'DESC');
    if (opts.dateFrom) {
      params.append('dateFrom', opts.dateFrom);
    }
    if (opts.dateTo) {
      params.append('dateTo', opts.dateTo);
    }
    const url = `${API_BASE_URL}/reports/export/pdf${params.toString() ? '?' + params.toString() : ''}`;
    
    const response = await fetch(url, {
      method: 'GET',
      headers: getHeaders(false), // Don't include Content-Type for binary
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to export to PDF');
      throw new Error(message);
    }

    const blob = await response.blob();
    if (!blob || blob.size === 0) {
      throw new Error('Export returned an empty file. Please try again.');
    }
    const url_blob = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url_blob;
    const scope = opts.auditScope && opts.auditScope !== 'ALL' ? `_${opts.auditScope.toLowerCase()}` : '';
    const fallback = `RRA_ARTS_${department ? department.replaceAll(/[^a-zA-Z0-9]/g, '_') : 'all'}${scope}_${new Date().toISOString().slice(0, 10)}.pdf`;
    a.download = filenameFromContentDisposition(response, fallback);
    document.body.appendChild(a);
    a.click();
    window.URL.revokeObjectURL(url_blob);
    document.body.removeChild(a);
  },

  /**
   * Export the role-scoped Implementation Progress Summary (KPIs + workflow stages) to Excel.
   * @param {string|null} department
   */
  async exportProgressSummaryToExcel(department = null) {
    const params = new URLSearchParams();
    if (department) {
      params.append('department', department);
    }
    const url = `${API_BASE_URL}/reports/export/progress-summary/excel${params.toString() ? '?' + params.toString() : ''}`;

    const response = await fetch(url, {
      method: 'GET',
      headers: getHeaders(false),
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to export progress summary to Excel');
      throw new Error(message);
    }

    const blob = await response.blob();
    if (!blob || blob.size === 0) {
      throw new Error('Export returned an empty file. Please try again.');
    }
    const url_blob = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url_blob;
    const fallback = `RRA_ARTS_ProgressSummary_${department ? department.replaceAll(/[^a-zA-Z0-9]/g, '_') : 'all'}_${new Date().toISOString().slice(0, 10)}.xlsx`;
    a.download = filenameFromContentDisposition(response, fallback);
    document.body.appendChild(a);
    a.click();
    window.URL.revokeObjectURL(url_blob);
    document.body.removeChild(a);
  },

  /**
   * Export the role-scoped Implementation Progress Summary (KPIs + workflow stages) to PDF.
   * @param {string|null} department
   */
  async exportProgressSummaryToPDF(department = null) {
    const params = new URLSearchParams();
    if (department) {
      params.append('department', department);
    }
    const url = `${API_BASE_URL}/reports/export/progress-summary/pdf${params.toString() ? '?' + params.toString() : ''}`;

    const response = await fetch(url, {
      method: 'GET',
      headers: getHeaders(false),
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to export progress summary to PDF');
      throw new Error(message);
    }

    const blob = await response.blob();
    if (!blob || blob.size === 0) {
      throw new Error('Export returned an empty file. Please try again.');
    }
    const url_blob = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url_blob;
    const fallback = `RRA_ARTS_ProgressSummary_${department ? department.replaceAll(/[^a-zA-Z0-9]/g, '_') : 'all'}_${new Date().toISOString().slice(0, 10)}.pdf`;
    a.download = filenameFromContentDisposition(response, fallback);
    document.body.appendChild(a);
    a.click();
    window.URL.revokeObjectURL(url_blob);
    document.body.removeChild(a);
  },
};

export const notificationService = {
  async getNotifications(recipientEmail) {
    const response = await fetch(`${API_BASE_URL}/notifications/${encodeURIComponent(recipientEmail)}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to fetch notifications');
      throw new Error(message);
    }

    return await response.json();
  },

  async getUnreadNotifications(recipientEmail) {
    const response = await fetch(`${API_BASE_URL}/notifications/${encodeURIComponent(recipientEmail)}/unread`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to fetch unread notifications');
      throw new Error(message);
    }

    return await response.json();
  },

  async getUnreadCount(recipientEmail) {
    const response = await fetch(`${API_BASE_URL}/notifications/${encodeURIComponent(recipientEmail)}/unread-count`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to fetch unread count');
      throw new Error(message);
    }

    return await response.json();
  },

  async markAsRead(notificationId) {
    const response = await fetch(`${API_BASE_URL}/notifications/${notificationId}/read`, {
      method: 'PUT',
      headers: getHeaders(false), // no body → no Content-Type
    });

    if (!response.ok) {
      // backend may return empty body on error too, so guard the json() call
      let msg = 'Failed to mark notification as read';
      try { const err = await response.json(); msg = err.message || msg; } catch { /* empty body */ }
      throw new Error(msg);
    }
    // Backend returns 200 Void (empty body) — do NOT call response.json()
  },

  async markAllAsRead(recipientEmail) {
    const response = await fetch(`${API_BASE_URL}/notifications/${encodeURIComponent(recipientEmail)}/read-all`, {
      method: 'PUT',
      headers: getHeaders(false), // no body → no Content-Type
    });

    if (!response.ok) {
      let msg = 'Failed to mark all notifications as read';
      try { const err = await response.json(); msg = err.message || msg; } catch { /* empty body */ }
      throw new Error(msg);
    }
    // Backend returns 200 Void (empty body) — do NOT call response.json()
  },
};

// Evidence Service
export const evidenceService = {
  /** Department: submit evidence before a recommendation exists
   *  @param track  'IA' | 'QMS' — routes notification to the correct audit team */
  async uploadStandaloneDepartmentEvidence(file, implementationActivities, personCarriedOut, description, comment, track) {
    const formData = new FormData();
    if (file) {
      formData.append('file', file);
    }
    formData.append('implementationActivities', implementationActivities);
    formData.append('personCarriedOut', personCarriedOut);
    formData.append('description', description || '');
    if (comment) {
      formData.append('comment', comment);
    }
    if (track) {
      formData.append('track', track);
    }
    const headers = getAuthHeader();
    const response = await fetch(`${API_BASE_URL}/evidence/department/upload`, {
      method: 'POST',
      headers,
      body: formData,
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to submit evidence');
    }
    return await response.json();
  },

  /** Department: update own submission (pending = full update; linked = description/comment only on server). */
  async updateStandaloneDepartmentEvidence(id, file, implementationActivities, personCarriedOut, description, comment) {
    const formData = new FormData();
    if (file) {
      formData.append('file', file);
    }
    formData.append('implementationActivities', implementationActivities ?? '');
    formData.append('personCarriedOut', personCarriedOut ?? '');
    formData.append('description', description || '');
    if (comment !== undefined && comment !== null) {
      formData.append('comment', comment);
    }
    const headers = getAuthHeader();
    const response = await fetch(`${API_BASE_URL}/evidence/standalone/${id}`, {
      method: 'PUT',
      headers,
      body: formData,
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to update evidence');
    }
    return await response.json();
  },

  async getMyStandaloneEvidence() {
    const response = await fetch(`${API_BASE_URL}/evidence/standalone/my`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to load your evidence');
    }
    return await response.json();
  },

  /** Department: all submissions including those already linked to a recommendation */
  async getMyDepartmentEvidenceAll() {
    const response = await fetch(`${API_BASE_URL}/evidence/standalone/my-all`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to load your evidence');
    }
    return await response.json();
  },

  /** Department (own dept) or auditors — one row for deep links from notifications */
  async getStandaloneEvidenceById(id) {
    const response = await fetch(`${API_BASE_URL}/evidence/standalone/${id}`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to load evidence');
    }
    return await response.json();
  },

  /** Auditors: unlinked department evidence (optional department filter) */
  async getPendingStandaloneEvidence(department) {
    const q = department ? `?department=${encodeURIComponent(department)}` : '';
    const response = await fetch(`${API_BASE_URL}/evidence/standalone/pending${q}`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to load pending evidence');
    }
    return await response.json();
  },

  /** Auditors: all department evidence (pending + linked), optional department filter */
  async getAllDepartmentEvidenceForAuditors(department) {
    const q = department ? `?department=${encodeURIComponent(department)}` : '';
    const response = await fetch(`${API_BASE_URL}/evidence/standalone/all${q}`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to load evidence');
    }
    return await response.json();
  },

  async uploadEvidence(recommendationId, file, description) {
    const formData = new FormData();
    formData.append('file', file);
    if (description) {
      formData.append('description', description);
    }

    const headers = getAuthHeader();

    const response = await fetch(`${API_BASE_URL}/evidence/${recommendationId}/upload`, {
      method: 'POST',
      headers: headers,
      body: formData,
    });

    if (!response.ok) {
      const message = await parseExportError(response, 'Failed to upload evidence');
      throw new Error(message);
    }

    return await response.json();
  },

  async getEvidence(recommendationId) {
    // Use getHeaders(false) — GET requests must NOT send Content-Type: application/json
    // because Spring rejects body-bearing GET requests and some proxies strip the body.
    const response = await fetch(`${API_BASE_URL}/evidence/${recommendationId}`, {
      method: 'GET',
      headers: getHeaders(false),
    });

    if (!response.ok) {
      let msg = 'Failed to fetch evidence';
      try { const err = await response.json(); msg = err.message || msg; } catch { /* ignore */ }
      throw new Error(msg);
    }

    return await response.json();
  },

  async deleteEvidence(evidenceId) {
    const response = await fetch(`${API_BASE_URL}/evidence/${evidenceId}`, {
      method: 'DELETE',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to delete evidence');
    }
  },

  // Returns the URL that streams the file — safe to use with window.open()
  getDownloadUrl(evidenceId) {
    return `${API_BASE_URL}/evidence/${evidenceId}/download`;
  },

  // Opens viewable files (PDF, images) in a new tab via authenticated blob URL
  async openFile(evidenceId) {
    try {
      const response = await fetch(
        `${API_BASE_URL}/evidence/${evidenceId}/download`,
        { method: 'GET', headers: getAuthHeader() }
      );
      if (!response.ok) throw new Error('Failed to fetch file');
      const blob = await response.blob();
      const blobUrl = URL.createObjectURL(blob);
      window.open(blobUrl, '_blank', 'noopener,noreferrer');
      setTimeout(() => URL.revokeObjectURL(blobUrl), 60000);
    } catch (err) {
      console.error('Failed to open file:', err);
    }
  },

  // Forces a file download even for cross-origin URLs by fetching as blob first.
  // The <a download> attribute is silently ignored by browsers for cross-origin URLs,
  // so we fetch the raw bytes and create a local blob URL instead.
  async downloadFile(evidenceId, fileName) {
    try {
      const headers = getAuthHeader();

      const response = await fetch(
        `${API_BASE_URL}/evidence/${evidenceId}/download`,
        { method: 'GET', headers }
      );

      if (!response.ok) throw new Error('Download failed');

      const blob = await response.blob();
      const blobUrl = URL.createObjectURL(blob);

      const a = document.createElement('a');
      a.href = blobUrl;
      a.download = fileName || 'attachment';
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);

      // Release memory after a short delay
      setTimeout(() => URL.revokeObjectURL(blobUrl), 5000);
    } catch (err) {
      console.error('Failed to download file:', err);
      // Fallback: open in new tab
      window.open(`${API_BASE_URL}/evidence/${evidenceId}/download`, '_blank', 'noopener,noreferrer');
    }
  },

  // Legacy helper kept for backwards compatibility
  async openOrDownload(evidenceId, fileName) {
    await this.downloadFile(evidenceId, fileName);
  },
};

// Department response (submit evidence & narrative to Internal Audit → Director workflow)
export const departmentResponseService = {
  async saveResponse(recommendationId, body) {
    const response = await fetch(`${API_BASE_URL}/department-responses/recommendation/${recommendationId}`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify(body),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to save department response');
    }

    return await response.json();
  },

  async submitToAuditor(recommendationId) {
    const response = await fetch(`${API_BASE_URL}/department-responses/recommendation/${recommendationId}/submit`, {
      method: 'POST',
      headers: getHeaders(false),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to submit to Internal Audit');
    }

    return await response.json();
  },

  /** Auditor's 1st validation: approve (-> director) or return (-> department), recording implementation status. */
  async validate(responseId, approved, implementationStatus, comment) {
    const params = new URLSearchParams();
    params.append('approved', approved ? 'true' : 'false');
    if (implementationStatus) params.append('implementationStatus', implementationStatus);
    if (comment) params.append('comment', comment);
    const response = await fetch(`${API_BASE_URL}/department-responses/${responseId}/validate?${params.toString()}`, {
      method: 'POST',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to validate response');
    }
    return await response.json();
  },

  /** Director's final validation (parallel flow) — director's verdict wins. */
  async validateByDirector(responseId, validationStatus, comment) {
    const params = new URLSearchParams();
    params.append('validationStatus', validationStatus);
    if (comment) params.append('comment', comment);
    const response = await fetch(`${API_BASE_URL}/department-responses/${responseId}/validate-by-director?${params.toString()}`, {
      method: 'POST',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to validate response');
    }
    return await response.json();
  },

  /** Director returns the department's evidence for revision — both verdicts are reset. */
  async returnByDirector(responseId, comment) {
    const params = new URLSearchParams();
    if (comment) params.append('comment', comment);
    const response = await fetch(`${API_BASE_URL}/department-responses/${responseId}/return-by-director?${params.toString()}`, {
      method: 'POST',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to return response');
    }
    return await response.json();
  },

  async getByRecommendation(recommendationId) {
    const response = await fetch(`${API_BASE_URL}/department-responses/recommendation/${recommendationId}`, {
      method: 'GET',
      headers: getHeaders(false),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to load department response');
    }

    const text = await response.text();
    if (!text) return null;
    return JSON.parse(text);
  },
};

// Comments Service
export const commentService = {
  async addComment(recommendationId, commentText) {
    const response = await fetch(`${API_BASE_URL}/comments/${recommendationId}`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify({ commentText }),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to add comment');
    }

    return await response.json();
  },

  async getComments(recommendationId) {
    const response = await fetch(`${API_BASE_URL}/comments/${recommendationId}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch comments');
    }

    return await response.json();
  },

  async deleteComment(commentId) {
    const response = await fetch(`${API_BASE_URL}/comments/${commentId}`, {
      method: 'DELETE',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to delete comment');
    }
  },
};

// Reminders Service
export const reminderService = {
  async sendReminder(recommendationId, reminderData) {
    const response = await fetch(`${API_BASE_URL}/reminders/${recommendationId}`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify(reminderData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to send reminder');
    }

    return await response.json();
  },

  async getRemindersByRecommendation(recommendationId) {
    const response = await fetch(`${API_BASE_URL}/reminders/recommendation/${recommendationId}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch reminders');
    }

    return await response.json();
  },

  async getRemindersByRecipient(recipientEmail) {
    const response = await fetch(`${API_BASE_URL}/reminders/recipient/${encodeURIComponent(recipientEmail)}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch reminders');
    }

    return await response.json();
  },
};

// Meeting Requests Service
export const meetingRequestService = {
  async createMeetingRequest(meetingData) {
    const response = await fetch(`${API_BASE_URL}/meeting-requests`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify(meetingData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to create meeting request');
    }

    return await response.json();
  },

  async updateMeetingStatus(meetingRequestId, status) {
    const response = await fetch(`${API_BASE_URL}/meeting-requests/${meetingRequestId}/status?status=${status}`, {
      method: 'PUT',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to update meeting status');
    }

    return await response.json();
  },

  async getMeetingRequestsByRecipient(recipientEmail) {
    const response = await fetch(`${API_BASE_URL}/meeting-requests/recipient/${encodeURIComponent(recipientEmail)}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch meeting requests');
    }

    return await response.json();
  },

  async getMeetingRequestsByRequester(requestedBy) {
    const response = await fetch(`${API_BASE_URL}/meeting-requests/requester/${encodeURIComponent(requestedBy)}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch meeting requests');
    }

    return await response.json();
  },

  async getMeetingRequestsByRecommendation(recommendationId) {
    const response = await fetch(`${API_BASE_URL}/meeting-requests/recommendation/${recommendationId}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch meeting requests');
    }

    return await response.json();
  },

  async respondToMeeting(meetingRequestId, data) {
    const response = await fetch(`${API_BASE_URL}/meeting-requests/${meetingRequestId}/respond`, {
      method: 'PUT',
      headers: getHeaders(),
      body: JSON.stringify(data),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to respond to meeting request');
    }
    return await response.json();
  },

  async requesterAction(meetingRequestId, data) {
    const response = await fetch(`${API_BASE_URL}/meeting-requests/${meetingRequestId}/requester-action`, {
      method: 'PUT',
      headers: getHeaders(),
      body: JSON.stringify(data),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to update meeting');
    }
    return await response.json();
  },
};

// User Management Service
export const userManagementService = {
  async getAllUsers() {
    const response = await fetch(`${API_BASE_URL}/users`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch users');
    }

    return await response.json();
  },

  async getUserById(id) {
    const response = await fetch(`${API_BASE_URL}/users/${id}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch user');
    }

    return await response.json();
  },

  async getUserByEmail(email) {
    const response = await fetch(`${API_BASE_URL}/users/email/${encodeURIComponent(email)}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch user');
    }

    return await response.json();
  },

  async updateUser(id, userData) {
    const response = await fetch(`${API_BASE_URL}/users/${id}`, {
      method: 'PUT',
      headers: getHeaders(),
      body: JSON.stringify(userData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to update user');
    }

    return await response.json();
  },

  async deleteUser(id) {
    const response = await fetch(`${API_BASE_URL}/users/${id}`, {
      method: 'DELETE',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to delete user');
    }
  },

  async activateUser(id) {
    const response = await fetch(`${API_BASE_URL}/users/${id}/activate`, {
      method: 'PUT',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to re-enable user');
    }

    return await response.json();
  },

  async createUser(userData) {
    const response = await fetch(`${API_BASE_URL}/users`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify(userData),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to create user');
    }

    return await response.json();
  },

  async resetPassword(userId, newPassword, reason = '') {
    const response = await fetch(`${API_BASE_URL}/users/${userId}/reset-password`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify({ newPassword: newPassword || '', reason }),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to reset password');
    }

    return await response.json();
  },

  async getSignupRequests() {
    const response = await fetch(`${API_BASE_URL}/users/signup-requests`, {
      method: 'GET',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to fetch signup requests');
    }
    return await response.json();
  },

  async approveSignupRequest(id) {
    const response = await fetch(`${API_BASE_URL}/users/signup-requests/${id}/approve`, {
      method: 'POST',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to approve signup request');
    }
    return await response.json();
  },

  async rejectSignupRequest(id, reason) {
    const response = await fetch(`${API_BASE_URL}/users/signup-requests/${id}/reject`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify({ reason }),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to reject signup request');
    }
    return await response.json();
  },

  /** ADMIN grants an auditor backup signup-approval for their track. */
  async assignSignupApprovalDelegation(id) {
    const response = await fetch(`${API_BASE_URL}/users/${id}/signup-approval-delegation`, {
      method: 'PUT',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to assign signup approval delegation');
    }
    return await response.json();
  },

  /** ADMIN revokes an auditor's delegated backup signup-approval. */
  async removeSignupApprovalDelegation(id) {
    const response = await fetch(`${API_BASE_URL}/users/${id}/signup-approval-delegation`, {
      method: 'DELETE',
      headers: getHeaders(false),
    });
    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.message || 'Failed to remove signup approval delegation');
    }
    return await response.json();
  },
};

export const backupService = {
  async createBackup(backupType = 'MANUAL', description = '') {
    const response = await fetch(`${API_BASE_URL}/backups`, {
      method: 'POST',
      headers: getHeaders(),
      body: JSON.stringify({ backupType, description }),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to create backup');
    }

    return await response.json();
  },

  async getAllBackups() {
    const response = await fetch(`${API_BASE_URL}/backups`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch backups');
    }

    return await response.json();
  },

  async getBackupById(id) {
    const response = await fetch(`${API_BASE_URL}/backups/${id}`, {
      method: 'GET',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to fetch backup');
    }

    return await response.json();
  },

  async downloadBackup(id) {
    const response = await fetch(`${API_BASE_URL}/backups/${id}/download`, {
      method: 'GET',
      headers: getHeaders(false), // Don't include Content-Type for binary
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to download backup');
    }

    const blob = await response.blob();
    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `backup_${id}.sql`;
    document.body.appendChild(a);
    a.click();
    window.URL.revokeObjectURL(url);
    document.body.removeChild(a);
  },

  async restoreBackup(id) {
    const response = await fetch(`${API_BASE_URL}/backups/${id}/restore`, {
      method: 'POST',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to restore backup');
    }

    return await response.json();
  },

  async deleteBackup(id) {
    const response = await fetch(`${API_BASE_URL}/backups/${id}`, {
      method: 'DELETE',
      headers: getHeaders(),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message || 'Failed to delete backup');
    }

    return await response.json();
  },
};

