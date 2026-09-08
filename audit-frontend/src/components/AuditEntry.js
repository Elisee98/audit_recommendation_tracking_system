import React, { useState, useEffect, useRef, useMemo } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { auditRecommendationService, evidenceService } from '../services/api';
import { canCreateRecommendation, getUserRole, ROLES } from '../utils/roleUtils';
import {
  RECOMMENDATION_DEPARTMENTS,
  hasDivisions,
  getDepartmentDivisions,
  getDepartmentUnits,
  getDivisionUnits,
} from '../utils/departments';
import Toast, { useToast } from './Toast';
import Navbar from './Navbar';
import SupportingFilesUpload, { uploadSupportingFiles } from './SupportingFilesUpload';
import './AuditEntry.css';

// Standard "Type of Audit Carried Out" options. Any legacy value found on an
// existing record is appended to the list dynamically so it is never lost.
const AUDIT_TYPES = ['IT Audit', 'Performance Audit', 'Compliance Audit'];
const OTHER_AUDIT_TYPE = '__other_audit_type__';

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

  const initRole = getUserRole();
  const [formData, setFormData] = useState({
    auditTeam: '',
    auditType: '',
    auditEngagementTitle: '',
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
    responsibleStaff: '',
    implementationStatus: 'Pending',
    implementationStatusJustification: '',
    auditorFollowUp: '',
    recommendationType: (initRole === ROLES.QMS_AUDITOR || initRole === ROLES.TEAM_LEADER_QMS) ? 'QMS/IA' : 'IA',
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
  const [responsibleStaffList, setResponsibleStaffList] = useState([{ id: Date.now(), value: '' }]);
  const [auditorFollowUpList, setAuditorFollowUpList] = useState([{ id: Date.now(), value: '' }]);
  const { toasts, showToast, removeToast } = useToast();
  const [errors, setErrors] = useState({});
  const today = new Date().toISOString().split('T')[0];
  const [loading, setLoading] = useState(false);
  const [loadingData, setLoadingData] = useState(isEditMode); // true while fetching existing rec
  const [userRole, setUserRole] = useState(() => getUserRole());
  const [previousImplementationStatus, setPreviousImplementationStatus] = useState('Pending');
  const [linkedEvidenceIds, setLinkedEvidenceIds] = useState([]);
  const [pendingStandaloneEvidence, setPendingStandaloneEvidence] = useState([]);
  const [loadingStandaloneEvidence, setLoadingStandaloneEvidence] = useState(false);

  // Helpers for multi-entry list fields
  const addListItem = (setter) => setter((prev) => [...prev, { id: Date.now(), value: '' }]);
  const removeListItem = (setter, itemId) => setter((prev) => prev.filter((item) => item.id !== itemId));
  const updateListItem = (setter, itemId, value) =>
    setter((prev) => prev.map((item) => (item.id === itemId ? { ...item, value } : item)));

  const recommendationTypes = useMemo(() => {
    if (userRole === ROLES.TEAM_LEADER_QMS || userRole === ROLES.QMS_AUDITOR) {
      return [
        { value: 'QMS/IA', label: 'Internal QMS (QMS/IA)' },
        { value: 'QMS/EA', label: 'External QMS (QMS/EA)' },
      ];
    }
    return [
      { value: 'IA', label: 'Internal Audit (IA)' },
      { value: 'EA', label: 'External Audit (EA)' },
    ];
  }, [userRole]);

  // Appends a legacy/custom auditType value to the standard options so editing
  // an old record never drops its original value.
  const auditTypeOptions = useMemo(() => {
    const list = [...AUDIT_TYPES];
    const current = formData.auditType || '';
    if (current && !list.includes(current)) list.push(current);
    return list;
  }, [formData.auditType]);

  useEffect(() => {
    const role = getUserRole();
    setUserRole(role);

    // In create mode, only auditors/admins can access
    if (!isEditMode && (role === ROLES.TEAM_LEADER_QMS || role === ROLES.QMS_AUDITOR)) {
      setFormData((prev) => ({
        ...prev,
        recommendationType:
          prev.recommendationType === 'IA' || prev.recommendationType === 'EA' ? 'QMS/IA' : prev.recommendationType,
      }));
    }
    if (!isEditMode && role && !canCreateRecommendation(role)) {
      navigate('/home');
    }
  }, [navigate, isEditMode]);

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
          auditEngagementTitle: rec.auditEngagementTitle || '',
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
          responsibleUnit: rec.responsibleUnit || '',
          responsibleStaff: rec.responsibleStaff || '',
          implementationStatus: rec.implementationStatus || 'Pending',
          implementationStatusJustification: '',
          auditorFollowUp: rec.auditorFollowUp || '',
          recommendationType: rec.recommendationType || 'IA',
        });
        setAuditTypeSelect(rec.auditType || '');
        setPreviousImplementationStatus(rec.implementationStatus || 'Pending');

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
        auditTypeSelect, customAuditType,
      }));
    } catch { /* ignore (e.g. storage full) */ }
  }, [isEditMode, formData, findings, activities, auditTeams, responsibleStaffList, auditorFollowUpList, auditTypeSelect, customAuditType]);

  const implementationStatuses = [
    'Pending',
    'In Progress',
    'Partially Implemented',
    'Fully Implemented',
    'Not Implemented',
    'Not Applicable',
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

  // Department change: reset downstream division/unit selections.
  const handleDepartmentChange = (e) => {
    const value = e.target.value;
    setFormData((prev) => ({
      ...prev,
      responsibleDepartment: value,
      responsibleDivision: '',
      responsibleUnit: '',
    }));
    setErrors((prev) => ({ ...prev, responsibleDepartment: '', responsibleDivision: '', responsibleUnit: '' }));
  };

  // Division change: reset the unit selection that belongs to it.
  const handleDivisionChange = (e) => {
    const value = e.target.value;
    setFormData((prev) => ({
      ...prev,
      responsibleDivision: value,
      responsibleUnit: '',
    }));
    setErrors((prev) => ({ ...prev, responsibleDivision: '', responsibleUnit: '' }));
  };

  const handleUnitChange = (e) => {
    const value = e.target.value;
    setFormData((prev) => ({ ...prev, responsibleUnit: value }));
    setErrors((prev) => ({ ...prev, responsibleUnit: '' }));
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

  const handleActivityChange = (id, value) => {
    setActivities((prev) =>
      prev.map((act) => (act.id === id ? { ...act, activity: value } : act))
    );
  };

  const addActivity = () => {
    setActivities((prev) => [...prev, { id: Date.now(), activity: '' }]);
  };

  const removeActivity = (id) => {
    setActivities((prev) => prev.filter((act) => act.id !== id));
  };

  const validateRequiredFields = (isSubmit = false) => {
    if (!isSubmit) {
      return {};
    }
    const newErrors = {};
    const teamsValid = auditTeams.some((t) => t.value.trim() !== '');
    if (!teamsValid) newErrors.auditTeam = 'At least one audit team is required';
    if (!formData.auditType?.trim()) newErrors.auditType = 'Required';
    if (!formData.reportTitle?.trim()) newErrors.reportTitle = 'Required';
    if (!formData.recommendationType?.trim()) newErrors.recommendationType = 'Required';
    if (!formData.responsibleDepartment?.trim()) newErrors.responsibleDepartment = 'Required';
    else if (hasDivisions(formData.responsibleDepartment)) {
      if (!formData.responsibleDivision?.trim()) newErrors.responsibleDivision = 'Required';
      else if (!formData.responsibleUnit?.trim()) newErrors.responsibleUnit = 'Required';
    } else if (!formData.responsibleUnit?.trim()) {
      newErrors.responsibleUnit = 'Required';
    }

    // An implementation deadline is required — either the overall one or at least one per finding.
    const hasAnyDeadline = Boolean(formData.deadline) || findings.some((f) => f.deadline);
    if (!hasAnyDeadline) {
      newErrors.deadline = 'Set an implementation deadline (overall, or on a finding)';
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
      formData.implementationStatus !== 'Pending' &&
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
        responsibleUnit: baseFormData.responsibleUnit,
        responsibleStaff: [
          ...findings.map((f) => (f.responsibleStaff || '').trim()).filter(Boolean),
          ...responsibleStaffList.filter((s) => s.value.trim() !== '').map((s) => s.value.trim()),
        ].join('; '),
        auditTeam: auditTeams.filter((t) => t.value.trim() !== '').map((t) => t.value.trim()).join('; '),
        auditorFollowUp: auditorFollowUpList.filter((a) => a.value.trim() !== '').map((a) => a.value.trim()).join('; '),
        activities: activities.filter((a) => a.activity.trim() !== '').map((a) => a.activity),
        workflowStatus: isSubmit ? 'SUBMITTED_FOR_VALIDATION' : 'DRAFT',
        linkedEvidenceIds: linkedEvidenceIds.length > 0 ? linkedEvidenceIds : undefined,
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
        <form onSubmit={handleSubmit} className="audit-entry-form">
          {/* Basic Information Section */}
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
                  <div key={team.id} className="activity-item" style={{ marginBottom: '0.5rem' }}>
                    <div className="activity-number">{index + 1}</div>
                    <input
                      type="text"
                      value={team.value}
                      onChange={(e) => updateListItem(setAuditTeams, team.id, e.target.value)}
                      placeholder="Enter audit team name"
                      className={`activity-input ${errors.auditTeam && index === 0 ? 'error' : ''}`}
                    />
                    {auditTeams.length > 1 && (
                      <button
                        type="button"
                        className="btn-remove"
                        onClick={() => removeListItem(setAuditTeams, team.id)}
                      >
                        Remove
                      </button>
                    )}
                  </div>
                ))}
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
                <label htmlFor="auditEngagementTitle">
                  Audit Engagement Title
                </label>
                <input
                  type="text"
                  id="auditEngagementTitle"
                  name="auditEngagementTitle"
                  value={formData.auditEngagementTitle}
                  onChange={handleChange}
                  placeholder="Enter audit engagement title"
                />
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

          {/* Finding and Recommendation Section */}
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
              <div key={finding.id} className="finding-card" style={{ marginBottom: '1.5rem', padding: '1rem', border: '1px solid var(--color-border)', borderRadius: '8px' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem' }}>
                  {!isEditMode && findings.length > 1 && (
                    <button type="button" className="btn-remove" onClick={() => removeFinding(finding.id)}>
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
                      className={errors[`finding_${index}_deadline`] ? 'error' : ''}
                    />
                    {errors[`finding_${index}_deadline`] && (
                      <span className="error-message">{errors[`finding_${index}_deadline`]}</span>
                    )}
                  </div>

                  <div className="form-group full-width">
                    <label htmlFor={`responsibleStaff_${finding.id}`}>Responsible Staff</label>
                    <input
                      type="text"
                      id={`responsibleStaff_${finding.id}`}
                      value={finding.responsibleStaff}
                      onChange={(e) => handleFindingChange(finding.id, 'responsibleStaff', e.target.value)}
                      placeholder="Enter responsible staff name(s)"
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

          {/* Implementation Details Section */}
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

              <div className="form-group">
                <label htmlFor="deadline">Initial Implementation Deadline (overall)</label>
                <input
                  type="date"
                  id="deadline"
                  name="deadline"
                  value={formData.deadline}
                  min={today}
                  onChange={handleChange}
                  className={errors.deadline ? 'error' : ''}
                />
                {errors.deadline && <span className="error-message">{errors.deadline}</span>}
                <span className="field-hint" style={{ fontSize: '0.8rem', color: 'var(--color-text-muted)' }}>
                  The date by which <strong>all</strong> findings should be implemented. Saved as the recommendation's
                  Initial Implementation Deadline. Each finding can still have its own deadline above.
                </span>
              </div>

              <div className="form-group full-width">
                <label htmlFor="attachment">
                  Final Audit Report {!isEditMode && <span className="required">*</span>}
                </label>
                <input
                  ref={fileInputRef}
                  type="file"
                  id="attachment"
                  name="attachment"
                  onChange={(e) => {
                    const f = e.target.files[0];
                    if (f && f.size > 50 * 1024 * 1024) {
                      setErrors((prev) => ({ ...prev, attachment: 'File exceeds the 50 MB limit. Please compress or split the report.' }));
                      e.target.value = '';
                      return;
                    }
                    setErrors((prev) => ({ ...prev, attachment: '' }));
                    setFormData((prev) => ({ ...prev, attachment: f }));
                  }}
                  className={`file-input ${errors.attachment ? 'error' : ''}`}
                />
                {isEditMode && (
                  <span className="field-hint" style={{ fontSize: '0.8rem', color: 'var(--color-text-muted)' }}>
                    Leave blank to keep the existing report. Select a file only to replace it.
                  </span>
                )}
                {errors.attachment && <span className="error-message">{errors.attachment}</span>}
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

              <div className="form-group">
                <label htmlFor="responsibleDepartment">
                  Responsible Department <span className="required">*</span>
                </label>
                <select
                  id="responsibleDepartment"
                  name="responsibleDepartment"
                  value={formData.responsibleDepartment}
                  onChange={handleDepartmentChange}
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

              <div className="form-group">
                <label htmlFor="responsibleDivision">
                  Responsible Division {hasDivisions(formData.responsibleDepartment) && <span className="required">*</span>}
                </label>
                <select
                  id="responsibleDivision"
                  name="responsibleDivision"
                  value={formData.responsibleDivision}
                  onChange={handleDivisionChange}
                  disabled={!formData.responsibleDepartment || !hasDivisions(formData.responsibleDepartment)}
                  className={errors.responsibleDivision ? 'error' : ''}
                >
                  <option value="">
                    {hasDivisions(formData.responsibleDepartment)
                      ? 'Select Division'
                      : 'No division level for this department'}
                  </option>
                  {getDepartmentDivisions(formData.responsibleDepartment).map((div) => (
                    <option key={div.name} value={div.name}>
                      {div.name}
                    </option>
                  ))}
                </select>
                {errors.responsibleDivision && (
                  <span className="error-message">{errors.responsibleDivision}</span>
                )}
              </div>

              <div className="form-group">
                <label htmlFor="responsibleUnit">
                  Responsible Unit <span className="required">*</span>
                </label>
                <select
                  id="responsibleUnit"
                  name="responsibleUnit"
                  value={formData.responsibleUnit}
                  onChange={handleUnitChange}
                  disabled={!formData.responsibleDepartment}
                  className={errors.responsibleUnit ? 'error' : ''}
                >
                  <option value="">Select Unit</option>
                  {hasDivisions(formData.responsibleDepartment)
                    ? getDivisionUnits(formData.responsibleDepartment, formData.responsibleDivision).map((unit) => (
                        <option key={unit} value={unit}>
                          {unit}
                        </option>
                      ))
                    : getDepartmentUnits(formData.responsibleDepartment).map((unit) => (
                        <option key={unit} value={unit}>
                          {unit}
                        </option>
                      ))}
                </select>
                {errors.responsibleUnit && (
                  <span className="error-message">{errors.responsibleUnit}</span>
                )}
              </div>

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
                formData.implementationStatus !== 'Pending' && (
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
                  <div key={auditor.id} className="activity-item" style={{ marginBottom: '0.5rem' }}>
                    <div className="activity-number">{index + 1}</div>
                    <input
                      type="text"
                      value={auditor.value}
                      onChange={(e) => updateListItem(setAuditorFollowUpList, auditor.id, e.target.value)}
                      placeholder="Enter auditor name"
                      className="activity-input"
                    />
                    {auditorFollowUpList.length > 1 && (
                      <button
                        type="button"
                        className="btn-remove"
                        onClick={() => removeListItem(setAuditorFollowUpList, auditor.id)}
                      >
                        Remove
                      </button>
                    )}
                  </div>
                ))}
                {errors.auditorFollowUp && (
                  <span className="error-message">{errors.auditorFollowUp}</span>
                )}
              </div>
            </div>
          </section>

          {/* Form Actions */}
          <div className="form-actions">
            <button type="button" className="btn-cancel" onClick={() => navigate('/home')}>
              Cancel
            </button>
            <button
              type="button"
              className="btn-secondary"
              onClick={(e) => handleSubmit(e, 'save')}
              disabled={loading}
            >
              {loading ? 'Saving...' : 'Save Draft'}
            </button>
            {!isEditMode && (
              <button
                type="button"
                className="btn-submit"
                onClick={(e) => handleSubmit(e, 'submit')}
                disabled={loading}
              >
                {loading ? 'Submitting...' : 'Submit'}
              </button>
            )}
            {isEditMode && (
              <button
                type="button"
                className="btn-submit"
                onClick={(e) => handleSubmit(e, 'submit')}
                disabled={loading}
              >
                {loading ? 'Submitting...' : 'Submit for Validation'}
              </button>
            )}
          </div>
        </form>
      </main>

      <footer className="audit-entry-footer">
        <p>&copy; 2026 Rwanda Revenue Authority - Internal Audit and Integrity Department</p>
      </footer>
    </div>
    </Navbar>
  );
};

export default AuditEntry;

