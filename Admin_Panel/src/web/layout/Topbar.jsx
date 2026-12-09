import { memo, useCallback } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { selectCurrentUser, signOut } from '../../bll/store/slices/authSlice';
import { useTheme } from '../hooks/useTheme';
import { initials } from '../utils/format';
import { NotificationBell } from '../components/NotificationBell';

export const Topbar = memo(function Topbar({ onOpenMenu }) {
  const dispatch = useDispatch();
  const user = useSelector(selectCurrentUser);
  const [theme, toggleTheme] = useTheme();
  const handleSignOut = useCallback(() => dispatch(signOut()), [dispatch]);
  const isDark = theme === 'dark';

  return (
    <header className="topbar">
      <button type="button" className="btn btn-icon d-lg-none" onClick={onOpenMenu} aria-label="Ouvrir le menu" aria-controls="app-sidebar">
        <i className="fa-solid fa-bars" aria-hidden="true" />
      </button>

      <div className="ms-auto d-flex align-items-center gap-2 gap-sm-3">
        <NotificationBell />
        <button
          type="button"
          className="btn btn-icon"
          onClick={toggleTheme}
          aria-label={isDark ? 'Activer le thème clair' : 'Activer le thème sombre'}
          title={isDark ? 'Thème clair' : 'Thème sombre'}
        >
          <i className={`fa-solid ${isDark ? 'fa-sun' : 'fa-moon'}`} aria-hidden="true" />
        </button>

        <div className="topbar__user d-none d-sm-flex">
          <span className="avatar" aria-hidden="true">{initials(user?.fullName)}</span>
          <div className="lh-sm min-w-0">
            <div className="fw-semibold small text-truncate">{user?.fullName}</div>
            <div className="topbar__email text-truncate">{user?.email}</div>
          </div>
        </div>

        <button type="button" className="btn btn-outline-secondary btn-sm" onClick={handleSignOut}>
          <i className="fa-solid fa-arrow-right-from-bracket me-sm-2" aria-hidden="true" />
          <span className="d-none d-sm-inline">Déconnexion</span>
        </button>
      </div>
    </header>
  );
});
