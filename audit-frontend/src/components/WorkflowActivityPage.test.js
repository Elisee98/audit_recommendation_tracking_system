import React from 'react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import WorkflowActivityPage from './WorkflowActivityPage';
import { auditRecommendationService } from '../services/api';

jest.mock('./Navbar', () => ({ children }) => <div>{children}</div>);
jest.mock('../services/api', () => ({
  auditRecommendationService: {
    getAllRecommendations: jest.fn(),
    getChangeLogs: jest.fn(),
  },
}));

test('lists track recommendations and loads their activity history', async () => {
  auditRecommendationService.getAllRecommendations.mockResolvedValue([{
    id: 4,
    recommendationNumber: 'IA-4',
    findingTitle: 'Access review',
    recommendationType: 'IA',
    workflowStatus: 'AUDITOR_VALIDATED',
    updatedAt: '2026-12-20T09:00:00',
  }]);
  auditRecommendationService.getChangeLogs.mockResolvedValue([{
    id: 8,
    changeType: 'WORKFLOW_STATUS_CHANGED',
    justification: 'Submitted for director decision',
    changedByName: 'Internal Auditor',
    changedAt: '2026-12-20T09:00:00',
  }]);

  render(<WorkflowActivityPage />);
  fireEvent.click(await screen.findByRole('button', { name: /IA-4/i }));

  expect(await screen.findByText('Submitted for director decision')).toBeInTheDocument();
  expect(screen.getByRole('heading', { name: 'Workflow activity' })).toBeInTheDocument();
  fireEvent.change(screen.getByRole('textbox', { name: 'Search recommendations' }), { target: { value: 'missing' } });
  expect(screen.getByText('No matching recommendations.')).toBeInTheDocument();
  await waitFor(() => expect(auditRecommendationService.getChangeLogs).toHaveBeenCalledWith('4'));
});
