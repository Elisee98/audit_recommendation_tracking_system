// Canonical list of RRA departments used for reassignment, filtering, and the
// recommendation "Responsible Department" picker.
export const ALL_DEPARTMENTS = [
  'Commissioner General Office (CG Office)',
  'Domestic Taxes Department (DTD)',
  'Customs Services Department (CSD)',
  'Finance Department (FIND)',
  'Information Technology & Digital Transformation Department (ITDTD)',
  'Legal Services and Board Affairs Department (LSBAD)',
  'Strategy and Risk Analysis Department (SRAD)',
  'Internal audit and Integrity Department (IAID)',
  'Administration and Logistics Division (ALD)',
  'Human Resource (HR)',
  'Strategic Intelligence and Investigation Division (SIID)',
  'Taxpayer Service and Communication Division (TPS)',
  'Taxpayer Audit Division (TAD)',
  'Provincial and Decentralized Revenue Division (PDRD)',
  'Debt Management Division (DMD)',
  'Registration, filing and Payment Division (RFPD)',
  'Tax Control and Operational Support Division (TCOSD)',
  'Customs Operations Divisions (COD)',
  'Customs Operations Support Division (COSD)',
  'Single Project Implementation Unit (SPIU)',
  'Compliance Risk Analysis and Data Analytics Division (CRADAD)',
  'Planning, Research and Statistics Division (PRSD)',
  'Revenue Accounting Division (RAD)',
];

// Single source of truth for the Department → Unit list.
// Everyone (signup, recommendation form, director review, login, reassign)
// reads from this map, keyed by the ALL_DEPARTMENTS names.
//
// NOTE: SPIU currently has no units, so its entry is intentionally an empty
// list. The recommendation form falls back to a generic "Not Applicable"
// option so a required-unit submission is never blocked. When SPIU units are
// provided later, simply add them to the array below.
export const DEPARTMENT_SUBUNITS = {
  'Domestic Taxes Department (DTD)': [
    'International Taxation Unit',
    'Sector & Comprehensive Audits Unit',
    'Issue, Refund and Excise Audit Unit',
    'Northern Province',
    'Southern Province',
    'Eastern Province',
    'Western Province',
    'LGT Registration, Filing and Payment Unit',
    'LGT Audit and Debt Management Unit',
    'Tax Account Management Unit',
    'Debt Recovery Unit',
    'Taxpayer Registration Unit',
    'Filing and Payment Unit',
    'Motor Vehicle Services Unit',
    'Compliance Monitoring Unit',
    'Customer Support Unit',
    'Performance Management and Business Analysis Unit',
  ],
  'Customs Services Department (CSD)': [
    'Border Management Unit',
    'Central Customs Operations Unit',
    'Single Customs Unit',
    'Legal Affairs Unit',
    'Operational Analysis and Support Unit',
    'PCA and Debt Management Unit',
  ],
  'Finance Department (FIND)': [
    'Treasury and Non-Treasury Revenue Accounting Unit',
    'Decentralized Tax Accounting Unit',
    'Entity Financial Management Unit',
    'Business Analysis and Reporting Team',
  ],
  'Information Technology & Digital Transformation Department (ITDTD)': [
    'IT Infrastructure Unit',
    'IT Application Unit',
    'IT Support & Service Desk Unit',
    'Digital Transformation & Cybersecurity Unit',
  ],
  'Legal Services and Board Affairs Department (LSBAD)': [
    'Legal Advisory Unit',
    'Appeal and Amicable Settlement Unit',
    'Litigation Unit',
    'Exchange of Information Unit',
  ],
  'Strategy and Risk Analysis Department (SRAD)': [
    'Compliance Improvement Planning & Corporate Risk Unit',
    'Compliance Risk Analysis Unit',
    'Data Science Unit',
    'Planning, Monitoring, and Evaluation Unit',
    'Research, Policy Analysis and Statistics Unit',
  ],
  'Administration and Logistics Division (ALD)': [
    'Asset and Logistics Management Unit',
  ],
  'Human Resource (HR)': [
    'People Management Unit',
    'People Development Unit',
  ],
  'Strategic Intelligence and Investigation Division (SIID)': [
    'Intelligence Unit',
    'Surveillance Unit',
  ],
  'Taxpayer Service and Communication Division (TPS)': [
    'Customer Service Unit',
    'Communication and Taxpayer Education Unit',
  ],
  'Taxpayer Audit Division (TAD)': [
    'International Taxation Unit',
    'Sector & Comprehensive Audits Unit',
    'Issue, Refund and Excise Audit Unit',
  ],
  'Provincial and Decentralized Revenue Division (PDRD)': [
    'Northern Province Coordination Unit',
    'Southern Province Coordination Unit',
    'Eastern Province Coordination Unit',
    'Western Province Coordination Unit',
    'LGT Registration, Filing and Payment Unit',
    'LGT Audit and Debt Management Unit',
  ],
  'Debt Management Division (DMD)': [
    'Tax Account Management Unit',
    'Debt Recovery Unit',
  ],
  'Registration, filing and Payment Division (RFPD)': [
    'Taxpayer Registration Unit',
    'Filing and Payment Unit',
    'Motor Vehicle Services Unit',
  ],
  'Tax Control and Operational Support Division (TCOSD)': [
    'Compliance Monitoring Unit',
    'Customer Support Unit',
    'Performance Management and Business Analysis Unit',
  ],
  'Customs Operations Divisions (COD)': [
    'Border Management Unit',
    'Central Customs Operations Unit',
    'Single Customs Unit',
  ],
  'Customs Operations Support Division (COSD)': [
    'Legal Affairs Unit',
    'Operational Analysis and Support Unit',
    'PCA and Debt Management Unit',
  ],
  'Internal audit and Integrity Department (IAID)': [
    'Internal Audit Unit',
    'Integrity and Investigation Unit',
  ],
  'Single Project Implementation Unit (SPIU)': [],
  'Compliance Risk Analysis and Data Analytics Division (CRADAD)': [
    'Compliance Improvement Planning & Corporate Risk Unit',
    'Compliance Risk Analysis Unit',
    'Data Science Unit',
  ],
  'Planning, Research and Statistics Division (PRSD)': [
    'Planning, Monitoring, and Evaluation Unit',
    'Research, Policy Analysis and Statistics Unit',
  ],
  'Revenue Accounting Division (RAD)': [
    'Treasury and Non-Treasury Revenue Accounting Unit',
    'Decentralized Tax Accounting Unit',
    'Entity Financial Management Unit',
  ],
};

