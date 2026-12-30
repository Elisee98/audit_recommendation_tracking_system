import React, { useState } from 'react';
import { ALL_DEPARTMENTS } from '../utils/departments';
import SearchBar from './SearchBar';
import { actionIcons } from './actionIcons';
import './RecommendationSearch.css';

const RecommendationSearch = ({ recommendations, onFilteredResults, departmentLocked = false, lockedDepartment = '' }) => {
  const [searchTerm, setSearchTerm] = useState('');
  const [selectedDepartment, setSelectedDepartment] = useState('');
  const [selectedStatus, setSelectedStatus] = useState('');

  const statuses = [
    'PENDING',
    'IN_PROGRESS',
    'PARTIALLY_IMPLEMENTED',
    'FULLY_IMPLEMENTED',
    'NOT_APPLICABLE',
    'BEYOND_RRA_MANAGEMENT_CONTROL',
  ];

  const handleSearch = (term) => {
    setSearchTerm(term);
    applyFilters(term, selectedDepartment, selectedStatus);
  };

  const handleDepartmentChange = (e) => {
    const dept = e.target.value;
    setSelectedDepartment(dept);
    applyFilters(searchTerm, dept, selectedStatus);
  };

  const handleStatusChange = (e) => {
    const status = e.target.value;
    setSelectedStatus(status);
    applyFilters(searchTerm, selectedDepartment, status);
  };

  const applyFilters = (term, dept, status) => {
    let filtered = [...recommendations];

    // Search by recommendation ID or finding title
    if (term) {
      const lowerTerm = term.toLowerCase();
      filtered = filtered.filter((rec) => {
        const idMatch = rec.recommendationNumber?.toLowerCase().includes(lowerTerm);
        const titleMatch = rec.findingTitle?.toLowerCase().includes(lowerTerm);
        const deptMatch = rec.responsibleDepartment?.toLowerCase().includes(lowerTerm);
        return idMatch || titleMatch || deptMatch;
      });
    }

    // Keep department-scoped users pinned to their own department.
    if (departmentLocked) {
      filtered = lockedDepartment
        ? filtered.filter((rec) => (rec.responsibleDepartment || '').trim().toLowerCase() === lockedDepartment.trim().toLowerCase())
        : [];
    } else if (dept) {
      filtered = filtered.filter((rec) => rec.responsibleDepartment === dept);
    }

    // Filter by status
    if (status) {
      filtered = filtered.filter((rec) => rec.implementationStatus === status);
    }

    onFilteredResults(filtered);
  };

  const handleClearFilters = () => {
    setSearchTerm('');
    setSelectedDepartment(departmentLocked ? lockedDepartment : '');
    setSelectedStatus('');
    applyFilters('', departmentLocked ? lockedDepartment : '', '');
  };

  const activeChips = [];
  if (selectedDepartment && !departmentLocked) {
    activeChips.push({
      key: 'department',
      name: 'Department',
      value: selectedDepartment,
      onClear: () => {
        setSelectedDepartment('');
        applyFilters(searchTerm, departmentLocked ? lockedDepartment : '', selectedStatus);
      },
    });
  }
  if (selectedStatus) {
    activeChips.push({
      key: 'status',
      name: 'Status',
      value: selectedStatus.replace(/_/g, ' '),
      onClear: () => {
        setSelectedStatus('');
        applyFilters(searchTerm, selectedDepartment, '');
      },
    });
  }

  return (
    <div className="recommendation-search">
      <div className="search-section">
        <SearchBar
          onSearch={handleSearch}
          placeholder="Search by ID, finding title, or department..."
        />
      </div>

      <div className="filters-section">
        <div className="filter-group">
          <label htmlFor="department-filter">Department</label>
          {departmentLocked ? (
            <div className="filter-select-wrap" aria-label="Your department filter is fixed">
              <span className="filter-select-icon">{actionIcons.building}</span>
              <div className="filter-select department-filter-locked" role="status">
                {lockedDepartment || 'No department assigned'}
              </div>
            </div>
          ) : (
            <div className="filter-select-wrap">
              <span className="filter-select-icon">{actionIcons.building}</span>
              <select
                id="department-filter"
                className="filter-select"
                value={selectedDepartment}
                onChange={handleDepartmentChange}
              >
                <option value="">All Departments</option>
                {ALL_DEPARTMENTS.map((dept) => (
                  <option key={dept} value={dept}>
                    {dept}
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>

        <div className="filter-group">
          <label htmlFor="status-filter">Status</label>
          <div className="filter-select-wrap">
            <span className="filter-select-icon">{actionIcons.statusDot}</span>
            <select
              id="status-filter"
              className="filter-select"
              value={selectedStatus}
              onChange={handleStatusChange}
            >
              <option value="">All Statuses</option>
              {statuses.map((status) => (
                <option key={status} value={status}>
                  {status.replace(/_/g, ' ')}
                </option>
              ))}
            </select>
          </div>
        </div>
      </div>

      {(activeChips.length > 0 || searchTerm) && (
        <div className="filter-chips" role="group" aria-label="Active filters">
          {activeChips.map((chip) => (
            <span key={chip.key} className="filter-chip">
              <span className="filter-chip-name">{chip.name}:</span> {chip.value}
              <button
                type="button"
                className="filter-chip-remove"
                aria-label={`Remove ${chip.name} filter`}
                onClick={chip.onClear}
              >
                ✕
              </button>
            </span>
          ))}
          {searchTerm && (
            <button className="clear-filters-btn" onClick={handleClearFilters}>
              Clear all
            </button>
          )}
        </div>
      )}
    </div>
  );
};

export default RecommendationSearch;
