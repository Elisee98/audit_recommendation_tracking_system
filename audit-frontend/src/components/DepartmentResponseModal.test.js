import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import '@testing-library/jest-dom';

import DepartmentResponseModal from './DepartmentResponseModal';

jest.mock('../services/api', () => ({
  auditRecommendationService: {
    getRecommendationById: jest.fn().mockResolvedValue({ id: 22, recommendationType: 'IA' }),
  },
  evidenceService: { uploadEvidence: jest.fn(), uploadEvidenceMultiple: jest.fn().mockResolvedValue({ uploaded: [], rejected: [] }) },
  departmentResponseService: {
    getByRecommendation: jest.fn().mockResolvedValue(null),
    saveResponse: jest.fn().mockResolvedValue({}),
    submitToAuditor: jest.fn().mockResolvedValue({}),
  },
}));

const SIX = [
  'Fully Implemented',
  'Partially Implemented',
  'Not Implemented',
  'Not Applicable',
  'Beyond RRA Management Control',
];

describe('DepartmentResponseModal — assessment cards', () => {
  it('renders department assessment options without In Progress or routing choices', async () => {
    render(<DepartmentResponseModal recommendationId={22} onClose={() => {}} onSuccess={() => {}} />);

    await waitFor(() => expect(screen.getByText('Department Implementation Assessment')).toBeInTheDocument());

    SIX.forEach((label) => {
      expect(screen.getByText(label)).toBeInTheDocument();
    });
    expect(screen.queryByText('Where this is going')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Comment for Internal Audit')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Detail description')).not.toBeInTheDocument();
    expect(screen.queryByRole('radio', { name: /In Progress/ })).not.toBeInTheDocument();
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
    ['implementationActivities', 'personCarriedOut'].forEach((id) => {
      fireEvent.change(container.querySelector(`#${id}`), { target: { value: 'filled' } });
    });
    fireEvent.click(screen.getByRole('button', { name: /save draft/i }));

    await waitFor(() => expect(departmentResponseService.saveResponse).toHaveBeenCalled());
    expect(departmentResponseService.saveResponse.mock.calls[0][1].departmentClaimedStatus)
      .toBe('PARTIALLY_IMPLEMENTED');
  });

  it('accepts multiple evidence files and uploads them together on submit', async () => {
    const { container } = render(<DepartmentResponseModal recommendationId={22} onClose={() => {}} onSuccess={() => {}} />);
    await waitFor(() => expect(screen.getByText('Partially Implemented')).toBeInTheDocument());

    fireEvent.click(screen.getByRole('radio', { name: /Fully Implemented/ }));

    ['implementationActivities', 'personCarriedOut', 'attachmentDescription'].forEach((id) => {
      fireEvent.change(container.querySelector(`#${id}`), { target: { value: 'filled' } });
    });

    // Attach two files at once via the (now multiple) file input.
    const fileInput = container.querySelector('#attachment');
    fireEvent.change(fileInput, {
      target: {
        files: [
          new File(['a'], 'first.pdf', { type: 'application/pdf' }),
          new File(['b'], 'second.png', { type: 'image/png' }),
        ],
      },
    });

    // Both selected files are listed with a remove control.
    await waitFor(() => {
      expect(screen.getByTitle('first.pdf')).toBeInTheDocument();
      expect(screen.getByTitle('second.png')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /submit|response/i }));

    await waitFor(() => {
      const { evidenceService } = require('../services/api');
      expect(evidenceService.uploadEvidenceMultiple).toHaveBeenCalledTimes(1);
      const [recId, files] = evidenceService.uploadEvidenceMultiple.mock.calls[0];
      expect(recId).toBe(22);
      expect(files.map((f) => f.name)).toEqual(['first.pdf', 'second.png']);
    });
  });
});