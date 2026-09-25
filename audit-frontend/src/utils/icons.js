/**
 * Reusable SVG icon components.
 * Each accepts `size` (default 22) and `color` (default 'currentColor').
 */

const svgProps = (size, color) => ({
  width: size, height: size,
  viewBox: '0 0 24 24', fill: 'none',
  stroke: color, strokeWidth: 2,
  strokeLinecap: 'round', strokeLinejoin: 'round',
});

export const ChartIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <line x1="18" y1="20" x2="18" y2="10" />
    <line x1="12" y1="20" x2="12" y2="4" />
    <line x1="6" y1="20" x2="6" y2="14" />
  </svg>
);

export const ClockIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <circle cx="12" cy="12" r="10" />
    <polyline points="12 6 12 12 16 14" />
  </svg>
);

export const CheckIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <polyline points="20 6 9 17 4 12" />
  </svg>
);

export const WarningIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" />
    <line x1="12" y1="9" x2="12" y2="13" />
    <line x1="12" y1="17" x2="12.01" y2="17" />
  </svg>
);

export const UploadIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
    <polyline points="17 8 12 3 7 8" />
    <line x1="12" y1="3" x2="12" y2="15" />
  </svg>
);

export const BuildingIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <rect x="4" y="2" width="16" height="20" rx="2" />
    <line x1="9" y1="22" x2="9" y2="12" />
    <line x1="15" y1="22" x2="15" y2="12" />
    <line x1="4" y1="12" x2="20" y2="12" />
    <line x1="4" y1="6" x2="20" y2="6" />
  </svg>
);

export const PlusIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
    <polyline points="14 2 14 8 20 8" />
    <line x1="12" y1="18" x2="12" y2="12" />
    <line x1="9" y1="15" x2="15" y2="15" />
  </svg>
);

export const DispatchIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <line x1="22" y1="2" x2="11" y2="13" />
    <polygon points="22 2 15 22 11 13 2 9 22 2" />
  </svg>
);

export const ValidateIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M9 11l3 3L22 4" />
    <path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11" />
  </svg>
);

export const DraftIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z" />
    <polyline points="17 21 17 13 7 13 7 21" />
    <polyline points="7 3 7 8 15 8" />
  </svg>
);

export const ReportsIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <line x1="18" y1="20" x2="18" y2="10" />
    <line x1="12" y1="20" x2="12" y2="4" />
    <line x1="6" y1="20" x2="6" y2="14" />
  </svg>
);

export const GridIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <rect x="3" y="3" width="7" height="7" />
    <rect x="14" y="3" width="7" height="7" />
    <rect x="14" y="14" width="7" height="7" />
    <rect x="3" y="14" width="7" height="7" />
  </svg>
);

export const UsersIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
    <circle cx="9" cy="7" r="4" />
    <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
    <path d="M16 3.13a4 4 0 0 1 0 7.75" />
  </svg>
);

export const HelpIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <circle cx="12" cy="12" r="10" />
    <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3" />
    <line x1="12" y1="17" x2="12.01" y2="17" />
  </svg>
);

export const ShieldIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
  </svg>
);

export const ChevronIcon = ({ size = 14, color = 'currentColor' }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke={color} strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
    <polyline points="13 17 18 12 13 7" />
    <polyline points="6 17 11 12 6 7" />
  </svg>
);

export const ChevronDownIcon = ({ size = 16, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <polyline points="6 9 12 15 18 9" />
  </svg>
);

export const ChevronRightIcon = ({ size = 16, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <polyline points="9 6 15 12 9 18" />
  </svg>
);

export const ArrowLeftIcon = ({ size = 16, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <line x1="19" y1="12" x2="5" y2="12" />
    <polyline points="12 19 5 12 12 5" />
  </svg>
);

export const SearchIcon = ({ size = 16, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <circle cx="11" cy="11" r="8" />
    <line x1="21" y1="21" x2="16.65" y2="16.65" />
  </svg>
);

export const RefreshIcon = ({ size = 16, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <polyline points="23 4 23 10 17 10" />
    <polyline points="1 20 1 14 7 14" />
    <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15" />
  </svg>
);

export const UserCheckIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
    <circle cx="8.5" cy="7" r="4" />
    <polyline points="17 11 19 13 23 9" />
  </svg>
);

export const ClipboardCheckIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2" />
    <rect x="8" y="2" width="8" height="4" rx="1" ry="1" />
    <polyline points="9 14 11 16 15 12" />
  </svg>
);

export const BriefcaseIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <rect x="2" y="7" width="20" height="14" rx="2" ry="2" />
    <path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16" />
  </svg>
);

export const Users2Icon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
    <circle cx="9" cy="7" r="4" />
    <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
    <path d="M16 3.13a4 4 0 0 1 0 7.75" />
  </svg>
);

export const UserCogIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <circle cx="18" cy="15" r="3" />
    <circle cx="9" cy="7" r="4" />
    <path d="M10 15H6a4 4 0 0 0-4 4v2" />
    <path d="M21.7 13.4l-1.4-1.4 1.4-1.4 1.4 1.4z" />
    <path d="M14.3 16.6l1.4 1.4-1.4 1.4-1.4-1.4z" />
  </svg>
);

export const BadgeCheckIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
    <polyline points="22 4 12 14.01 9 11.01" />
  </svg>
);

export const AwardIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <circle cx="12" cy="8" r="7" />
    <polyline points="8.21 13.89 7 23 12 20 17 23 15.79 13.88" />
  </svg>
);

export const CrownIcon = ({ size = 22, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M2 4l3 12h14l3-12-6 7-4-7-4 7-6-7z" />
    <path d="M2 20h20" />
  </svg>
);

export const UserPlusIcon = ({ size = 16, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
    <circle cx="8.5" cy="7" r="4" />
    <line x1="20" y1="8" x2="20" y2="14" />
    <line x1="23" y1="11" x2="17" y2="11" />
  </svg>
);

export const XIcon = ({ size = 16, color = 'currentColor' }) => (
  <svg {...svgProps(size, color)}>
    <line x1="18" y1="6" x2="6" y2="18" />
    <line x1="6" y1="6" x2="18" y2="18" />
  </svg>
);

/**
 * Lookup icon by name. Used by components that store icon type as a string.
 */
const ICON_MAP = {
  chart:    ChartIcon,
  clock:    ClockIcon,
  check:    CheckIcon,
  warning:  WarningIcon,
  upload:   UploadIcon,
  building: BuildingIcon,
  plus:     PlusIcon,
  dispatch: DispatchIcon,
  validate: ValidateIcon,
  draft:    DraftIcon,
  reports:  ReportsIcon,
  grid:     GridIcon,
  users:    UsersIcon,
  help:     HelpIcon,
  shield:   ShieldIcon,
};

export const renderIcon = (iconType, color = 'currentColor', size = 22) => {
  const Icon = ICON_MAP[iconType];
  return Icon ? <Icon size={size} color={color} /> : null;
};
