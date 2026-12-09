import { memo } from 'react';
import { Link } from 'react-router-dom';

export const StatCard = memo(function StatCard({ icon, label, value, tone = 'primary', to, loading }) {
  return (
    <Link to={to} className="card stat-card h-100">
      <div className="card-body d-flex align-items-center gap-3">
        <span className={`stat-card__icon tone-${tone}`}><i className={`fa-solid ${icon}`} aria-hidden="true" /></span>
        <div className="min-w-0">
          <div className="stat-card__label">{label}</div>
          <div className="stat-card__value">{loading ? <span className="skeleton skeleton--value" /> : value}</div>
        </div>
        <i className="fa-solid fa-arrow-right stat-card__arrow" aria-hidden="true" />
      </div>
    </Link>
  );
});
