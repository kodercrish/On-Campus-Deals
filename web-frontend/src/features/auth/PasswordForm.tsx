import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { Button } from '../../shared/components/Button';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Field } from '../../shared/components/Field';
import { ME_KEY } from './AuthProvider';
import { register, signIn } from './authApi';

type Mode = 'signin' | 'register';
const MIN_PASSWORD = 8;

/** Sign in, or create an account, with an email and a password. */
export function PasswordForm() {
  const queryClient = useQueryClient();
  const [mode, setMode] = useState<Mode>('signin');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [problem, setProblem] = useState<string | null>(null);

  const submit = useMutation({
    mutationFn: () => (mode === 'signin' ? signIn(email.trim(), password) : register(name.trim(), email.trim(), password)),
    // The cookie is set; telling the app who it is moves the login page on to the home page.
    onSuccess: (user) => queryClient.setQueryData(ME_KEY, user),
  });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    setProblem(null);
    if (mode === 'register' && !name.trim()) return setProblem('Enter your name.');
    if (!email.trim()) return setProblem('Enter your email.');
    if (mode === 'register' && password.length < MIN_PASSWORD) {
      return setProblem(`Use a password of at least ${MIN_PASSWORD} characters.`);
    }
    if (!password) return setProblem('Enter your password.');
    submit.mutate();
  }

  function switchTo(next: Mode) {
    setMode(next);
    setProblem(null);
    submit.reset();
  }

  return (
    <form className="password-form" onSubmit={onSubmit} noValidate>
      <h1>{mode === 'signin' ? 'Sign in' : 'Create account'}</h1>

      {mode === 'register' && (
        <Field label="Your name">
          {(props) => <input {...props} autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} />}
        </Field>
      )}
      <Field label="Email">
        {(props) => (
          <input {...props} type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        )}
      </Field>
      <Field label="Password">
        {(props) => (
          <input
            {...props}
            type="password"
            autoComplete={mode === 'signin' ? 'current-password' : 'new-password'}
            placeholder={mode === 'register' ? `At least ${MIN_PASSWORD} characters` : undefined}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        )}
      </Field>

      {problem && (
        <div className="error-message" role="alert">
          {problem}
        </div>
      )}
      {submit.isError && <ErrorMessage error={submit.error} />}

      <Button type="submit" variant="primary" className="btn-block" disabled={submit.isPending}>
        {submit.isPending ? 'Please wait…' : mode === 'signin' ? 'Sign in' : 'Create your account'}
      </Button>

      <p className="switch-mode">
        {mode === 'signin' ? (
          <>
            New here?{' '}
            <Button variant="link" onClick={() => switchTo('register')}>
              Create an account
            </Button>
          </>
        ) : (
          <>
            Already have an account?{' '}
            <Button variant="link" onClick={() => switchTo('signin')}>
              Sign in
            </Button>
          </>
        )}
      </p>
    </form>
  );
}
