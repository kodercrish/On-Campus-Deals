import { Link, NavLink } from 'react-router-dom';
import { Button } from '../shared/components/Button';
import { useAuth } from '../features/auth/AuthProvider';

const LINKS = [
  { to: '/', label: 'Browse', end: true },
  { to: '/sell', label: 'Sell' },
  { to: '/my-listings', label: 'My listings' },
  { to: '/chats', label: 'My chats' },
];

export function NavBar() {
  const auth = useAuth();

  return (
    <header className="navbar">
      <Link to="/" className="brand">
        OnCampus Deals
      </Link>
      <nav aria-label="Main">
        {LINKS.map((link) => (
          <NavLink key={link.to} to={link.to} end={link.end}>
            {link.label}
          </NavLink>
        ))}
      </nav>
      {auth.status === 'in' && (
        <div className="navbar-user">
          <span className="muted">{auth.user.name}</span>
          <Button variant="link" onClick={() => void auth.logout()}>
            Sign out
          </Button>
        </div>
      )}
    </header>
  );
}
