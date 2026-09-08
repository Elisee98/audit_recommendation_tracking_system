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
