import { memo } from 'react';

export function PageLoader() {
  return (
    <div className="page-loader" role="status">
      <span className="spinner-border text-primary" aria-hidden="true" />
      <span className="visually-hidden">Chargement…</span>
    </div>
  );
}

export const EmptyState = memo(function EmptyState({ icon = 'fa-inbox', title, text, action }) {
  return (
    <div className="state-block">
      <span className="state-block__icon tone-primary"><i className={`fa-solid ${icon}`} aria-hidden="true" /></span>
      <h2 className="h6 mt-3 mb-1">{title}</h2>
      {text && <p className="text-body-secondary small mb-3">{text}</p>}
      {action}
    </div>
  );
});

export const ErrorState = memo(function ErrorState({ message, onRetry }) {
  return (
    <div className="state-block" role="alert">
      <span className="state-block__icon tone-danger"><i className="fa-solid fa-plug-circle-xmark" aria-hidden="true" /></span>
      <h2 className="h6 mt-3 mb-1">Chargement impossible</h2>
      <p className="text-body-secondary small mb-3">{message}</p>
      {onRetry && (
        <button type="button" className="btn btn-outline-primary btn-sm" onClick={onRetry}>
          <i className="fa-solid fa-rotate-right me-2" aria-hidden="true" />Réessayer
        </button>
      )}
    </div>
  );
});

/** Squelettes : la mise en page ne « saute » pas quand les données arrivent. */
export const SkeletonRows = memo(function SkeletonRows({ rows = 5, columns = 4 }) {
  return Array.from({ length: rows }, (_, row) => (
    <tr key={row} aria-hidden="true">
      {Array.from({ length: columns }, (__, col) => (
        <td key={col}><span className="skeleton skeleton--text" /></td>
      ))}
    </tr>
  ));
});

export const SkeletonGrid = memo(function SkeletonGrid({ count = 6, className = 'col-sm-6 col-xl-4', ratio = 'skeleton--banner' }) {
  return (
    <div className="row g-3" aria-hidden="true">
      {Array.from({ length: count }, (_, i) => (
        <div className={className} key={i}><div className={`skeleton ${ratio}`} /></div>
      ))}
    </div>
  );
});
