import { memo } from 'react';

/** Boutons Modifier / Supprimer d'une ligne ou d'une carte. */
export const RowActions = memo(function RowActions({ item, label, onEdit, onDelete, className = '' }) {
  return (
    <div className={`row-actions ${className}`}>
      <button type="button" className="btn btn-icon btn-icon-sm" onClick={() => onEdit(item)} aria-label={`Modifier ${label}`} title="Modifier">
        <i className="fa-solid fa-pen" aria-hidden="true" />
      </button>
      <button type="button" className="btn btn-icon btn-icon-sm btn-icon-danger" onClick={() => onDelete(item)} aria-label={`Supprimer ${label}`} title="Supprimer">
        <i className="fa-solid fa-trash-can" aria-hidden="true" />
      </button>
    </div>
  );
});
