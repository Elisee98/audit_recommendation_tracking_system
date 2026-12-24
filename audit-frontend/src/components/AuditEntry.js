import React, { useState, useEffect, useRef, useMemo } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { auditRecommendationService, evidenceService, userManagementService } from '../services/api';
import { canCreateRecommendation, getUserRole, ROLES } from '../utils/roleUtils';
import {
  RECOMMENDATION_DEPARTMENTS,
  departmentHasDivisions,
  getDivisionsForDepartment,
  getUnitOptionsFor,
  getSubOptionsForUnit,
} from '../utils/departments';
import Toast, { useToast } from './Toast';
import Navbar from './Navbar';
import SupportingFilesUpload, { uploadSupportingFiles } from './SupportingFilesUpload';
import FormWizard from './FormWizard';
import './AuditEntry.css';

// Standard "Type of Audit Carried Out" options. Any legacy value found on an
// existing record is appended to the list dynamically so it is never lost.
const AUDIT_TYPES = ['IT Audit', 'Performance Audit', 'Compliance Audit', 'Financial Audit', 'Operational Audit'];
const OTHER_AUDIT_TYPE = '__other_audit_type__';

// The four logical steps of the entry wizard. Labels mirror the section headers
// already used by the form (Basic Information, Findings & Recommendations,
// Common Implementation Details, Follow-up).
const WIZARD_STEPS = [
  { id: 'basic', label: 'Basic Information' },
  { id: 'findings', label: 'Findings & Recommendations' },
  { id: 'implementation', label: 'Implementation Details' },
  { id: 'followup', label: 'Follow-up & Submission' },
];

const formatFileSize = (bytes) => {
  if (!bytes) return '';
  const k = 1024;
  const sizes = ['Bytes', 'KB', 'MB', 'GB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(k)), sizes.length - 1);
  return `${Math.round((bytes / Math.pow(k, i)) * 100) / 100} ${sizes[i]}`;
};

const ReportUploadIcon = () => (
  <svg width="22" height="22" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d="M4 14.899A7 7 0 1 1 15.71 8h1.79a4.5 4.5 0 0 1 2.5 8.242" />
    <path d="M12 12v9" />
    <path d="m16 16-4-4-4 4" />
  </svg>
);

const CloseIcon = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <line x1="18" y1="6" x2="6" y2="18" />
    <line x1="6" y1="6" x2="18" y2="18" />
  </svg>
);

/**
 * Presentation-only single-file uploader for the Final Audit Report field.
 * Mirrors the modern drag-and-drop style used by SupportingFilesUpload while
 * preserving the original behavior exactly: one file, 50 MB limit, same error
 * message, and the same shared input ref used to reset after a save.
 */
const FinalReportUploader = ({ value, onChange, error, isEdit, inputRef, disabled }) => {
  const [dragOver, setDragOver] = useState(false);

  return (
    <div className="final-report-upload">
      <div
        className={`final-report-dropzone${dragOver ? ' dragover' : ''}${disabled ? ' disabled' : ''}`}
        onDragEnter={(e) => { if (!disabled) e.preventDefault(); }}
        onDragOver={(e) => { e.preventDefault(); if (!disabled) setDragOver(true); }}
        onDragLeave={() => setDragOver(false)}
        onDrop={(e) => {
          e.preventDefault();
          setDragOver(false);
          if (!disabled) onChange(e.dataTransfer.files && e.dataTransfer.files[0]);
        }}
        onClick={() => { if (!disabled) inputRef.current && inputRef.current.click(); }}
        role="button"
        aria-label="Drag and drop the final audit report here, or browse"
        tabIndex={disabled ? -1 : 0}
        onKeyDown={(e) => {
          if (!disabled && (e.key === 'Enter' || e.key === ' ')) {
            e.preventDefault();
            inputRef.current && inputRef.current.click();
          }
        }}
      >
        <span className="final-report-dropzone-icon"><ReportUploadIcon /></span>
        <span className="final-report-dropzone-texts">
          <p className="final-report-dropzone-text">
            {value
              ? 'Replace the final audit report'
              : <>Drag and drop the final audit report here, or <span className="final-report-browse">browse</span></>}
          </p>
          <p className="final-report-dropzone-sub">Single file up to 50 MB — all document types supported</p>
        </span>
        <input
          ref={inputRef}
          type="file"
          id="attachment"
          name="attachment"
          className="final-report-dropzone-input"
          onChange={(e) => { onChange(e.target.files && e.target.files[0]); e.target.value = ''; }}
          disabled={disabled}
          tabIndex={-1}
        />
      </div>

      {error && <span className="error-message">{error}</span>}

      {value && (
        <div className="final-report-filecard">
          <span className="final-report-file-icon" aria-hidden="true">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
              <polyline points="14 2 14 8 20 8" />
            </svg>
          </span>
          <span className="final-report-file-info">
            <span className="final-report-file-name" title={value.name}>{value.name}</span>
            <span className="final-report-file-size">{formatFileSize(value.size)}</span>
          </span>
          <button
            type="button"
            className="final-report-file-remove"
            onClick={() => { if (inputRef.current) inputRef.current.value = ''; onChange(null); }}
            disabled={disabled}
            aria-label="Remove selected report"
            title="Remove file"
          >
            <CloseIcon />
          </button>
        </div>
      )}

      {isEdit && !value && (
        <span className="field-hint">
          Leave blank to keep the existing report. Select a file only to replace it.
        </span>
      )}
    </div>
  );
};

// Recommendation types are scoped per audit track. The backend rejects a type
// that does not belong to the creator's track
// (PermissionUtil.validateRecommendationTypeForCreator -> HTTP 403), so the form
// must never hold a value outside the set allowed for the current role.
const TYPE_OPTIONS_BY_TRACK = {
  qms: [
    { value: 'QMS/IA', label: 'Internal QMS (QMS/IA)' },
    { value: 'QMS/EA', label: 'External QMS (QMS/EA)' },
  ],
  audit: [
    { value: 'IA', label: 'Internal Audit (IA)' },
    { value: 'EA', label: 'External Audit (EA)' },
    { value: 'OAG', label: 'OAG (Office of the Auditor General)' },
  ],
};

/** Options offered to `role`, derived solely from the reactive role. */
const typeOptionsForRole = (role) => (
  role === ROLES.TEAM_LEADER_QMS || role === ROLES.QMS_AUDITOR
    ? TYPE_OPTIONS_BY_TRACK.qms
    : TYPE_OPTIONS_BY_TRACK.audit
);

/**
 * Coerces `value` into the set allowed for `role`. Returns it unchanged when it
 * is already valid, otherwise falls back to the first allowed type — this keeps
 * a restored draft (or a stale default) from surviving as a value that is
 * missing from the select's own options and would be rejected on submit.
 */
const normalizeTypeForRole = (value, role) => {
  const options = typeOptionsForRole(role);
  return options.some((option) => option.value === value) ? value : options[0].value;
};

