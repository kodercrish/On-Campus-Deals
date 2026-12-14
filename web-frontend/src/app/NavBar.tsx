import { Link, NavLink, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { Button } from '../shared/components/Button';
import { Avatar } from '../shared/components/Avatar';
import { Icon } from '../shared/components/Icon';
import { CATEGORIES, CATEGORY_EMOJI } from '../shared/constants';
import { useAuth } from '../features/auth/AuthProvider';
import { SearchBar } from '../features/browse/SearchBar';

export function NavBar() {
  const auth = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const category = params.get('category');
  const onHome = useLocation().pathname === '/';

  // Searching from any page lands on the results, keeping the chosen category.
  function search(q: string) {
    const next = new URLSearchParams();
    if (q) next.set('q', q);
    if (category) next.set('category', category);
    navigate({ pathname: '/', search: next.toString() });
  }

  return (
    <header className="site-header">
      <div className="header-main">
        <Link to="/" className="brand">
          <span className="brand-mark">
            <Icon name="bag" size={19} />
          </span>
          <span className="brand-name">
            OnCampus <span>Deals</span>
          </span>
        </Link>

        <SearchBar value={params.get('q') ?? ''} onSearch={search} />

        <nav className="header-actions" aria-label="Main">
          <NavLink to="/my-listings" className="header-link">
            <Icon name="list" />
            <span>My listings</span>
          </NavLink>
          <NavLink to="/chats" className="header-link">
            <Icon name="chat" />
            <span>My chats</span>
          </NavLink>
          <Link to="/sell" className="btn btn-primary">
            <Icon name="plus" size={16} />
            Sell
          </Link>
        </nav>

        {auth.status === 'in' && (
          <div className="header-user">
            <Avatar name={auth.user.name} />
            <span className="header-user-name">{auth.user.name}</span>
            <Button variant="link" onClick={() => void auth.logout()}>
              Sign out
            </Button>
          </div>
        )}
      </div>

      <div className="category-strip">
        <nav className="category-strip-inner" aria-label="Categories">
          <NavLink to="/" end className={() => (onHome && !category && !params.get('q') ? 'active' : '')}>
            All
          </NavLink>
          {CATEGORIES.map((c) => (
            <NavLink key={c.value} to={`/?category=${c.value}`} className={() => (onHome && category === c.value ? 'active' : '')}>
              <span aria-hidden="true">{CATEGORY_EMOJI[c.value]}</span> {c.label}
            </NavLink>
          ))}
        </nav>
      </div>
    </header>
  );
}
