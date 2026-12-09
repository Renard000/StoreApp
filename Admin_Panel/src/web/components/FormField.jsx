import { memo } from 'react';

/**
 * Champ de formulaire réutilisable (input, textarea ou select) avec libellé, aide et erreur accessibles.
 * memo : ne se redessine que si SA valeur ou SON erreur change, pas à chaque frappe dans un autre champ.
 */
export const FormField = memo(function FormField({
  label, name, error, help, as = 'input', className = '', children, ...controlProps
}) {
  const id = `field-${name}`;
  const Control = as;
  const describedBy = error ? `${id}-error` : help ? `${id}-help` : undefined;
  const baseClass = as === 'select' ? 'form-select' : 'form-control';

  return (
    <div className={`mb-3 ${className}`}>
      <label htmlFor={id} className="form-label">{label}</label>
      <Control
        id={id}
        name={name}
        className={`${baseClass}${error ? ' is-invalid' : ''}`}
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={describedBy}
        {...controlProps}
      >
        {children}
      </Control>
      {error
        ? <div id={`${id}-error`} className="invalid-feedback">{error}</div>
        : help && <div id={`${id}-help`} className="form-text">{help}</div>}
    </div>
  );
});

export function FormActions({ saving, onCancel, submitLabel }) {
  return (
    <div className="d-flex justify-content-end gap-2 pt-2">
      <button type="button" className="btn btn-light" onClick={onCancel} disabled={saving}>Annuler</button>
      <SubmitButton loading={saving}>{submitLabel}</SubmitButton>
    </div>
  );
}

export function SubmitButton({ loading, children, className = 'btn btn-primary', disabled, ...props }) {
  return (
    <button type="submit" className={className} aria-busy={loading} {...props} disabled={loading || disabled}>
      {loading && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}
      {children}
    </button>
  );
}
