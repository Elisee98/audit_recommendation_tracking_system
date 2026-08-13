import { useEffect, useState, useCallback } from 'react';

/* ════════════════════════════════════════════════════════════════
   Shared cross-component "selected department" context (null = All).
   Module-level store + subscribe so any page (Dashboard, Reports,
   Navbar) can read/write the same selection without a provider tree.
   ════════════════════════════════════════════════════════════════ */

let selectedDepartmentId = null;
const listeners = new Set();

export function getSelectedDepartment() {
  return selectedDepartmentId;
}

export function setSelectedDepartment(dept) {
  const next = dept == null || dept === '' ? null : String(dept);
  if (selectedDepartmentId === next) return;
  selectedDepartmentId = next;
  listeners.forEach((fn) => fn(next));
}

export function clearSelectedDepartment() {
  setSelectedDepartment(null);
}

export function subscribeDepartmentContext(fn) {
  listeners.add(fn);
  return () => listeners.delete(fn);
}

export function useDepartmentContext() {
  const [dept, setDept] = useState(getSelectedDepartment);

  useEffect(() => subscribeDepartmentContext(setDept), []);

  const select = useCallback((d) => setSelectedDepartment(d), []);
  const clear = useCallback(() => clearSelectedDepartment(), []);

  return [dept, select, clear];
}

export default useDepartmentContext;