const AuditEntry = () => {
  const navigate = useNavigate();
  const { id } = useParams();            // present when editing an existing record
  const isEditMode = !!id;
  const [searchParams, setSearchParams] = useSearchParams();
  const appliedStandaloneFromUrl = useRef(false);
  const prevDeptRef = useRef('');
  const restoredRef = useRef(false);
  const fileInputRef = useRef(null);
  const DRAFT_STORAGE_KEY = 'arts_new_audit_entry_v1';

  const [formData, setFormData] = useState({
    auditTeam: '',
    auditType: '',
    reportTitle: '',
    reportScope: '',
    findingTitle: '',
    description: '',
    recommendation: '',
    recommendationDetail: '',
    correctiveActions: '',
    implementationTimeline: '',
    deadline: '',
    initialDeadline: '',
    actualImplementationDate: '',
    responsibleDepartment: '',
    responsibleDivision: '',
    responsibleUnit: '',
    responsibleSubUnit: '',
    responsibleStaff: '',
    implementationStatus: 'Not Implemented',
    implementationStatusJustification: '',
    auditorFollowUp: '',
    recommendationType: normalizeTypeForRole(null, getUserRole()),
    attachment: null,
    attachmentDescription: '',
  });

  // Dropdown selection for "Type of Audit Carried Out" plus the free-text used
  // when the user picks "Other". formData.auditType always holds the value that
  // is actually submitted.
  const [auditTypeSelect, setAuditTypeSelect] = useState('');
  const [customAuditType, setCustomAuditType] = useState('');

  const [findings, setFindings] = useState([{
    id: Date.now(),
    findingTitle: '',
    description: '',
    recommendation: '',
    recommendationDetail: '',
    correctiveActions: '',
    deadline: '',
    responsibleStaff: '',
    supportingFiles: [],
  }]);

  const departments = RECOMMENDATION_DEPARTMENTS;

  const [activities, setActivities] = useState([{ id: Date.now(), activity: '' }]);
  const [auditTeams, setAuditTeams] = useState([{ id: Date.now(), value: '' }]);
  const [auditorOptions, setAuditorOptions] = useState([]);
  const [auditorOptionsError, setAuditorOptionsError] = useState('');
  const [responsibleStaffList, setResponsibleStaffList] = useState([{ id: Date.now(), value: '' }]);
  const [auditorFollowUpList, setAuditorFollowUpList] = useState([{ id: Date.now(), value: '' }]);
  const { toasts, showToast, removeToast } = useToast();
  const [errors, setErrors] = useState({});
  const today = new Date().toISOString().split('T')[0];
  const [loading, setLoading] = useState(false);
  const [loadingData, setLoadingData] = useState(isEditMode); // true while fetching existing rec
  const [userRole, setUserRole] = useState(() => getUserRole());
  const [previousImplementationStatus, setPreviousImplementationStatus] = useState('Not Implemented');
  const [linkedEvidenceIds, setLinkedEvidenceIds] = useState([]);
  // Fetched and cached by the standalone-evidence effect below, but not yet
  // rendered anywhere. Setters are retained so that effect keeps working.
  const [, setPendingStandaloneEvidence] = useState([]);
  const [, setLoadingStandaloneEvidence] = useState(false);
  const [step, setStep] = useState(0);
  const [maxReached, setMaxReached] = useState(0);
  const [removingIds, setRemovingIds] = useState({});

  // Helpers for multi-entry list fields
  const addListItem = (setter) => setter((prev) => [...prev, { id: Date.now(), value: '' }]);
  const removeListItem = (setter, itemId) => setter((prev) => prev.filter((item) => item.id !== itemId));
  const updateListItem = (setter, itemId, value) =>
    setter((prev) => prev.map((item) => (item.id === itemId ? { ...item, value } : item)));

  // Presentation-only exit animation: mark the row as leaving, then remove it
  // from state after the CSS slide-out completes. Data logic is untouched.
  const requestRemoveListItem = (setter, itemId) => {
    setRemovingIds((prev) => ({ ...prev, [itemId]: true }));
    window.setTimeout(() => {
      setRemovingIds((prev) => {
        const next = { ...prev };
        delete next[itemId];
        return next;
      });
      removeListItem(setter, itemId);
    }, 170);
  };

  const recommendationTypes = useMemo(() => typeOptionsForRole(userRole), [userRole]);

  // Appends a legacy/custom auditType value to the standard options so editing
  // an old record never drops its original value.
  const auditTypeOptions = useMemo(() => {
    const list = [...AUDIT_TYPES];
    const current = formData.auditType || '';
    if (current && !list.includes(current)) list.push(current);
    return list;
  }, [formData.auditType]);

  // ── Wizard navigation ────────────────────────────────────────────────
  // Per-step validation mirrors the exact rules and messages used by
  // validateRequiredFields at submit time, scoped to each wizard step. It is
  // pure — it reads a data object, so the same rules can re-check a restored
  // draft. Submit-time validation (validateRequiredFields) is untouched.
  const computeStepErrors = (stepIndex, data = {}) => {
    const {
      auditTeams: teams,
      formData: fd,
      findings: fnds,
      auditorFollowUpList: audits,
      isEditMode: edit,
    } = data;
    const errs = {};

    if (stepIndex === 0) {
      if (!teams || !teams.some((t) => t.value.trim() !== '')) errs.auditTeam = 'At least one audit team is required';
      if (!fd.auditType?.trim()) errs.auditType = 'Required';
      if (!fd.reportTitle?.trim()) errs.reportTitle = 'Required';
      return errs;
    }

    if (stepIndex === 1) {
      (fnds || []).forEach((finding, index) => {
        if (!finding.findingTitle?.trim()) errs[`finding_${index}_title`] = 'Required';
        if (!finding.description?.trim()) errs[`finding_${index}_description`] = 'Required';
        if (!finding.recommendation?.trim()) errs[`finding_${index}_recommendation`] = 'Required';
        if (finding.deadline && finding.deadline < today) {
          errs[`finding_${index}_deadline`] = 'Deadline cannot be in the past';
        }
      });
      if (!fd.recommendationType?.trim()) errs.recommendationType = 'Required';
      return errs;
    }

    if (stepIndex === 2) {
      const hasAnyDeadline = Boolean(fd.deadline) || (fnds || []).some((f) => f.deadline);
      if (!hasAnyDeadline) {
        errs.deadline = 'Set an implementation deadline on a finding';
      } else if (fd.deadline && fd.deadline < today) {
        errs.deadline = 'Deadline cannot be in the past';
      }
      if (!edit && !fd.attachment) errs.attachment = 'Final Audit Report is required';
      return errs;
    }

    if (stepIndex === 3) {
      if (!fd.responsibleDepartment?.trim()) errs.responsibleDepartment = 'Required';
      if (!audits || !audits.some((a) => a.value.trim() !== '')) {
        errs.auditorFollowUp = 'At least one auditor responsible for follow-up is required';
      }
      return errs;
    }

    return errs;
  };

  const stepDataValue = () => ({ auditTeams, formData, findings, auditorFollowUpList, isEditMode });

  // "Ready for next step" cue — the Next button enables only when every
  // required field on the current step is filled in correctly.
  const isStepValid = Object.keys(computeStepErrors(step, stepDataValue())).length === 0;

  // Advance only when the current step is complete; otherwise surface the same
  // inline messages shown at submit time and stay on the step.
  const handleNext = () => {
    const errs = computeStepErrors(step, stepDataValue());
    if (Object.keys(errs).length > 0) {
      setErrors((prev) => ({ ...prev, ...errs }));
      return;
    }
    const next = step + 1;
    setStep(next);
    setMaxReached((prev) => Math.max(prev, next));
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleBack = () => {
    if (step === 0) return;
    setStep(step - 1);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  // Stepper clicks: backward to any reached step jumps immediately; forward
  // clicks validate the current step first (same rules as Next).
  const handleStepClick = (target) => {
    if (target === step) return;
    if (target > step) {
      const errs = computeStepErrors(step, stepDataValue());
      if (Object.keys(errs).length > 0) {
        setErrors((prev) => ({ ...prev, ...errs }));
        return;
      }
      setMaxReached((prev) => Math.max(prev, target));
    }
    setStep(target);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  useEffect(() => {
    const role = getUserRole();
    setUserRole(role);

    // In create mode, only auditors/admins can access
    if (!isEditMode && role && !canCreateRecommendation(role)) {
      navigate('/home');
    }
  }, [navigate, isEditMode]);

  // Keep the selected type inside the set the current role may create. Keyed on
  // the value itself as well as the role, so it also corrects a value that the
  // draft-restore effect writes afterwards — that effect runs later in this
  // component and would otherwise overwrite any coercion done on mount.
  useEffect(() => {
    if (isEditMode) return;
    const allowed = normalizeTypeForRole(formData.recommendationType, userRole);
    if (allowed !== formData.recommendationType) {
      setFormData((prev) => ({ ...prev, recommendationType: allowed }));
    }
  }, [formData.recommendationType, userRole, isEditMode]);

  useEffect(() => {
    const d = formData.responsibleDepartment || '';
    if (prevDeptRef.current !== '' && prevDeptRef.current !== d) {
      setLinkedEvidenceIds([]);
    }
    prevDeptRef.current = d;
  }, [formData.responsibleDepartment]);

  useEffect(() => {
    if (isEditMode || appliedStandaloneFromUrl.current) return;
    const sid = searchParams.get('standaloneEvidenceId');
    if (!sid) return;
    const evidencePk = Number(sid);
    if (Number.isNaN(evidencePk)) return;
    let cancelled = false;
    (async () => {
      try {
        const ev = await evidenceService.getStandaloneEvidenceById(evidencePk);
        if (cancelled) return;
        if (ev.auditRecommendationId) {
          showToast({
            type: 'info',
            message: 'This evidence is already linked to a recommendation.',
            subMessage: 'Opening it in Reports.',
          });
          appliedStandaloneFromUrl.current = true;
          navigate(`/reports?highlight=${ev.auditRecommendationId}`);
          return;
        }
        if (ev.submitterDepartment) {
          setFormData((prev) => ({ ...prev, responsibleDepartment: ev.submitterDepartment }));
          setLinkedEvidenceIds((prev) => (prev.includes(ev.id) ? prev : [...prev, ev.id]));
        }
        appliedStandaloneFromUrl.current = true;
        const next = new URLSearchParams(searchParams);
        next.delete('standaloneEvidenceId');
        setSearchParams(next, { replace: true });
      } catch (err) {
        showToast({
          type: 'error',
          message: err.message || 'Could not load evidence',
          subMessage: 'Use Reports → Department evidence or pick evidence manually on this form.',
        });
        appliedStandaloneFromUrl.current = true;
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [isEditMode, searchParams, navigate, setSearchParams, showToast]);

  useEffect(() => {
    if (!formData.responsibleDepartment) {
      setPendingStandaloneEvidence([]);
      return;
    }
    const role = getUserRole();
    if (!role || (!canCreateRecommendation(role) && !isEditMode)) {
      setPendingStandaloneEvidence([]);
      return;
    }
    let cancelled = false;
    (async () => {
      setLoadingStandaloneEvidence(true);
      try {
        const list = await evidenceService.getPendingStandaloneEvidence(formData.responsibleDepartment);
        if (!cancelled) setPendingStandaloneEvidence(Array.isArray(list) ? list : []);
      } catch {
        if (!cancelled) setPendingStandaloneEvidence([]);
      } finally {
        if (!cancelled) setLoadingStandaloneEvidence(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [formData.responsibleDepartment, isEditMode]);

  // Load the audit-team picker options (people who can carry out an audit).
  useEffect(() => {
    const role = getUserRole();
    if (!role || (!canCreateRecommendation(role) && !isEditMode)) return;
    let cancelled = false;
    (async () => {
      try {
        const list = await userManagementService.getAuditors();
        if (!cancelled) {
          setAuditorOptions(Array.isArray(list) ? list : []);
          setAuditorOptionsError('');
        }
      } catch (error) {
        if (!cancelled) {
          setAuditorOptions([]);
          setAuditorOptionsError(error.message || 'Could not load auditors. Check your connection and try again.');
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [isEditMode]);

  // Load existing recommendation when in edit mode
  useEffect(() => {
    if (!isEditMode) return;
    const loadRec = async () => {
      try {
        setLoadingData(true);
        const rec = await auditRecommendationService.getRecommendation(id);

        // Populate scalar fields
        setFormData({
          auditTeam: rec.auditTeam || '',
          auditType: rec.auditType || '',
          reportTitle: rec.reportTitle || '',
          reportScope: rec.reportScope || '',
          findingTitle: rec.findingTitle || '',
          description: rec.description || '',
          recommendation: rec.recommendation || '',
          recommendationDetail: rec.recommendationDetail || '',
          correctiveActions: rec.correctiveActions || '',
          implementationTimeline: rec.implementationTimeline || '',
          deadline: rec.deadline || '',
          initialDeadline: rec.initialDeadline || '',
          actualImplementationDate: rec.actualImplementationDate || '',
          responsibleDepartment: rec.responsibleDepartment || '',
          responsibleDivision: rec.responsibleDivision || '',
          responsibleUnit: (rec.responsibleUnit || '').split(' - ')[0],
          responsibleSubUnit: (rec.responsibleUnit || '').includes(' - ') ? (rec.responsibleUnit || '').split(' - ').slice(1).join(' - ') : '',
          responsibleStaff: rec.responsibleStaff || '',
          implementationStatus: rec.implementationStatus || 'Not Implemented',
          implementationStatusJustification: '',
          auditorFollowUp: rec.auditorFollowUp || '',
          recommendationType: rec.recommendationType || 'IA',
        });
        setAuditTypeSelect(rec.auditType || '');
        setPreviousImplementationStatus(rec.implementationStatus || 'Not Implemented');

        // Populate the finding card so an edited draft shows its saved finding fields
        setFindings([{
          id: Date.now(),
          findingTitle: rec.findingTitle || '',
          description: rec.description || '',
          recommendation: rec.recommendation || '',
          recommendationDetail: rec.recommendationDetail || '',
          correctiveActions: rec.correctiveActions || '',
          deadline: rec.deadline || '',
          responsibleStaff: rec.responsibleStaff || '',
          supportingFiles: [],
        }]);

        // Parse semicolon-separated multi-value fields back into list format
        const parseList = (str) =>
          str ? str.split(';').map((v) => ({ id: Date.now() + Math.random(), value: v.trim() })).filter((i) => i.value) : [];

        const teams = parseList(rec.auditTeam);
        setAuditTeams(teams.length ? teams : [{ id: Date.now(), value: '' }]);

        const staff = parseList(rec.responsibleStaff);
        setResponsibleStaffList(staff.length ? staff : [{ id: Date.now(), value: '' }]);

        const auditors = parseList(rec.auditorFollowUp);
        setAuditorFollowUpList(auditors.length ? auditors : [{ id: Date.now(), value: '' }]);

        if (rec.activities && rec.activities.length > 0) {
          setActivities(rec.activities.map((a) => ({ id: Date.now() + Math.random(), activity: a })));
        }
      } catch (err) {
        showToast({ type: 'error', message: 'Could not load recommendation', subMessage: 'Please try again or contact support.' });
        setTimeout(() => navigate('/reports'), 2000);
      } finally {
        setLoadingData(false);
      }
    };
    loadRec();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id, isEditMode]);

  // Restore an in-progress NEW entry after an accidental refresh (create mode only).
  useEffect(() => {
    if (isEditMode) { restoredRef.current = true; return; }
    try {
      const saved = sessionStorage.getItem(DRAFT_STORAGE_KEY);
      if (saved) {
        const s = JSON.parse(saved);
        if (s.formData) setFormData((prev) => ({ ...prev, ...s.formData, attachment: null }));
        if (typeof s.auditTypeSelect === 'string') setAuditTypeSelect(s.auditTypeSelect);
        if (typeof s.customAuditType === 'string') setCustomAuditType(s.customAuditType);
        if (Array.isArray(s.findings) && s.findings.length) {
          setFindings(s.findings.map((f) => ({ ...f, supportingFiles: [] })));
        }
        if (Array.isArray(s.activities) && s.activities.length) setActivities(s.activities);
        if (Array.isArray(s.auditTeams) && s.auditTeams.length) setAuditTeams(s.auditTeams);
        if (Array.isArray(s.responsibleStaffList) && s.responsibleStaffList.length) setResponsibleStaffList(s.responsibleStaffList);
        if (Array.isArray(s.auditorFollowUpList) && s.auditorFollowUpList.length) setAuditorFollowUpList(s.auditorFollowUpList);

        // Resume where the user left off: prefer the stored step, otherwise land
        // on the first step whose required fields are still incomplete.
        const savedStep = parseInt(s.wizardStep, 10);
        if (Number.isInteger(savedStep) && savedStep >= 0 && savedStep < WIZARD_STEPS.length) {
          setStep(savedStep);
          setMaxReached((prev) => Math.max(prev, savedStep));
        } else {
          for (let i = 0; i < WIZARD_STEPS.length; i += 1) {
            const errs = computeStepErrors(i, {
              auditTeams: Array.isArray(s.auditTeams) ? s.auditTeams : [],
              formData: s.formData || {},
              findings: Array.isArray(s.findings) ? s.findings : [],
              auditorFollowUpList: Array.isArray(s.auditorFollowUpList) ? s.auditorFollowUpList : [],
              isEditMode: false,
            });
            if (Object.keys(errs).length > 0) {
              setStep(i);
              setMaxReached(i);
              break;
            }
          }
        }
      }
    } catch { /* ignore */ }
    restoredRef.current = true;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isEditMode]);

  // Auto-save the in-progress NEW entry to sessionStorage so a refresh doesn't lose it.
  useEffect(() => {
    if (isEditMode || !restoredRef.current) return;
    try {
      const { attachment, ...fd } = formData; // a File can't be serialized
      // Strip staged File objects from each finding too — they can't be serialized,
      // so a draft is restored with an empty supporting-files list.
      const serializableFindings = findings.map(({ supportingFiles, ...finding }) => finding);
      sessionStorage.setItem(DRAFT_STORAGE_KEY, JSON.stringify({
        formData: fd, findings: serializableFindings, activities, auditTeams, responsibleStaffList, auditorFollowUpList,
        auditTypeSelect, customAuditType, wizardStep: step,
      }));
    } catch { /* ignore (e.g. storage full) */ }
  }, [isEditMode, formData, findings, activities, auditTeams, responsibleStaffList, auditorFollowUpList, auditTypeSelect, customAuditType, step]);

  const implementationStatuses = [
    'Not Implemented',
    'Partially Implemented',
    'Fully Implemented',
    'Beyond RRA Management Control',
  ];

  const handleChange = (e) => {
    const { name, value } = e.target;

    // Track implementation status changes for justification requirement
    if (name === 'implementationStatus') {
      setPreviousImplementationStatus(formData.implementationStatus);
    }

    setFormData((prev) => ({
      ...prev,
      [name]: value,
    }));
    // Inline past-date check for deadline field
    if (name === 'deadline') {
      setErrors((prev) => ({
        ...prev,
        deadline: value && value < today ? 'Deadline cannot be in the past' : '',
      }));
    } else if (errors[name]) {
      setErrors((prev) => ({ ...prev, [name]: '' }));
    }
  };

  // Division change: reset the downstream unit / sub-unit selection.
  const handleDivisionChange = (e) => {
    const value = e.target.value;
    setFormData((prev) => ({
      ...prev,
      responsibleDivision: value,
      responsibleUnit: '',
      responsibleSubUnit: '',
    }));
    setErrors((prev) => ({ ...prev, responsibleDivision: '', responsibleUnit: '' }));
  };

  const handleUnitChange = (e) => {
    const value = e.target.value;
    setFormData((prev) => ({ ...prev, responsibleUnit: value, responsibleSubUnit: '' }));
    setErrors((prev) => ({ ...prev, responsibleUnit: '' }));
  };

  // Optional fourth level (province -> district team, LGT unit -> section).
  const handleSubUnitChange = (e) => {
    const value = e.target.value;
    setFormData((prev) => ({ ...prev, responsibleSubUnit: value }));
  };

  const handleAuditTypeChange = (e) => {
    const v = e.target.value;
    setAuditTypeSelect(v);
    // formData.auditType always holds the real value submitted to the API.
    setFormData((prev) => ({ ...prev, auditType: v === OTHER_AUDIT_TYPE ? customAuditType : v }));
    if (errors.auditType) setErrors((prev) => ({ ...prev, auditType: '' }));
  };

  const handleCustomAuditTypeChange = (e) => {
    const v = e.target.value;
    setCustomAuditType(v);
    if (auditTypeSelect === OTHER_AUDIT_TYPE) {
      setFormData((prev) => ({ ...prev, auditType: v }));
    }
    if (errors.auditType) setErrors((prev) => ({ ...prev, auditType: '' }));
  };

  const handleFindingChange = (id, field, value) => {
    setFindings((prev) =>
      prev.map((finding) => (finding.id === id ? { ...finding, [field]: value } : finding))
    );
    if (field === 'deadline') {
      setFindings((prev) => {
        const index = prev.findIndex((f) => f.id === id);
        if (index === -1) return prev;
        setErrors((err) => ({
          ...err,
          [`finding_${index}_deadline`]: value && value < today ? 'Deadline cannot be in the past' : '',
        }));
        return prev;
      });
    }
  };

  // Validate-on-blur helpers: surface per-field errors inline when the user
  // leaves a field, mirroring the messages produced by computeStepErrors.
  const handleFieldBlur = (field, value) => {
    let message = '';
    if (field === 'auditType' && !value?.trim()) message = 'Required';
    else if (field === 'reportTitle' && !value?.trim()) message = 'Required';
    else if (field === 'recommendationType' && !value?.trim()) message = 'Required';
    else if (field === 'responsibleDepartment' && !value?.trim()) message = 'Required';
    else if (field === 'deadline') {
      const hasAnyDeadline = Boolean(value) || findings.some((f) => f.deadline);
      if (!hasAnyDeadline) message = 'Set an implementation deadline on a finding';
      else if (value && value < today) message = 'Deadline cannot be in the past';
    }
    setErrors((prev) => ({ ...prev, [field]: message }));
  };

  const handleListFieldBlur = (list, listKey) => {
    const message = list.some((item) => item.value.trim() !== '')
      ? ''
      : (listKey === 'auditTeam'
        ? 'At least one audit team is required'
        : 'At least one auditor responsible for follow-up is required');
    setErrors((prev) => ({ ...prev, [listKey]: message }));
  };

  const handleFindingBlur = (finding, index, field, value) => {
    const key = `finding_${index}_${field === 'findingTitle' ? 'title' : field}`;
    let message = '';
    if ((field === 'findingTitle' || field === 'description' || field === 'recommendation') && !value?.trim()) {
      message = 'Required';
    } else if (field === 'deadline' && value && value < today) {
      message = 'Deadline cannot be in the past';
    }
    setErrors((prev) => ({ ...prev, [key]: message }));
  };

  const handleReportFileSelect = (file) => {
    setFormData((prev) => ({ ...prev, attachment: file || null }));
    if (file) setErrors((prev) => ({ ...prev, attachment: '' }));
  };

  const addFinding = () => {
    setFindings((prev) => [...prev, {
      id: Date.now(),
      findingTitle: '',
      description: '',
      recommendation: '',
      recommendationDetail: '',
      correctiveActions: '',
      deadline: '',
      responsibleStaff: '',
      supportingFiles: [],
    }]);
  };

  const removeFinding = (id) => {
    if (findings.length > 1) {
      setFindings((prev) => prev.filter((finding) => finding.id !== id));
    }
  };

  // Presentation-only exit animation for finding cards (see requestRemoveListItem).
  const requestRemoveFinding = (findingId) => {
    setRemovingIds((prev) => ({ ...prev, [findingId]: true }));
    window.setTimeout(() => {
      setRemovingIds((prev) => {
        const next = { ...prev };
        delete next[findingId];
        return next;
      });
      removeFinding(findingId);
    }, 180);
  };

  const validateRequiredFields = (isSubmit = false) => {
    if (!isSubmit) {
      return {};
    }
    const newErrors = {};
    const teamsJoined = auditTeams.filter((t) => t.value.trim() !== '').map((t) => {
      const auditor = auditorOptions.find((option) => option.email === t.value.trim());
      return auditor?.fullName || auditor?.userId || t.value.trim();
    }).join('; ');
    const teamsValid = teamsJoined !== '';
    if (!teamsValid) newErrors.auditTeam = 'At least one audit team is required';
    else if (teamsJoined.length > 255) newErrors.auditTeam = 'Audit team selection is too long (max 255 characters) - please select fewer people';
    if (!formData.auditType?.trim()) newErrors.auditType = 'Required';
    if (!formData.reportTitle?.trim()) newErrors.reportTitle = 'Required';
    if (!formData.recommendationType?.trim()) newErrors.recommendationType = 'Required';
    if (!formData.responsibleDepartment?.trim()) newErrors.responsibleDepartment = 'Required';
    if (!formData.responsibleUnit?.trim()) newErrors.responsibleUnit = 'Required';
    if (departmentHasDivisions(formData.responsibleDepartment) && !formData.responsibleDivision?.trim()) newErrors.responsibleDivision = 'Required';

    // An implementation deadline is required on at least one finding (the overall deadline is derived from it).
    const hasAnyDeadline = Boolean(formData.deadline) || findings.some((f) => f.deadline);
    if (!hasAnyDeadline) {
      newErrors.deadline = 'Set an implementation deadline on a finding';
    } else if (formData.deadline && formData.deadline < today) {
      newErrors.deadline = 'Deadline cannot be in the past';
    }

    // Validate each finding (trimmed, so blank/whitespace fails)
    findings.forEach((finding, index) => {
      if (!finding.findingTitle?.trim()) newErrors[`finding_${index}_title`] = 'Required';
      if (!finding.description?.trim()) newErrors[`finding_${index}_description`] = 'Required';
      if (!finding.recommendation?.trim()) newErrors[`finding_${index}_recommendation`] = 'Required';
      if (finding.deadline && finding.deadline < today) {
        newErrors[`finding_${index}_deadline`] = 'Deadline cannot be in the past';
      }
    });

    if (!formData.attachment && !isEditMode) {
      newErrors.attachment = 'Final Audit Report is required';
    }

    const hasAuditor = auditorFollowUpList.some((a) => a.value.trim() !== '');
    if (!hasAuditor) newErrors.auditorFollowUp = 'At least one auditor responsible for follow-up is required';

    return newErrors;
  };

  const handleSubmit = async (e, action = 'save') => {
    e.preventDefault();
    setLoading(true);

    const isSubmit = action === 'submit';

    // Basic validation
    const newErrors = validateRequiredFields(isSubmit);

    // If implementation status changed, require justification (submit only)
    if (isSubmit &&
      formData.implementationStatus !== previousImplementationStatus &&
      formData.implementationStatus !== 'Not Implemented' &&
      !formData.implementationStatusJustification?.trim()) {
      setErrors((prev) => ({
        ...prev,
        implementationStatusJustification: 'Justification is required when changing implementation status',
      }));
      setLoading(false);
      return;
    }

    if (Object.keys(newErrors).length > 0) {
      setErrors(newErrors);
      setLoading(false);
      showToast({
        type: 'error',
        message: 'Please fill in all required fields',
        subMessage: `${Object.keys(newErrors).length} field${Object.keys(newErrors).length > 1 ? 's are' : ' is'} missing or incomplete.`,
      });
      setTimeout(() => {
        const first = document.querySelector('.error-message');
        if (first) first.scrollIntoView({ behavior: 'smooth', block: 'center' });
      }, 80);
      return;
    }

    try {
      // Extract attachment data before creating payload
      const { attachment, attachmentDescription, ...baseFormData } = formData;

      // All findings are combined into ONE recommendation. When there are several,
      // each per-finding field is enumerated ("Finding 1: …", "Finding 2: …") so the
      // detail view shows every finding inside the single recommendation record.
      const multi = findings.length > 1;
      const fmtD = (d) => {
        if (!d) return '';
        const dt = new Date(d);
        return isNaN(dt.getTime()) ? d : dt.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
      };
      const mergeFinding = (key) => {
        const vals = findings.map((f) => (f[key] || '').trim());
        if (!vals.some((v) => v)) return '';
        if (!multi) return vals[0];
        return findings.map((f, i) => `Finding ${i + 1}: ${(f[key] || '').trim()}`).join('\n\n');
      };
      // Description enumerates each finding and carries that finding's own deadline.
      const mergedDescription = multi
        ? findings
            .map((f, i) => {
              const lines = [`Finding ${i + 1}: ${(f.description || '').trim()}`];
              if (f.deadline) lines.push(`Deadline: ${fmtD(f.deadline)}`);
              return lines.join('\n');
            })
            .join('\n\n')
        : findings[0].description;

      // The "Default Deadline" is the overall date by which ALL findings should be done.
      // Store it as the Initial Implementation Deadline (and the working deadline at creation).
      const latestFindingDeadline = findings
        .map((f) => f.deadline)
        .filter(Boolean)
        .sort()
        .pop() || '';
      const overallDeadline =
        baseFormData.deadline || baseFormData.initialDeadline || latestFindingDeadline || '';

      const combinedRecommendation = {
        ...baseFormData,
        findingTitle: multi
          ? findings.map((f, i) => `Finding ${i + 1}: ${(f.findingTitle || '').trim()}`).join('\n')
          : findings[0].findingTitle,
        description: mergedDescription,
        recommendation: mergeFinding('recommendation'),
        recommendationDetail: mergeFinding('recommendationDetail') || baseFormData.recommendationDetail,
        correctiveActions: mergeFinding('correctiveActions') || baseFormData.correctiveActions,
        deadline: overallDeadline,
        initialDeadline: overallDeadline,
        responsibleDepartment: baseFormData.responsibleDepartment,
        responsibleDivision: baseFormData.responsibleDivision,
        responsibleUnit: baseFormData.responsibleSubUnit ? `${baseFormData.responsibleUnit} - ${baseFormData.responsibleSubUnit}` : baseFormData.responsibleUnit,
        targetDepartment: baseFormData.responsibleDepartment,
        targetDivision: baseFormData.responsibleDivision,
        targetUnit: baseFormData.responsibleSubUnit ? `${baseFormData.responsibleUnit} - ${baseFormData.responsibleSubUnit}` : baseFormData.responsibleUnit,
        responsibleStaff: findings
          .map((f) => (f.responsibleStaff || '').trim())
          .filter(Boolean)
          .join('; '),
        auditTeam: auditTeams.filter((t) => t.value.trim() !== '').map((t) => {
          const value = t.value.trim();
          const auditor = auditorOptions.find((option) => option.email === value
            || option.fullName === value || option.userId === value);
          return auditor?.fullName || auditor?.userId || value;
        }).join('; '),
        auditorFollowUp: auditorFollowUpList.filter((a) => a.value.trim() !== '').map((a) => a.value.trim()).join('; '),
        activities: activities.filter((a) => a.activity.trim() !== '').map((a) => a.activity),
        workflowStatus: isSubmit ? 'SUBMITTED_FOR_VALIDATION' : 'DRAFT',
        linkedEvidenceIds: linkedEvidenceIds.length > 0 ? linkedEvidenceIds : undefined,
        createRequestKey: isEditMode ? undefined : getCreateRequestKey(),
      };

      // Always exactly ONE recommendation record (whether 1 finding or many).
      const savedRecs = isEditMode
        ? [await auditRecommendationService.updateRecommendation(id, combinedRecommendation)]
        : [await auditRecommendationService.createRecommendation(combinedRecommendation)];

      // Handle attachment if present (only for first recommendation)
      if (attachment && savedRecs.length > 0) {
        try {
          await evidenceService.uploadEvidence(savedRecs[0].id, attachment, attachmentDescription);
          // Clear attachment state and reset the file input so subsequent saves
          // don't re-upload the same file.
          setFormData((prev) => ({ ...prev, attachment: null, attachmentDescription: '' }));
          if (fileInputRef.current) fileInputRef.current.value = '';
        } catch (uploadErr) {
          console.error('File upload failed:', uploadErr);
          showToast({
            type: 'warning',
            message: 'Recommendation saved, but attachment upload failed',
            subMessage: uploadErr.message || 'You can try uploading the attachment later by editing this recommendation.'
          });
        }
      }

      // Upload supporting files per finding. Each finding's staged array is mapped
      // to that finding item in state and uploaded against the single saved
      // recommendation (all findings merge into one record).
      const findingsWithFiles = findings.filter(
        (f) => Array.isArray(f.supportingFiles) && f.supportingFiles.length > 0
      );
      if (savedRecs.length > 0 && findingsWithFiles.length > 0) {
        const rejections = [];
        for (const [index, finding] of findingsWithFiles.entries()) {
          const findingLabel = (finding.findingTitle || '').trim()
            ? `Finding ${index + 1}: ${finding.findingTitle.trim()}`
            : `Finding ${index + 1}`;
          try {
            const result = await uploadSupportingFiles(finding.supportingFiles, savedRecs[0].id);
            const rejected = Array.isArray(result.rejected) ? result.rejected : [];
            if (rejected.length > 0) {
              rejections.push(`${findingLabel}: ${rejected.join('; ')}`);
            }
          } catch (uploadErr) {
            console.error('Supporting files upload failed for', findingLabel, uploadErr);
            rejections.push(`${findingLabel}: ${uploadErr.message || 'upload failed'}`);
          }
        }
        // Clear staged files so a later save does not re-upload the same files.
        setFindings((prev) => prev.map((f) => ({ ...f, supportingFiles: [] })));
        if (rejections.length > 0) {
          showToast({
            type: 'warning',
            message: 'Recommendation saved, but some supporting files were rejected',
            subMessage: rejections.join('; ')
          });
        }
      }

      // Saved successfully — clear the refresh-recovery snapshot for new entries.
      if (!isEditMode) { try { sessionStorage.removeItem(DRAFT_STORAGE_KEY); } catch { /* ignore */ } }
      if (!isEditMode) { try { sessionStorage.removeItem('arts_recommendation_create_request_key'); } catch { /* ignore */ } }

      const recNumber = savedRecs.length > 0 ? savedRecs[0].recommendationNumber : '';
      showToast({
        type: 'success',
        message: isSubmit ? 'Recommendation submitted successfully!' : 'Draft saved successfully!',
        subMessage: recNumber
          ? isSubmit
            ? `Recommendation ${recNumber} has been sent to the director for review.`
            : `Saved as draft — ${recNumber}. You can continue editing.`
          : 'Your changes have been saved.',
      });

      if (isSubmit) {
        setTimeout(() => navigate('/reports'), 2000);
      } else if (!isEditMode && savedRecs.length > 0) {
        navigate(`/audit-entry/${savedRecs[0].id}`, { replace: true });
      }
    } catch (error) {
      console.error('Error saving recommendation:', error);
      showToast({ type: 'error', message: 'Failed to save recommendation', subMessage: error.message || 'Please check your inputs and try again.' });
    } finally {
      setLoading(false);
    }
  };

  const getCreateRequestKey = () => {
    const storageKey = 'arts_recommendation_create_request_key';
    try {
      let key = sessionStorage.getItem(storageKey);
      if (!key) {
        key = window.crypto?.randomUUID?.() || `arts-${Date.now()}-${Math.random().toString(36).slice(2)}`;
        sessionStorage.setItem(storageKey, key);
      }
      return key;
    } catch {
      return `arts-${Date.now()}-${Math.random().toString(36).slice(2)}`;
    }
  };

  // Show loading while fetching existing data
  if (loadingData) {
    return <div className="audit-entry-container"><div className="loading">Loading recommendation...</div></div>;
  }

  if (!userRole) {
    return <div className="audit-entry-container"><div className="loading">Loading...</div></div>;
  }

  // In create mode, only auditors/admins can access. Edit mode is open to auditors + admins.
  if (!isEditMode && !canCreateRecommendation(userRole)) {
    return (
      <div className="audit-entry-container">
        <div className="permission-denied">
          <h2>Access Denied</h2>
          <p>You do not have permission to create audit recommendations.</p>
          <button className="btn-primary" onClick={() => navigate('/home')}>
            Go to Home
          </button>
        </div>
      </div>
    );
  }

  return (
    <Navbar activePage="audit-entry">
    <div className="audit-entry-container">
      <Toast toasts={toasts} remove={removeToast} />
      <header className="audit-entry-header">
        <div className="header-content">
          <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} style={{ cursor: 'pointer' }} title="Go to home" />
          <div className="header-title">
            <h1>{isEditMode ? 'Edit Audit Recommendation' : 'Audit Recommendation Entry'}</h1>
            <p>Rwanda Revenue Authority</p>
          </div>
          <div className="header-actions">
            {isEditMode && (
              <button
                type="button"
                className="btn-primary"
                onClick={() => navigate('/audit-entry')}
                style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', whiteSpace: 'nowrap' }}
              >
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                  <line x1="12" y1="5" x2="12" y2="19"></line>
                  <line x1="5" y1="12" x2="19" y2="12"></line>
                </svg>
                New Finding
              </button>
            )}
            <button
              type="button"
              className="btn-save-draft"
              onClick={(e) => handleSubmit(e, 'save')}
              disabled={loading}
            >
              {loading ? 'Saving...' : 'Save Draft'}
            </button>
            <button className="btn-back-home" onClick={() => navigate('/home')}>
              Back to Home
            </button>
          </div>
        </div>
      </header>

      <main className="audit-entry-main">
        <FormWizard
          steps={WIZARD_STEPS}
          activeStep={step}
          maxReached={maxReached}
          onStepClick={handleStepClick}
        >
        <form onSubmit={handleSubmit} className="audit-entry-form">
          {step === 0 && (
          <section className="form-section">
            <h2 className="section-title">Basic Information</h2>

            <div className="form-grid">
              <div className="form-group full-width">
                <div className="section-header" style={{ marginBottom: '0.5rem' }}>
                  <label>
                    Team(s) that Carried Out the Audit <span className="required">*</span>
                  </label>
                  <button type="button" className="btn-add" onClick={() => addListItem(setAuditTeams)}>
                    + Add Team
                  </button>
                </div>
                {auditTeams.map((team, index) => (
                  <div key={team.id} className={`activity-item${removingIds[team.id] ? ' is-removing' : ''}`} style={{ marginBottom: '0.5rem' }}>
                    <span className="activity-grip" aria-hidden="true">
                      <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor">
                        <circle cx="8" cy="6" r="1.7" /><circle cx="16" cy="6" r="1.7" />
                        <circle cx="8" cy="12" r="1.7" /><circle cx="16" cy="12" r="1.7" />
                        <circle cx="8" cy="18" r="1.7" /><circle cx="16" cy="18" r="1.7" />
                      </svg>
                    </span>
                    <div className="activity-number">{index + 1}</div>
                    <select
                      value={team.value}
                      onChange={(e) => updateListItem(setAuditTeams, team.id, e.target.value)}
                      onBlur={() => handleListFieldBlur(auditTeams, 'auditTeam')}
                      className={`activity-input ${errors.auditTeam && index === 0 ? 'error' : ''}`}
                    >
                      <option value="">Select a person or team</option>
                      {auditorOptions.map((a) => (
                        <option key={a.id} value={a.email}>
                          {(a.fullName || a.userId || a.email)}{a.department ? ` - ${a.department}` : ''}
                        </option>
                      ))}
                      {team.value && !auditorOptions.some((a) => a.email === team.value) && (
                        <option value={team.value}>{team.value}</option>
                      )}
                    </select>
                    {auditTeams.length > 1 && (
                      <button
                        type="button"
                        className="btn-row-remove"
                        onClick={() => requestRemoveListItem(setAuditTeams, team.id)}
                        disabled={!!removingIds[team.id]}
                        aria-label={`Remove team ${index + 1}`}
                        title="Remove"
                      >
                        <CloseIcon />
                      </button>
                    )}
                  </div>
                ))}
                {auditorOptionsError ? (
                  <span className="field-hint error-message" role="alert">
                    Could not load auditors for your audit track: {auditorOptionsError}
                  </span>
                ) : auditorOptions.length === 0 ? (
                  <span className="field-hint" role="status">No active auditors for your audit track are available.</span>
                ) : null}
                {errors.auditTeam && <span className="error-message">{errors.auditTeam}</span>}
              </div>

              <div className="form-group">
                <label htmlFor="auditType">
                  Type of Audit Carried Out <span className="required">*</span>
                </label>
                <select
                  id="auditType"
                  name="auditType"
                  value={auditTypeSelect}
                  onChange={handleAuditTypeChange}
                  onBlur={() => handleFieldBlur('auditType', formData.auditType)}
                  className={errors.auditType ? 'error' : ''}
                >
                  <option value="">Select audit type</option>
                  {auditTypeOptions.map((type) => (
                    <option key={type} value={type}>
                      {type}
                    </option>
                  ))}
                  <option value={OTHER_AUDIT_TYPE}>Other</option>
                </select>
                {auditTypeSelect === OTHER_AUDIT_TYPE && (
                  <input
                    type="text"
                    id="customAuditType"
                    value={customAuditType}
                    onChange={handleCustomAuditTypeChange}
                    className={errors.auditType ? 'error' : ''}
                    placeholder="Enter audit type"
                    style={{ marginTop: '0.5rem' }}
                  />
                )}
                {errors.auditType && <span className="error-message">{errors.auditType}</span>}
              </div>


              <div className="form-group full-width">
                <label htmlFor="reportTitle">
                  Title of the Audit Report <span className="required">*</span>
                </label>
                <input
                  type="text"
                  id="reportTitle"
                  name="reportTitle"
                  value={formData.reportTitle}
                  onChange={handleChange}
                  onBlur={() => handleFieldBlur('reportTitle', formData.reportTitle)}
                  className={errors.reportTitle ? 'error' : ''}
                  placeholder="Enter audit report title"
                />
                {errors.reportTitle && <span className="error-message">{errors.reportTitle}</span>}
              </div>

              <div className="form-group full-width">
                <label htmlFor="reportScope">Scope of the Audit Report</label>
                <textarea
                  id="reportScope"
                  name="reportScope"
                  value={formData.reportScope}
                  onChange={handleChange}
                  rows="3"
                  placeholder="Enter scope of the audit report"
                />
              </div>
            </div>
          </section>
          )}

          {step === 1 && (
          <section className="form-section">
            <div className="section-header" style={{ marginBottom: '1rem' }}>
              <h2 className="section-title">Findings & Recommendations</h2>
              {!isEditMode && (
                <button type="button" className="btn-add" onClick={addFinding}>
                  + Add Another Finding
                </button>
              )}
            </div>

            {findings.map((finding, index) => (
              <div key={finding.id} className={`finding-card${removingIds[finding.id] ? ' is-removing' : ''}`}>
                <div className="finding-card-header">
                  <span className="finding-card-label">Finding {index + 1}</span>
                  {!isEditMode && findings.length > 1 && (
                    <button
                      type="button"
                      className="btn-remove"
                      onClick={() => requestRemoveFinding(finding.id)}
                      disabled={!!removingIds[finding.id]}
                    >
                      Remove Finding
                    </button>
                  )}
                </div>

                <div className="form-grid">
                  <div className="form-group full-width">
                    <label htmlFor={`findingTitle_${finding.id}`}>
                      Title of the Finding <span className="required">*</span>
                    </label>
                    <input
                      type="text"
                      id={`findingTitle_${finding.id}`}
                      value={finding.findingTitle}
                      onChange={(e) => handleFindingChange(finding.id, 'findingTitle', e.target.value)}
                      onBlur={() => handleFindingBlur(finding, index, 'findingTitle', finding.findingTitle)}
                      className={errors[`finding_${index}_title`] ? 'error' : ''}
                      placeholder="Enter finding title"
                    />
                    {errors[`finding_${index}_title`] && <span className="error-message">{errors[`finding_${index}_title`]}</span>}
                  </div>

                  <div className="form-group full-width">
                    <label htmlFor={`description_${finding.id}`}>
                      Description <span className="required">*</span>
                    </label>
                    <textarea
                      id={`description_${finding.id}`}
                      value={finding.description}
                      onChange={(e) => handleFindingChange(finding.id, 'description', e.target.value)}
                      onBlur={() => handleFindingBlur(finding, index, 'description', finding.description)}
                      rows="4"
                      className={errors[`finding_${index}_description`] ? 'error' : ''}
                      placeholder="Enter detailed description of the finding"
                    />
                    {errors[`finding_${index}_description`] && <span className="error-message">{errors[`finding_${index}_description`]}</span>}
                  </div>

                  <div className="form-group full-width">
                    <label htmlFor={`recommendation_${finding.id}`}>
                      Recommendation <span className="required">*</span>
                    </label>
                    <textarea
                      id={`recommendation_${finding.id}`}
                      value={finding.recommendation}
                      onChange={(e) => handleFindingChange(finding.id, 'recommendation', e.target.value)}
                      onBlur={() => handleFindingBlur(finding, index, 'recommendation', finding.recommendation)}
                      rows="4"
                      className={errors[`finding_${index}_recommendation`] ? 'error' : ''}
                      placeholder="Enter recommendation details"
                    />
                    {errors[`finding_${index}_recommendation`] && <span className="error-message">{errors[`finding_${index}_recommendation`]}</span>}
                  </div>

                  <div className="form-group full-width">
                    <label htmlFor={`recommendationDetail_${finding.id}`}>
                      Recommendation Detail (Short Explanation)
                    </label>
                    <textarea
                      id={`recommendationDetail_${finding.id}`}
                      value={finding.recommendationDetail}
                      onChange={(e) => handleFindingChange(finding.id, 'recommendationDetail', e.target.value)}
                      rows="2"
                      placeholder="Enter a short explanation of the recommendation"
                    />
                  </div>

                  <div className="form-group full-width">
                    <label htmlFor={`correctiveActions_${finding.id}`}>Corrective Actions</label>
                    <textarea
                      id={`correctiveActions_${finding.id}`}
                      value={finding.correctiveActions}
                      onChange={(e) => handleFindingChange(finding.id, 'correctiveActions', e.target.value)}
                      rows="3"
                      placeholder="Enter corrective actions to be taken"
                    />
                  </div>

                  <div className="form-group">
                    <label htmlFor={`deadline_${finding.id}`}>Deadline</label>
                    <input
                      type="date"
                      id={`deadline_${finding.id}`}
                      value={finding.deadline}
                      min={today}
                      onChange={(e) => handleFindingChange(finding.id, 'deadline', e.target.value)}
                      onBlur={() => handleFindingBlur(finding, index, 'deadline', finding.deadline)}
                      className={errors[`finding_${index}_deadline`] ? 'error' : ''}
                    />
                    {errors[`finding_${index}_deadline`] && (
                      <span className="error-message">{errors[`finding_${index}_deadline`]}</span>
                    )}
                  </div>

                  <div className="form-group full-width">
                    <label htmlFor={`responsibleStaff_${finding.id}`}>Responsible Auditor</label>
                    <input
                      type="text"
                      id={`responsibleStaff_${finding.id}`}
                      value={finding.responsibleStaff}
                      onChange={(e) => handleFindingChange(finding.id, 'responsibleStaff', e.target.value)}
                      placeholder="Enter responsible auditor name(s)"
                    />
                  </div>
                </div>

                <div className="form-group full-width" style={{ marginTop: '0.75rem' }}>
                  <label htmlFor={`supportingFiles_${finding.id}`}>Attachments</label>
                  <SupportingFilesUpload
                    id={`supportingFiles_${finding.id}`}
                    files={finding.supportingFiles || []}
                    onChange={(next) => handleFindingChange(finding.id, 'supportingFiles', next)}
                    disabled={loading}
                  />
                  <span className="field-hint" style={{ fontSize: '0.8rem', color: 'var(--color-text-muted)' }}>
                    Attach any number of supporting documents for this finding (evidence, photos, spreadsheets, emails, …).
                    Files are scanned for malware on upload — all file types are accepted.
                  </span>
                </div>
              </div>
            ))}

            <div className="form-grid" style={{ marginTop: '1rem' }}>
              <div className="form-group">
                <label htmlFor="recommendationType">
                  Recommendation Type <span className="required">*</span>
                </label>
                <select
                  id="recommendationType"
                  name="recommendationType"
                  value={formData.recommendationType}
                  onChange={handleChange}
                  onBlur={() => handleFieldBlur('recommendationType', formData.recommendationType)}
                  className={errors.recommendationType ? 'error' : ''}
                >
                  {recommendationTypes.map((type) => (
                    <option key={type.value} value={type.value}>
                      {type.label}
                    </option>
                  ))}
                </select>
                {errors.recommendationType && (
                  <span className="error-message">{errors.recommendationType}</span>
                )}
              </div>
            </div>
          </section>
          )}

          {step === 2 && (
          <section className="form-section">
            <h2 className="section-title">Common Implementation Details</h2>

            <div className="form-grid">
              <div className="form-group full-width">
                <label htmlFor="correctiveActions">Default Corrective Actions (Optional)</label>
                <textarea
                  id="correctiveActions"
                  name="correctiveActions"
                  value={formData.correctiveActions}
                  onChange={handleChange}
                  rows="4"
                  placeholder="Enter default corrective actions (can be overridden per finding)"
                />
              </div>

              <div className="form-group full-width">
                {errors.deadline && (
                  <span className="error-message">{errors.deadline}</span>
                )}
              </div>

              <div className="form-group full-width">
                <label htmlFor="attachment">
                  Final Audit Report {!isEditMode && <span className="required">*</span>}
                </label>
                <FinalReportUploader
                  value={formData.attachment}
                  onChange={handleReportFileSelect}
                  error={errors.attachment}
                  isEdit={isEditMode}
                  inputRef={fileInputRef}
                  disabled={loading}
                />
              </div>

              <div className="form-group full-width">
                <label htmlFor="attachmentDescription">Comment on Final Audit Report (Optional)</label>
                <textarea
                  id="attachmentDescription"
                  name="attachmentDescription"
                  value={formData.attachmentDescription || ''}
                  onChange={handleChange}
                  rows="3"
                  placeholder="Explain what was done or provide additional context"
                />
              </div>
            </div>
          </section>
          )}

          {step === 3 && (
          <section className="form-section">
            <h2 className="section-title">Follow-up</h2>

            <div className="form-grid">
              <div className="form-group">
                <label htmlFor="responsibleDepartment">
                  Responsible Department <span className="required">*</span>
                </label>
                <select
                  id="responsibleDepartment"
                  name="responsibleDepartment"
                  value={formData.responsibleDepartment}
                  onChange={handleChange}
                  onBlur={() => handleFieldBlur('responsibleDepartment', formData.responsibleDepartment)}
                  className={errors.responsibleDepartment ? 'error' : ''}
                >
                  <option value="">Select Department</option>
                  {departments.map((dept) => (
                    <option key={dept} value={dept}>
                      {dept}
                    </option>
                  ))}
                </select>
                {errors.responsibleDepartment && (
                  <span className="error-message">{errors.responsibleDepartment}</span>
                )}
              </div>

              {departmentHasDivisions(formData.responsibleDepartment) && (
                <div className="form-group">
                  <label htmlFor="responsibleDivision">
                    Responsible Division <span className="required">*</span>
                  </label>
                  <select
                    id="responsibleDivision"
                    name="responsibleDivision"
                    value={formData.responsibleDivision}
                    onChange={handleDivisionChange}
                    className={errors.responsibleDivision ? 'error' : ''}
                  >
                    <option value="">Select Division</option>
                    {getDivisionsForDepartment(formData.responsibleDepartment).map((division) => (
                      <option key={division} value={division}>
                        {division}
                      </option>
                    ))}
                    {formData.responsibleDivision && !getDivisionsForDepartment(formData.responsibleDepartment).includes(formData.responsibleDivision) && (
                      <option value={formData.responsibleDivision}>{formData.responsibleDivision}</option>
                    )}
                  </select>
                  {errors.responsibleDivision && (
                    <span className="error-message">{errors.responsibleDivision}</span>
                  )}
                </div>
              )}

              <div className="form-group">
                <label htmlFor="responsibleUnit">
                  Responsible Unit <span className="required">*</span>
                </label>
                <select
                  id="responsibleUnit"
                  name="responsibleUnit"
                  value={formData.responsibleUnit}
                  onChange={handleUnitChange}
                  disabled={!formData.responsibleDepartment || (departmentHasDivisions(formData.responsibleDepartment) && !formData.responsibleDivision)}
                  className={errors.responsibleUnit ? 'error' : ''}
                >
                  <option value="">Select Unit</option>
                  {getUnitOptionsFor(formData.responsibleDepartment, formData.responsibleDivision).map((unit) => (
                    <option key={unit} value={unit}>
                      {unit}
                    </option>
                  ))}
                  {formData.responsibleUnit && !getUnitOptionsFor(formData.responsibleDepartment, formData.responsibleDivision).includes(formData.responsibleUnit) && (
                    <option value={formData.responsibleUnit}>{formData.responsibleUnit}</option>
                  )}
                </select>
                {errors.responsibleUnit && (
                  <span className="error-message">{errors.responsibleUnit}</span>
                )}
              </div>

              {getSubOptionsForUnit(formData.responsibleUnit).length > 0 && (
                <div className="form-group">
                  <label htmlFor="responsibleSubUnit">
                    Responsible Team / Section <span className="required">*</span>
                  </label>
                  <select
                    id="responsibleSubUnit"
                    name="responsibleSubUnit"
                    value={formData.responsibleSubUnit}
                    onChange={handleSubUnitChange}
                  >
                    <option value="">Select Team / Section</option>
                    {getSubOptionsForUnit(formData.responsibleUnit).map((sub) => (
                      <option key={sub} value={sub}>
                        {sub}
                      </option>
                    ))}
                  </select>
                </div>
              )}

              <div className="form-group">
                <label htmlFor="implementationStatus">Implementation Status</label>
                <select
                  id="implementationStatus"
                  name="implementationStatus"
                  value={formData.implementationStatus}
                  onChange={handleChange}
                >
                  {implementationStatuses.map((status) => (
                    <option key={status} value={status}>
                      {status}
                    </option>
                  ))}
                </select>
              </div>

              {formData.implementationStatus !== previousImplementationStatus &&
                formData.implementationStatus !== 'Not Implemented' && (
                  <div className="form-group full-width">
                    <label htmlFor="implementationStatusJustification">
                      Justification for Status Change <span className="required">*</span>
                    </label>
                    <textarea
                      id="implementationStatusJustification"
                      name="implementationStatusJustification"
                      value={formData.implementationStatusJustification}
                      onChange={handleChange}
                      rows="3"
                      className={errors.implementationStatusJustification ? 'error' : ''}
                      placeholder="Please provide a justification for changing the implementation status"
                    />
                    {errors.implementationStatusJustification && (
                      <span className="error-message">{errors.implementationStatusJustification}</span>
                    )}
                  </div>
                )}

              <div className="form-group full-width">
                <div className="section-header" style={{ marginBottom: '0.5rem' }}>
                  <label>Auditor(s) Responsible for Follow-up <span className="required">*</span></label>
                  <button type="button" className="btn-add" onClick={() => addListItem(setAuditorFollowUpList)}>
                    + Add Auditor
                  </button>
                </div>
                {auditorFollowUpList.map((auditor, index) => (
                  <div key={auditor.id} className={`activity-item${removingIds[auditor.id] ? ' is-removing' : ''}`} style={{ marginBottom: '0.5rem' }}>
                    <span className="activity-grip" aria-hidden="true">
                      <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor">
                        <circle cx="8" cy="6" r="1.7" /><circle cx="16" cy="6" r="1.7" />
                        <circle cx="8" cy="12" r="1.7" /><circle cx="16" cy="12" r="1.7" />
                        <circle cx="8" cy="18" r="1.7" /><circle cx="16" cy="18" r="1.7" />
                      </svg>
                    </span>
                    <div className="activity-number">{index + 1}</div>
                    <input
                      type="text"
                      value={auditor.value}
                      onChange={(e) => updateListItem(setAuditorFollowUpList, auditor.id, e.target.value)}
                      onBlur={() => handleListFieldBlur(auditorFollowUpList, 'auditorFollowUp')}
                      placeholder="Enter auditor name"
                      className={`activity-input ${errors.auditorFollowUp && index === 0 ? 'error' : ''}`}
                    />
                    {auditorFollowUpList.length > 1 && (
                      <button
                        type="button"
                        className="btn-row-remove"
                        onClick={() => requestRemoveListItem(setAuditorFollowUpList, auditor.id)}
                        disabled={!!removingIds[auditor.id]}
                        aria-label={`Remove auditor ${index + 1}`}
                        title="Remove"
                      >
                        <CloseIcon />
                      </button>
                    )}
                  </div>
                ))}
                {errors.auditorFollowUp && (
                  <span className="error-message">{errors.auditorFollowUp}</span>
                )}
              </div>
            </div>

            {/* Read-only recap of the key values collected across the steps */}
            <div className="review-summary">
              <h3 className="review-summary-title">Final Review Summary</h3>
              <div className="review-summary-grid">
                <div className="review-summary-item">
                  <span>Audit Team</span>
                  <strong>{auditTeams.filter((t) => t.value.trim()).map((t) => {
                    const value = t.value.trim();
                    const auditor = auditorOptions.find((option) => option.email === value
                      || option.fullName === value || option.userId === value);
                    return auditor?.fullName || auditor?.userId || value;
                  }).join(', ') || '—'}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Audit Type</span>
                  <strong>{formData.auditType || '—'}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Report Title</span>
                  <strong>{formData.reportTitle || '—'}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Findings</span>
                  <strong>{findings.length}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Recommendation Type</span>
                  <strong>{formData.recommendationType || '—'}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Responsible Department</span>
                  <strong>{[formData.responsibleDepartment, formData.responsibleDivision, formData.responsibleUnit, formData.responsibleSubUnit].filter(Boolean).join(' - ') || 'Not set'}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Implementation Status</span>
                  <strong>{formData.implementationStatus || '—'}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Overall Deadline</span>
                  <strong>{formData.deadline
                    ? new Date(formData.deadline).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' })
                    : '—'}</strong>
                </div>
                <div className="review-summary-item">
                  <span>Responsible Auditors</span>
                  <strong>{auditorFollowUpList.filter((a) => a.value.trim()).map((a) => a.value.trim()).join(', ') || '—'}</strong>
                </div>
              </div>
              <p className="review-summary-note">
                Review your entries above. Click Back to edit an earlier step, or press{' '}
                {isEditMode ? 'Submit for Validation' : 'Submit'} to send the recommendation.
              </p>
            </div>
          </section>
          )}
        </form>
        </FormWizard>

        {/* Sticky action bar — always visible, acts as the wizard's step nav */}
        <div className="form-actions">
          <button type="button" className="btn-cancel" onClick={() => navigate('/home')}>
            Cancel
          </button>
          <div className="form-actions-buttons">
            {step > 0 && (
              <button
                type="button"
                className="btn-secondary"
                onClick={handleBack}
                disabled={loading}
              >
                Back
              </button>
            )}
            <button
              type="button"
              className="btn-secondary"
              onClick={(e) => handleSubmit(e, 'save')}
              disabled={loading}
            >
              {loading ? 'Saving...' : 'Save Draft'}
            </button>
            {step < WIZARD_STEPS.length - 1 ? (
              <button
                type="button"
                className={`btn-submit form-wizard-next${isStepValid ? ' is-ready' : ''}`}
                onClick={handleNext}
                disabled={loading || !isStepValid}
              >
                {isStepValid && (
                  <svg
                    className="ready-check"
                    width="14"
                    height="14"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="3"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    aria-hidden="true"
                  >
                    <polyline points="20 6 9 17 4 12" />
                  </svg>
                )}
                {isStepValid ? 'Ready — Next' : 'Next'}
              </button>
            ) : (
              <button
                type="button"
                className="btn-submit"
                onClick={(e) => handleSubmit(e, 'submit')}
                disabled={loading}
              >
                {loading ? 'Submitting...' : isEditMode ? 'Submit for Validation' : 'Submit'}
              </button>
            )}
          </div>
        </div>
      </main>

      <footer className="audit-entry-footer">
        <p>&copy; 2026 Rwanda Revenue Authority - Internal Audit and Integrity Department</p>
      </footer>
    </div>
    </Navbar>
  );
};

export default AuditEntry;

