import { useEffect } from 'react';
import { Link, NavLink, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { Button } from '../shared/components/Button';
import { Icon } from '../shared/components/Icon';
import { CATEGORIES } from '../shared/constants';
import type { Category } from '../shared/types';
import { useAuth } from '../features/auth/AuthProvider';
import { SearchBar } from '../features/browse/SearchBar';
import { useUnreadCount } from '../features/chat/hooks';

export function NavBar() {
  const auth = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const onHome = useLocation().pathname === '/';
  const category = (onHome ? params.get('category') ?? '' : '') as Category | '';
  const name = auth.status === 'in' ? auth.user.name.split(' ')[0] : '';
  const unread = useUnreadCount().data ?? 0;

  // "(2) OnCampus Deals" in the browser tab while there are unread messages.
  useEffect(() => {
    document.title = unread > 0 ? `(${unread}) OnCampus Deals` : 'OnCampus Deals';
  }, [unread]);

  // Searching from any page lands on the results.
  function search(q: string, scope: Category | '') {
    const next = new URLSearchParams();
    if (q) next.set('q', q);
    if (scope) next.set('category', scope);
    navigate({ pathname: '/', search: next.toString() });
  }

  return (
    <header className="site-header">
      <div className="header-main">
        <Link to="/" className="header-item brand">
          <span className="brand-mark">
            <Icon name="bag" size={24} />
          </span>
          oncampus<span className="brand-accent">.deals</span>
        </Link>

        <span className="header-item hide-small" aria-hidden="true">
          <small>Selling on</small>
          <strong>Your campus</strong>
        </span>

        <SearchBar value={onHome ? params.get('q') ?? '' : ''} category={category} onSearch={search} />

        <nav className="header-actions" aria-label="Main">
          {auth.status === 'in' && (
            <span className="header-item">
              <small>Hello, {name}</small>
              <Button variant="link" className="header-signout" onClick={() => void auth.logout()}>
                Sign out
              </Button>
            </span>
          )}
          <NavLink to="/my-listings" className="header-item">
            <small>Your</small>
            <strong>My listings</strong>
          </NavLink>
          <NavLink to="/chats" className="header-item">
            <small>Messages</small>
            <strong>
              My chats
              {unread > 0 && (
                <span className="chat-count" aria-label={`${unread} unread`}>
                  {unread > 99 ? '99+' : unread}
                </span>
              )}
            </strong>
          </NavLink>
          <NavLink to="/sell" className="header-item sell-link">
            <Icon name="plus" size={18} />
            Sell
          </NavLink>
        </nav>
      </div>

      <nav className="category-strip" aria-label="Categories">
        <NavLink to="/" end className={() => `all-link ${onHome && !category && !params.get('q') ? 'active' : ''}`}>
          <Icon name="list" size={18} />
          All
        </NavLink>
        {CATEGORIES.map((c) => (
          <NavLink key={c.value} to={`/?category=${c.value}`} className={() => (category === c.value ? 'active' : '')}>
            {c.label}
          </NavLink>
        ))}
        <Link to="/?sort=price_asc">Under budget</Link>
      </nav>
    </header>
  );
}