/** Returns the list of sub-units for a department, or an empty array if none. */
export const getSubUnitsForDepartment = (department) => {
  if (!department) return [];
  return DEPARTMENT_SUBUNITS[department] || [];
};

/**
 * Units offered on the recommendation form. Departments that are valid
 * recipients but currently have no units (e.g. SPIU) still give a single
 * generic option, so the required Responsible Unit never blocks submission.
 */
export const getSelectableUnits = (department) => {
  const units = getSubUnitsForDepartment(department);
  return units.length > 0 ? units : ['Not Applicable'];
};

export const COMMISSIONER_GENERAL_DEPARTMENT = 'Commissioner General Office (CG Office)';
export const INTERNAL_AUDIT_DEPARTMENT = 'Internal audit and Integrity Department (IAID)';

export const INTERNAL_AUDIT_ROLES = [
  'INTERNAL_AUDITOR',
  'QMS_AUDITOR',
  'DIRECTOR_IA',
  'TEAM_LEADER_QMS',
  'DEPARTMENTAL_STAFF',
];

// Departmental leadership roles (Access Matrix) for operating departments/divisions/units.
export const DEPARTMENTAL_LEADERSHIP_ROLES = [
  'DIRECTOR',
  'ASSISTANT_COMMISSIONER',
  'COMMISSIONER',
];

/** Roles that an administrator may assign for the selected department. */
export const rolesForDepartment = (department) => {
  if (!department) return [];
  if (department === INTERNAL_AUDIT_DEPARTMENT) return INTERNAL_AUDIT_ROLES;
  if (department === COMMISSIONER_GENERAL_DEPARTMENT) return ['COMMISSIONER_GENERAL'];
  return [...DEPARTMENTAL_LEADERSHIP_ROLES, 'DEPARTMENTAL_STAFF'];
};

/** Automatically select a role when the department has exactly one valid role. */
export const defaultRoleForDepartment = (department) => {
  const roles = rolesForDepartment(department);
  return roles.length === 1 ? roles[0] : '';
};

// ---------------------------------------------------------------------------
// Recommendation "Responsible Department" picker.
// Every department may receive a recommendation, so the picker offers the full
// ALL_DEPARTMENTS list EXCEPT the Commissioner General Office (CG Office),
// which is the audit team / management office rather than a recipient.
// ---------------------------------------------------------------------------

/** Departments shown in the recommendation "Responsible Department" picker. */
export const RECOMMENDATION_DEPARTMENTS = ALL_DEPARTMENTS.filter(
  (d) => d !== COMMISSIONER_GENERAL_DEPARTMENT
);

// ═══════════════════════════════════════════════════════════════════
//  Department -> Division -> Unit hierarchy
// ═══════════════════════════════════════════════════════════════════
// Authoritative RRA structure for the departments that are split into
// divisions. Departments NOT listed here keep the flat
// DEPARTMENT_SUBUNITS list above (units only, no division level).
//
// Level 3 is the unit. A few PDRD units additionally expose level 4
// (province -> district team, or LGT unit -> section) via UNIT_SUB_OPTIONS.
// -------------------------------------------------------------------

