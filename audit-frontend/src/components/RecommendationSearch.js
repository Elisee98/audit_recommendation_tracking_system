import React, { useState } from 'react';
import SearchBar from './SearchBar';
import './RecommendationSearch.css';

const RecommendationSearch = ({ recommendations, onFilteredResults }) => {
  const [searchTerm, setSearchTerm] = useState('');
  const [selectedDepartment, setSelectedDepartment] = useState('');
  const [selectedStatus, setSelectedStatus] = useState('');

  const departments = [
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

    // Filter by department
    if (dept) {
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
    setSelectedDepartment('');
    setSelectedStatus('');
    onFilteredResults(recommendations);
  };

  const hasActiveFilters = searchTerm || selectedDepartment || selectedStatus;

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
          <select
            id="department-filter"
            className="filter-select"
            value={selectedDepartment}
            onChange={handleDepartmentChange}
          >
            <option value="">All Departments</option>
            {departments.map((dept) => (
              <option key={dept} value={dept}>
                {dept}
              </option>
            ))}
          </select>
        </div>

        <div className="filter-group">
          <label htmlFor="status-filter">Status</label>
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

        {hasActiveFilters && (
          <button className="clear-filters-btn" onClick={handleClearFilters}>
            Clear Filters
          </button>
        )}
      </div>
    </div>
  );
};

export default RecommendationSearch;

