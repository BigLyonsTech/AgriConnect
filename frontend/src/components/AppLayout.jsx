import { NavLink } from 'react-router-dom';
import { useAuth } from '../features/auth/AuthContext';
import { CAN_SELL, PLATFORM_ADMIN } from '../utils/roles';
import { LogoMark } from './FarmArt';
import ResetDemoButton from './ResetDemoButton';
import ThemeToggle from './ThemeToggle';
import '../styles/applayout.css';

const NAV_ITEMS = [
  { to: '/dashboard', label: 'Dashboard' },
  { to: '/farms', label: 'Farms', roles: CAN_SELL },
  { to: '/crops-livestock', label: 'Crops & Livestock', roles: CAN_SELL },
  { to: '/inventory', label: 'Inventory', roles: CAN_SELL },
  { to: '/finance', label: 'Finance', roles: CAN_SELL },
  { to: '/marketplace', label: 'Marketplace' },
  { to: '/orders', label: 'Orders' },
];

const ADMIN_NAV_ITEMS = [{ to: '/disputes', label: 'Disputes' }];

export default function AppLayout({ children }) {
  const { user, logout } = useAuth();
  const navItems = user?.role === PLATFORM_ADMIN ? ADMIN_NAV_ITEMS : NAV_ITEMS;

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-logo">
          <LogoMark /> AgriConnect
        </div>
        <nav className="app-nav">
          {navItems.filter((item) => !item.roles || item.roles.includes(user?.role)).map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) => 'app-nav-link' + (isActive ? ' active' : '')}
            >
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="app-user">
          <div>
            <strong>{user?.fullName}</strong>
            <small>{user?.role} · {user?.organizationName}</small>
          </div>
          <ResetDemoButton />
          <ThemeToggle />
          <button onClick={logout} className="app-logout">Log Out</button>
        </div>
      </header>
      <main className="app-main">{children}</main>
    </div>
  );
}
