import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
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

  describe('with email and password', () => {
    beforeEach(() => {
      vi.mocked(authApi.fetchProviderInfo).mockResolvedValue({ provider: 'password', buttonLabel: 'Sign in' });
    });

    it('signs in and goes to the home page', async () => {
      vi.mocked(authApi.signIn).mockResolvedValue(asha);
      renderLogin();

      await userEvent.type(await screen.findByLabelText('Email'), 'asha@campus.edu');
      await userEvent.type(screen.getByLabelText('Password'), 'a good password');
      await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

      expect(authApi.signIn).toHaveBeenCalledWith('asha@campus.edu', 'a good password');
      expect(await screen.findByText('home page')).toBeInTheDocument();
    });

    it('says so when the password is wrong, and stays on the page', async () => {
      vi.mocked(authApi.signIn).mockRejectedValue(new ApiError(401, 'BAD_CREDENTIALS', 'Wrong email or password.'));
      renderLogin();

      await userEvent.type(await screen.findByLabelText('Email'), 'asha@campus.edu');
      await userEvent.type(screen.getByLabelText('Password'), 'nope nope');
      await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

      expect(await screen.findByRole('alert')).toHaveTextContent('Wrong email or password.');
      expect(screen.queryByText('home page')).not.toBeInTheDocument();
    });

    it('creates an account with a name, email and password', async () => {
      vi.mocked(authApi.register).mockResolvedValue(asha);
      renderLogin();

      await userEvent.click(await screen.findByRole('button', { name: 'Create an account' }));
      await userEvent.type(screen.getByLabelText('Your name'), 'Asha Rao');
      await userEvent.type(screen.getByLabelText('Email'), 'asha@campus.edu');
      await userEvent.type(screen.getByLabelText('Password'), 'a good password');
      await userEvent.click(screen.getByRole('button', { name: 'Create your account' }));

      expect(authApi.register).toHaveBeenCalledWith('Asha Rao', 'asha@campus.edu', 'a good password');
      expect(await screen.findByText('home page')).toBeInTheDocument();
    });

    it('checks the form before sending it', async () => {
      renderLogin();

      await userEvent.click(await screen.findByRole('button', { name: 'Create an account' }));
      await userEvent.type(screen.getByLabelText('Your name'), 'Asha');
      await userEvent.type(screen.getByLabelText('Email'), 'asha@campus.edu');
      await userEvent.type(screen.getByLabelText('Password'), 'short');
      await userEvent.click(screen.getByRole('button', { name: 'Create your account' }));

      expect(screen.getByRole('alert')).toHaveTextContent('at least 8 characters');
      expect(authApi.register).not.toHaveBeenCalled();
    });

    it('shows the server reason when the email is taken', async () => {
      vi.mocked(authApi.register).mockRejectedValue(
        new ApiError(409, 'EMAIL_TAKEN', 'There is already an account with this email. Sign in instead.'),
      );
      renderLogin();

      await userEvent.click(await screen.findByRole('button', { name: 'Create an account' }));
      await userEvent.type(screen.getByLabelText('Your name'), 'Asha');
      await userEvent.type(screen.getByLabelText('Email'), 'asha@campus.edu');
      await userEvent.type(screen.getByLabelText('Password'), 'a good password');
      await userEvent.click(screen.getByRole('button', { name: 'Create your account' }));

      expect(await screen.findByRole('alert')).toHaveTextContent('already an account');
    });
  });
});
