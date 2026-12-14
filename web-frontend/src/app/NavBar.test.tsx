import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../features/auth/AuthProvider';
import * as authApi from '../features/auth/authApi';
import { asha } from '../test/fixtures';
import { renderWithProviders } from '../test/render';
import { NavBar } from './NavBar';

vi.mock('../features/auth/authApi');

function Address() {
  return <output data-testid="address">{useLocation().pathname + useLocation().search}</output>;
}

function renderNav(route = '/') {
  return renderWithProviders(
    <AuthProvider>
      <NavBar />
      <Address />
    </AuthProvider>,
    { route },
  );
}

describe('NavBar', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(authApi.fetchMe).mockResolvedValue(asha);
  });

  it('searches from any page by going to the results', async () => {
    renderNav('/listings/abc');

    await userEvent.type(await screen.findByLabelText('Search listings'), 'cycle{Enter}');

    expect(screen.getByTestId('address')).toHaveTextContent('/?q=cycle');
  });

  it('shows what is already being searched', async () => {
    renderNav('/?q=lamp&category=ELECTRONICS');

    expect(await screen.findByLabelText('Search listings')).toHaveValue('lamp');
  });

  it('keeps the chosen category when a new search is made', async () => {
    renderNav('/?category=BOOKS');

    await userEvent.type(await screen.findByLabelText('Search listings'), 'physics{Enter}');

    expect(screen.getByTestId('address')).toHaveTextContent('q=physics');
    expect(screen.getByTestId('address')).toHaveTextContent('category=BOOKS');
  });

  it('has a link to every category and marks the open one', async () => {
    renderNav('/?category=CYCLES');

    const strip = await screen.findByRole('navigation', { name: 'Categories' });

    expect(strip).toHaveTextContent('Books');
    expect(screen.getByRole('link', { name: /Cycles/ })).toHaveClass('active');
    expect(screen.getByRole('link', { name: /Books/ })).not.toHaveClass('active');
  });
});
