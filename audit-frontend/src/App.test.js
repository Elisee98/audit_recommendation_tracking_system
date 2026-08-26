import { render, screen } from '@testing-library/react';
import App from './App';

test('routes an anonymous user to the ARTS login screen', async () => {
  window.history.pushState({}, '', '/');
  localStorage.clear();

  render(<App />);

  expect(await screen.findByRole('heading', { name: /login to your account/i })).toBeInTheDocument();
  expect(screen.getByPlaceholderText(/email or user id/i)).toBeRequired();
  expect(screen.getByRole('img', { name: /rra logo/i })).toBeInTheDocument();
});
