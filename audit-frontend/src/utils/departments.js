// Standard RRA Department names used as the recommended labels for new
// recommendation / user assignments.
export const DEPARTMENT_NAMES = {
  DOMESTIC_TAXES: 'Domestic Taxes Department',
  CUSTOMS_SERVICE: 'Customs Service Department',
  FINANCE: 'Finance Department',
  IT_DIGITAL: 'Information Technology and Digital Transformation',
  LEGAL_BOARD: 'Legal Service and Board Affairs Department',
  STRATEGY_RISK: 'Strategy and Risk Analysis Department',
  ADMIN_LOGISTICS: 'Administration and Logistics Division',
  HUMAN_RESOURCE: 'Human Resource',
  STRATEGIC_INTELLIGENCE: 'Strategic Intelligence and Investigation Division',
  TAXPAYER_SERVICE: 'Taxpayer Service and Communication Division',
};

// Canonical list of RRA departments used for reassignment and filtering.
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

export const DEPARTMENT_SUBUNITS = {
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
// Department → Unit (and optional Division → Unit) hierarchy used by the
// recommendation "Responsible" picker on the audit entry form.
//
// A department may define:
//   units:    string[]  → a flat list of units that appear directly under the
//                        department (no intermediate division level).
//   divisions: { name, units }[]  → a two-level drill-down where the user first
//                        picks a division and then a unit within it.
// ---------------------------------------------------------------------------

export const DEPARTMENT_HIERARCHY = [
  {
    name: DEPARTMENT_NAMES.DOMESTIC_TAXES,
    units: [
      'Taxpayer Audit Division',
      'Registration, filling and payment division',
      'Debt management division',
      'Provincial and decentralized revenue division',
      'Tax control and operational support division',
    ],
  },
  {
    name: DEPARTMENT_NAMES.CUSTOMS_SERVICE,
    divisions: [
      {
        name: 'Customs operations division',
        units: ['Border management unit', 'Central customs operation unit', 'Single customs unit'],
      },
      {
        name: 'Customs support division',
        units: ['Legal affairs unit', 'Operational analysis and support unit', 'PCA and debt management unit'],
      },
    ],
  },
  {
    name: DEPARTMENT_NAMES.FINANCE,
    units: ['Revenue accounting division', 'Business analysis and reporting team'],
  },
  {
    name: DEPARTMENT_NAMES.IT_DIGITAL,
    units: [
      'IT infrastructure unit',
      'IT Application Unit',
      'IT support & Service Desk unit',
      'Digital transformation & cybersecurity unit',
    ],
  },
  {
    name: DEPARTMENT_NAMES.LEGAL_BOARD,
    units: [
      'Legal Advisory unit',
      'Appeal and amicable Settlement unit',
      'Litigation unit',
      'Exchange of information unit',
    ],
  },
  {
    name: DEPARTMENT_NAMES.STRATEGY_RISK,
    units: ['Planning, Research and Statistics division', 'Compliance Risk analysis & data analytics division'],
  },
  {
    name: DEPARTMENT_NAMES.ADMIN_LOGISTICS,
    units: ['asset and logistics management unit'],
  },
  {
    name: DEPARTMENT_NAMES.HUMAN_RESOURCE,
    units: ['People management unit', 'People development unit'],
  },
  {
    name: DEPARTMENT_NAMES.STRATEGIC_INTELLIGENCE,
    units: ['Intelligence unit', 'Surveillance unit'],
  },
  {
    name: DEPARTMENT_NAMES.TAXPAYER_SERVICE,
    units: ['Customer service unit', 'Communication and taxpayer education unit'],
  },
];

/** Departments available in the recommendation "Responsible" picker. */
export const RECOMMENDATION_DEPARTMENTS = DEPARTMENT_HIERARCHY.map((d) => d.name);

/** Find a department's hierarchy config by its name. */
export const getDepartmentConfig = (name) =>
  DEPARTMENT_HIERARCHY.find((d) => d.name === name) || null;

/** True if the department uses a two-level (division → unit) drill-down. */
export const hasDivisions = (name) => {
  const cfg = getDepartmentConfig(name);
  return Boolean(cfg?.divisions && cfg.divisions.length > 0);
};

/** The divisions of a department (empty array for single-level departments). */
export const getDepartmentDivisions = (name) => {
  const cfg = getDepartmentConfig(name);
  return cfg?.divisions || [];
};

/** The units that sit directly under a department (single-level departments only). */
export const getDepartmentUnits = (name) => {
  const cfg = getDepartmentConfig(name);
  return cfg?.units || [];
};

/** The units of a specific division within a department. */
export const getDivisionUnits = (department, division) => {
  const divisions = getDepartmentDivisions(department);
  const div = divisions.find((d) => d.name === division);
  return div?.units || [];
};
