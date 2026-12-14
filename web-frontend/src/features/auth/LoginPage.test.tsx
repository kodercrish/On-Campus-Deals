import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { asha } from '../../test/fixtures';
import { renderWithProviders } from '../../test/render';
import { AuthProvider } from './AuthProvider';
import { LoginPage } from './LoginPage';
import * as authApi from './authApi';

vi.mock('./authApi');

function renderLogin(route = '/login') {
  return renderWithProviders(
    <AuthProvider>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/" element={<p>home page</p>} />
      </Routes>
    </AuthProvider>,
    { route },
  );
}

describe('LoginPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(authApi.fetchMe).mockResolvedValue(null);
    vi.mocked(authApi.fetchProviderInfo).mockResolvedValue({
      provider: 'microsoft',
      buttonLabel: 'Sign in with Microsoft',
    });
  });

  it('shows the button text the backend asks for and leaves the page to sign in', async () => {
    renderLogin();

    const button = await screen.findByRole('link', { name: 'Sign in with Microsoft' });

    expect(button).toHaveAttribute('href', '/api/auth/login');
    expect(screen.queryByLabelText(/dev only/i)).not.toBeInTheDocument();
  });

  it('explains why a sign-in failed', async () => {
    renderLogin('/login?error=ACCESS_DENIED');

    expect(await screen.findByRole('alert')).toHaveTextContent('Sign-in was cancelled.');
  });

  it('has a general message for a reason it does not know', async () => {
    renderLogin('/login?error=SOMETHING_ODD');

    expect(await screen.findByRole('alert')).toHaveTextContent('Sign-in failed. Please try again.');
  });

  it('lets a developer choose who to sign in as when the dev login is on', async () => {
    vi.mocked(authApi.fetchProviderInfo).mockResolvedValue({ provider: 'dev', buttonLabel: 'Sign in (dev)' });
    renderLogin();

    await userEvent.type(await screen.findByLabelText(/dev only/i), 'bob+test@campus.dev');

    expect(screen.getByRole('link', { name: 'Sign in (dev)' })).toHaveAttribute(
      'href',
      '/api/auth/login?hint=bob%2Btest%40campus.dev',
    );
  });

  it('sends someone who is already signed in to the home page', async () => {
    vi.mocked(authApi.fetchMe).mockResolvedValue(asha);

    renderLogin();

    expect(await screen.findByText('home page')).toBeInTheDocument();
  });

  it('offers a retry when the backend cannot say which login to use', async () => {
    vi.mocked(authApi.fetchProviderInfo).mockRejectedValue(new Error('offline'));

    renderLogin();

    expect(await screen.findByRole('button', { name: 'Try again' })).toBeInTheDocument();
  });
});
