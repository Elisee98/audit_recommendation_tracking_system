import React from 'react';

/* Shared 24×24 stroke icons used as the leading glyph in ActionMenu items.
   Drawn in currentColor so they pick up the menu-item icon tint. */
const s = {
  viewBox: '0 0 24 24',
  fill: 'none',
  stroke: 'currentColor',
  strokeWidth: 2,
  strokeLinecap: 'round',
  strokeLinejoin: 'round',
};

export const actionIcons = {
  view: (
    <svg {...s}><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" /><circle cx="12" cy="12" r="3" /></svg>
  ),
  edit: (
    <svg {...s}><path d="M17 3a2.828 2.828 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5L17 3z" /></svg>
  ),
  send: (
    <svg {...s}><path d="m22 2-7 20-4-9-9-4Z" /><path d="M22 2 11 13" /></svg>
  ),
  reassign: (
    <svg {...s}><path d="m16 3 4 4-4 4" /><path d="M20 7H4" /><path d="m8 21-4-4 4-4" /><path d="M4 17h16" /></svg>
  ),
  approve: (
    <svg {...s}><path d="M20 6 9 17l-5-5" /></svg>
  ),
  reject: (
    <svg {...s}><path d="M18 6 6 18" /><path d="m6 6 12 12" /></svg>
  ),
  download: (
    <svg {...s}><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" /><polyline points="7 10 12 15 17 10" /><line x1="12" y1="15" x2="12" y2="3" /></svg>
  ),
  openFile: (
    <svg {...s}><path d="M15 3h6v6" /><path d="M10 14 21 3" /><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6" /></svg>
  ),
  showDetails: (
    <svg {...s}><path d="m6 9 6 6 6-6" /></svg>
  ),
  hideDetails: (
    <svg {...s}><path d="m18 15-6-6-6 6" /></svg>
  ),
  createRec: (
    <svg {...s}><path d="M5 12h14" /><path d="M12 5v14" /></svg>
  ),
  openRec: (
    <svg {...s}><path d="M5 12h14" /><path d="m12 5 7 7-7 7" /></svg>
  ),
  reset: (
    <svg {...s}><path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8" /><path d="M3 3v5h5" /></svg>
  ),
  shield: (
    <svg {...s}><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" /></svg>
  ),
  trash: (
    <svg {...s}><path d="M3 6h18" /><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" /><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" /><line x1="10" y1="11" x2="10" y2="17" /><line x1="14" y1="11" x2="14" y2="17" /></svg>
  ),
  reenable: (
    <svg {...s}><path d="M23 4v6h-6" /><path d="M1 20v-6h6" /><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10" /><path d="M1 14l4.64 4.36A9 9 0 0 0 20.49 15" /></svg>
  ),
  building: (
    <svg {...s}><path d="M3 21h18" /><path d="M5 21V7l8-4v18" /><path d="M19 21V11l-6 2" /><path d="M9 7v.01" /><path d="M9 11v.01" /><path d="M9 15v.01" /><path d="M9 19v.01" /></svg>
  ),
  tag: (
    <svg {...s}><path d="M20.59 13.41 11 3.83A2 2 0 0 0 9.59 3H4a1 1 0 0 0-1 1v5.59A2 2 0 0 0 3.83 11l9.58 9.59a2 2 0 0 0 2.83 0l4.35-4.35a2 2 0 0 0 0-2.83Z" /><circle cx="7.5" cy="7.5" r="0.5" fill="currentColor" transform="scale(1)" /></svg>
  ),
  calendar: (
    <svg {...s}><rect x="3" y="4" width="18" height="18" rx="2" ry="2" /><line x1="16" y1="2" x2="16" y2="6" /><line x1="8" y1="2" x2="8" y2="6" /><line x1="3" y1="10" x2="21" y2="10" /></svg>
  ),
  sortOrder: (
    <svg {...s}><path d="m7 15 5 5 5-5" /><path d="m7 9 5-5 5 5" /></svg>
  ),
  sliders: (
    <svg {...s}><line x1="4" y1="21" x2="4" y2="14" /><line x1="4" y1="10" x2="4" y2="3" /><line x1="12" y1="21" x2="12" y2="12" /><line x1="12" y1="8" x2="12" y2="3" /><line x1="20" y1="21" x2="20" y2="16" /><line x1="20" y1="12" x2="20" y2="3" /><line x1="1" y1="14" x2="7" y2="14" /><line x1="9" y1="8" x2="15" y2="8" /><line x1="17" y1="16" x2="23" y2="16" /></svg>
  ),
  statusDot: (
    <svg {...s}><polyline points="22 12 18 12 15 21 9 3 6 12 2 12" /></svg>
  ),
  eyeOff: (
    <svg {...s}><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24" /><line x1="1" y1="1" x2="23" y2="23" /></svg>
  ),
  eye: (
    <svg {...s}><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" /><circle cx="12" cy="12" r="3" /></svg>
  ),
  chevronDown: (
    <svg {...s}><path d="m6 9 6 6 6-6" /></svg>
  ),
};