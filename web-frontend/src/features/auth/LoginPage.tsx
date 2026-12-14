import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Navigate, useSearchParams } from 'react-router-dom';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Icon } from '../../shared/components/Icon';
import { Spinner } from '../../shared/components/Spinner';
import { useAuth } from './AuthProvider';
import { fetchProviderInfo } from './authApi';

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
      <section className="login-art" aria-hidden="true">
        <span className="brand">
          <span className="brand-mark">
            <Icon name="bag" size={19} />
          </span>
          <span className="brand-name">
            OnCampus <span>Deals</span>
          </span>
        </span>
        <div>
          <h2>
            The campus marketplace <em>built for students.</em>
          </h2>
          <ul>
            <li>
              <Icon name="tag" size={18} /> Buy and sell books, cycles, laptops and more
            </li>
            <li>
              <Icon name="zap" size={18} /> Price checks that tell you if a deal is really a deal
            </li>
            <li>
              <Icon name="chat" size={18} /> Chat with the seller, live
            </li>
            <li>
              <Icon name="shield" size={18} /> Only people from your campus
            </li>
          </ul>
        </div>
        <span />
      </section>

      <main className="login-form">
        <h1>Sign in</h1>
        <p className="muted">Buy and sell with students on your campus.</p>

        {errorCode && (
          <div className="error-message" role="alert">
            {LOGIN_ERRORS[errorCode] ?? 'Sign-in failed. Please try again.'}
          </div>
        )}

        {provider.isPending && <Spinner />}
        {provider.isError && <ErrorMessage error={provider.error} onRetry={() => void provider.refetch()} />}
        {provider.data && (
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
            <a className="btn btn-primary btn-large" href={loginUrl}>
              {provider.data.buttonLabel}
            </a>
          </>
        )}
      </main>
    </div>
  );
}
