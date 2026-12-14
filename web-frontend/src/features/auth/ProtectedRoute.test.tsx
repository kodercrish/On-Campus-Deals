import { screen } from '@testing-library/react';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { renderWithProviders } from '../../test/render';
import { asha } from '../../test/fixtures';
import { AuthProvider } from './AuthProvider';
import { ProtectedRoute } from './ProtectedRoute';
import * as authApi from './authApi';

vi.mock('./authApi');

function renderAt(route: string) {
  return renderWithProviders(
    <AuthProvider>
      <Routes>
        <Route path="/login" element={<p>login page</p>} />
        <Route element={<ProtectedRoute />}>
          <Route path="/" element={<p>secret page</p>} />
          <Route path="/chats/42" element={<p>chat page</p>} />
        </Route>
      </Routes>
    </AuthProvider>,
    { route },
  );
}

describe('ProtectedRoute', () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it('shows a spinner while it finds out who is signed in', () => {
    vi.mocked(authApi.fetchMe).mockReturnValue(new Promise(() => {}));

    renderAt('/');

    expect(screen.getByRole('status')).toHaveTextContent('Loading');
    expect(screen.queryByText('secret page')).not.toBeInTheDocument();
  });

  it('shows the page to a signed-in user', async () => {
    vi.mocked(authApi.fetchMe).mockResolvedValue(asha);

    renderAt('/');

    expect(await screen.findByText('secret page')).toBeInTheDocument();
  });

  it('sends someone who is not signed in to the login page', async () => {
    vi.mocked(authApi.fetchMe).mockResolvedValue(null);

    renderAt('/chats/42');

    expect(await screen.findByText('login page')).toBeInTheDocument();
    expect(screen.queryByText('chat page')).not.toBeInTheDocument();
  });

  it('offers a retry when it could not find out', async () => {
    vi.mocked(authApi.fetchMe).mockRejectedValueOnce(new ApiError(503, 'SERVICE_UNAVAILABLE', 'down'));
    vi.mocked(authApi.fetchMe).mockResolvedValueOnce(asha);

    renderAt('/');
    const retry = await screen.findByRole('button', { name: 'Try again' });
    retry.click();

    expect(await screen.findByText('secret page')).toBeInTheDocument();
  });
});
