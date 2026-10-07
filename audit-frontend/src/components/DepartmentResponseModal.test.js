import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import '@testing-library/jest-dom';

import DepartmentResponseModal from './DepartmentResponseModal';

jest.mock('../services/api', () => ({
  auditRecommendationService: {
    getRecommendationById: jest.fn().mockResolvedValue({ id: 22, recommendationType: 'IA' }),
  },
  evidenceService: { uploadEvidence: jest.fn() },
  departmentResponseService: {
    getByRecommendation: jest.fn().mockResolvedValue(null),
    saveResponse: jest.fn().mockResolvedValue({}),
    submitToAuditor: jest.fn().mockResolvedValue({}),
  },
}));

const SIX = [
  'Fully Implemented',
  'Partially Implemented',
  'In Progress',
  'Not Implemented',
  'Not Applicable',
  'Beyond RRA Management Control',
];

describe('DepartmentResponseModal — assessment cards', () => {
  it('renders all six assessment cards with human labels, not enum values', async () => {
    render(<DepartmentResponseModal recommendationId={22} onClose={() => {}} onSuccess={() => {}} />);

    await waitFor(() => expect(screen.getByText('Department Implementation Assessment')).toBeInTheDocument());

    SIX.forEach((label) => {
      expect(screen.getByText(label)).toBeInTheDocument();
    });
    // The raw enum values must never be shown to the user.
    SIX.forEach((label) => {
      expect(screen.queryByText(label.toUpperCase().replace(/ /g, '_'))).not.toBeInTheDocument();
    });
  });

  it('selecting a card marks it and records the value in the form payload', async () => {
    const { departmentResponseService } = require('../services/api');
    const { container } = render(<DepartmentResponseModal recommendationId={22} onClose={() => {}} onSuccess={() => {}} />);
    await waitFor(() => expect(screen.getByText('Partially Implemented')).toBeInTheDocument());

    fireEvent.click(screen.getByText('Partially Implemented'));
    await waitFor(() =>
      expect(screen.getByRole('radio', { name: /Partially Implemented/ })).toBeChecked()
    );

    // Saving the draft must carry the selected status through.
    ['implementationActivities', 'personCarriedOut', 'description', 'comment'].forEach((id) => {
      fireEvent.change(container.querySelector(`#${id}`), { target: { value: 'filled' } });
    });
    fireEvent.click(screen.getByRole('button', { name: /save draft/i }));

    await waitFor(() => expect(departmentResponseService.saveResponse).toHaveBeenCalled());
    expect(departmentResponseService.saveResponse.mock.calls[0][1].departmentClaimedStatus)
      .toBe('PARTIALLY_IMPLEMENTED');
  });

  it('justification is optional for Fully Implemented but required otherwise', async () => {
    const { container } = render(<DepartmentResponseModal recommendationId={22} onClose={() => {}} onSuccess={() => {}} />);
    await waitFor(() => expect(screen.getByText('Fully Implemented')).toBeInTheDocument());

    const justification = () => container.querySelector('#departmentClaimedStatusJustification');

    fireEvent.click(screen.getByRole('radio', { name: /Fully Implemented/ }));
    await waitFor(() => expect(screen.getByRole('radio', { name: /Fully Implemented/ })).toBeChecked());
    await waitFor(() => expect(justification()).not.toBeRequired());

    fireEvent.click(screen.getByRole('radio', { name: /In Progress/ }));
    await waitFor(() => expect(screen.getByRole('radio', { name: /In Progress/ })).toBeChecked());
    await waitFor(() => expect(justification()).toBeRequired());
  });
});