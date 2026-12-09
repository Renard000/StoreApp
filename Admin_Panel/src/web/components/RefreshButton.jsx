import { memo } from 'react';

export const RefreshButton = memo(function RefreshButton({ loading, onClick }) {
  return (
    <button type="button" className="btn btn-outline-secondary" onClick={onClick} disabled={loading}>
      {/* L'icône ne tourne QUE pendant le chargement : aucune animation permanente. */}
      <i className={`fa-solid fa-rotate-right${loading ? ' fa-spin' : ''} me-2`} aria-hidden="true" />
      Actualiser
    </button>
  );
});
