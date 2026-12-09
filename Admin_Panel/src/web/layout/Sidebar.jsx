import { memo } from 'react';
import { NavLink } from 'react-router-dom';

const NAV_SECTIONS = [
  {
    title: 'Général',
    items: [
      { to: '/', label: 'Tableau de bord', icon: 'fa-gauge-high', exact: true },
      { to: '/live', label: 'En direct', icon: 'fa-tower-broadcast' },
      { to: '/trends', label: 'Tendances', icon: 'fa-chart-line' },
      { to: '/map', label: 'Carte', icon: 'fa-map-location-dot' },
    ],
  },
  {
    title: 'Marketplace',
    items: [
      { to: '/users', label: 'Utilisateurs', icon: 'fa-users' },
      { to: '/applications', label: 'Dossiers vendeur', icon: 'fa-file-signature' },
      { to: '/refunds', label: 'Remboursements', icon: 'fa-rotate-left' },
      { to: '/moderation', label: 'Modération', icon: 'fa-shield-halved' },
      { to: '/deletions', label: 'Suppressions de compte', icon: 'fa-user-xmark' },
    ],
  },
  {
    title: 'Catalogue',
    items: [
      { to: '/products', label: 'Produits', icon: 'fa-box-open' },
      { to: '/categories', label: 'Catégories', icon: 'fa-layer-group' },
      { to: '/subcategories', label: 'Sous-catégories', icon: 'fa-sitemap' },
    ],
  },
  { title: 'Vitrine', items: [{ to: '/banners', label: 'Bannières', icon: 'fa-images' }] },
];

export const Sidebar = memo(function Sidebar({ open, onClose }) {
  return (
    <>
      <aside id="app-sidebar" className={`sidebar${open ? ' is-open' : ''}`} aria-label="Navigation principale">
        <div className="sidebar__brand">
          <span className="sidebar__logo"><i className="fa-solid fa-store" aria-hidden="true" /></span>
          <div>
            <div className="sidebar__name">StoreApp</div>
            <div className="sidebar__tag">Administration</div>
          </div>
        </div>

        <nav className="sidebar__nav">
          {NAV_SECTIONS.map((section) => (
            <div key={section.title} className="sidebar__section">
              <div className="sidebar__section-title">{section.title}</div>
              {section.items.map((item) => (
                <NavLink key={item.to} to={item.to} exact={item.exact} className="sidebar__link" activeClassName="is-active">
                  <i className={`fa-solid ${item.icon} fa-fw`} aria-hidden="true" />
                  <span>{item.label}</span>
                </NavLink>
              ))}
            </div>
          ))}
        </nav>

        <div className="sidebar__footer">Version 1.0.0</div>
      </aside>
      {open && <div className="sidebar-overlay" onClick={onClose} aria-hidden="true" />}
    </>
  );
});