export const DEPARTMENT_DIVISIONS = {
  'Finance Department (FIND)': {
    'Revenue Accounting Division (RAD)': [
      'Treasury and Non-Treasury Revenue Accounting Unit',
      'Decentralized Tax Accounting Unit',
    ],
    'Business Analysis and Reporting Team': [
      'Entity Financial Management Unit',
    ],
  },
  'Strategy and Risk Analysis Department (SRAD)': {
    'Planning, Research and Statistics Division (PRSD)': [
      'Planning, Monitoring and Evaluation Unit',
      'Research, Policy Analysis and Statistics Unit',
    ],
    'Compliance Risk Analysis and Data Analytics Division (CRADAD)': [
      'Compliance Improvement Planning & Corporate Risk Unit',
      'Compliance Risk Analysis Unit',
      'Data Science Unit',
    ],
  },
  'Customs Services Department (CSD)': {
    'Customs Operations Division (COD)': [
      'Border Management Unit',
      'Central Customs Operations Unit',
      'Single Customs Unit',
    ],
    'Customs Support Division (COSD)': [
      'Legal Affairs Unit',
      'Operational Analysis and Support Unit',
      'PCA and Debt Management Unit',
    ],
  },
  'Domestic Taxes Department (DTD)': {
    'Taxpayer Audit Division (TAD)': [
      'International Taxation Unit',
      'Sector & Comprehensive Audits Unit',
      'Issue, Refund and Excise Audit Unit',
    ],
    'Registration, filing and Payment Division (RFPD)': [
      'Taxpayer Registration Unit',
      'Filing and Payment Unit',
      'Motor Vehicle Services Unit',
    ],
    'Debt Management Division (DMD)': [
      'Tax Account Management Unit',
      'Debt Recovery Unit',
    ],
    'Provincial and Decentralized Revenue Division (PDRD)': [
      'Northern Province Coordination Unit',
      'Southern Province Coordination Unit',
      'Eastern Province Coordination Unit',
      'Western Province Coordination Unit',
      'LGT Registration, Filing and Payment Unit',
      'LGT Audit and Debt Management Unit',
    ],
    'Tax Control and Operational Support Division (TCOSD)': [
      'Compliance Monitoring Unit',
      'Customer Support Unit',
      'Performance Management and Business Analysis Unit',
    ],
  },
};

// Optional level 4: province coordination units expand into district
// teams, the two LGT units into sections.
export const UNIT_SUB_OPTIONS = {
  'Northern Province Coordination Unit': ['Burera Team', 'Gakenke Team', 'Gicumbi Team', 'Musanze Team', 'Rulindo Team'],
  'Southern Province Coordination Unit': ['Gisagara Team', 'Huye Team', 'Kamonyi Team', 'Muhanga Team', 'Nyamagabe Team', 'Nyanza Team', 'Nyaruguru Team', 'Ruhango Team'],
  'Eastern Province Coordination Unit': ['Bugesera Team', 'Gatsibo Team', 'Kayonza Team', 'Kirehe Team', 'Ngoma Team', 'Nyagatare Team', 'Rwamagana Team'],
  'Western Province Coordination Unit': ['Karongi Team', 'Ngororero Team', 'Nyabihu Team', 'Nyamasheke Team', 'Rubavu Team', 'Rusizi Team', 'Rutsiro Team'],
  'LGT Registration, Filing and Payment Unit': ['Taxpayer Registration Section', 'Filing and Payment Section'],
  'LGT Audit and Debt Management Unit': ['Tax Audit Section', 'Debt Management Section'],
};

/** Divisions of a department ([] when the department has units only). */
export const getDivisionsForDepartment = (department) =>
  Object.keys(DEPARTMENT_DIVISIONS[department] || {});

/** True when the department is split into divisions. */
export const departmentHasDivisions = (department) =>
  getDivisionsForDepartment(department).length > 0;

/** Units of one division ([] when the pair is unknown). */
export const getUnitsForDivision = (department, division) =>
  (DEPARTMENT_DIVISIONS[department] || {})[division] || [];

/**
 * Level-3 options of the cascade.
 * - department with divisions  -> units of the selected division ([] until one is chosen)
 * - department with units only -> its flat DEPARTMENT_SUBUNITS list
 * Unit-less departments still get a single "Not Applicable" option so a
 * required unit never blocks submission (same rule as getSelectableUnits).
 */
export const getUnitOptionsFor = (department, division) => {
  if (!department) return [];
  if (departmentHasDivisions(department)) {
    if (!division) return [];
    const units = getUnitsForDivision(department, division);
    return units.length > 0 ? units : ['Not Applicable'];
  }
  return getSelectableUnits(department);
};

/** Optional level-4 options (province -> team, LGT unit -> section). */
export const getSubOptionsForUnit = (unit) => UNIT_SUB_OPTIONS[unit] || [];
