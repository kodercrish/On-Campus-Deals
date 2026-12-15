import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, Navigate, useSearchParams } from 'react-router-dom';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Icon } from '../../shared/components/Icon';
import { Logo } from '../../shared/components/Logo';
import { Spinner } from '../../shared/components/Spinner';
import { useAuth } from './AuthProvider';
import { fetchProviderInfo } from './authApi';
import { PasswordForm } from './PasswordForm';

// What the login page says when sign-in failed (the backend adds ?error=CODE to the address).
const LOGIN_ERRORS: Record<string, string> = {
  ACCESS_DENIED: 'Sign-in was cancelled.',
  LOGIN_EXPIRED: 'The sign-in took too long. Please try again.',
  STATE_MISMATCH: 'The sign-in could not be completed. Please try again.',
  INVALID_CALLBACK: 'The sign-in could not be completed. Please try again.',
  INVALID_ID_TOKEN: 'We could not verify your account. Use your institute Microsoft account.',
  NO_EMAIL: 'Your account has no email address, so we cannot sign you in.',
  TOKEN_EXCHANGE_FAILED: 'Microsoft did not accept the sign-in. Please try again.',
};

export function LoginPage() {
  const auth = useAuth();
  const [params] = useSearchParams();
  const [devEmail, setDevEmail] = useState('');
  const provider = useQuery({ queryKey: ['auth-config'], queryFn: fetchProviderInfo });

  if (auth.status === 'in') {
    return <Navigate to="/" replace />;
  }

  const errorCode = params.get('error');
  const isDev = provider.data?.provider === 'dev';
  // A full page load, not a fetch: the browser has to leave for the sign-in page.
  const loginUrl = isDev && devEmail.trim()
    ? `/api/auth/login?hint=${encodeURIComponent(devEmail.trim())}`
    : '/api/auth/login';

  return (
    <div className="login-page">
      <Link to="/login" className="login-logo" aria-label="OnCampus Deals">
        <Logo size={34} />
      </Link>

      <main className="login-box">
        {provider.data?.provider !== 'password' && <h1>Sign in</h1>}

        {errorCode && (
          <div className="error-message" role="alert">
            {LOGIN_ERRORS[errorCode] ?? 'Sign-in failed. Please try again.'}
          </div>
        )}

        {provider.isPending && <Spinner />}
        {provider.isError && <ErrorMessage error={provider.error} onRetry={() => void provider.refetch()} />}
        {provider.data?.provider === 'password' && <PasswordForm />}
        {provider.data && provider.data.provider !== 'password' && (
          <>
            {isDev && (
              <label className="field">
                <span>Sign in as (dev only)</span>
                <input
                  type="email"
                  placeholder="student@campus.dev"
                  value={devEmail}
                  onChange={(event) => setDevEmail(event.target.value)}
                />
              </label>
            )}
            <a className="btn btn-primary btn-block" href={loginUrl}>
              {provider.data.buttonLabel}
            </a>
          </>
        )}
        <p className="legal">For students of your campus. Your password is stored hashed and never shown to anyone.</p>
      </main>

      <div className="login-divider">Why OnCampus Deals?</div>
      <ul className="login-points">
        <li>
          <Icon name="tag" size={16} /> Buy and sell books, cycles, laptops and more
        </li>
        <li>
          <Icon name="zap" size={16} /> Price checks tell you when a deal is really a deal
        </li>
        <li>
          <Icon name="chat" size={16} /> Chat with the seller, live
        </li>
        <li>
          <Icon name="shield" size={16} /> Only people from your campus
        </li>
      </ul>
    </div>
  );
}
