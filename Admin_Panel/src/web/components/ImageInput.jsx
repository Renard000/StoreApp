import { memo, useState } from 'react';
import { ACCEPTED_IMAGE_TYPES, isFile, isHttpUrl } from '../../domain/validators';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { ImageThumb } from './ImageThumb';

const ACCEPT = ACCEPTED_IMAGE_TYPES.join(',');
const MODES = [
  { id: 'file', icon: 'fa-upload', label: 'Depuis l’ordinateur' },
  { id: 'url', icon: 'fa-link', label: 'Depuis Internet' },
];

/**
 * Choix d'une image : fichier de l'ordinateur (clic ou glisser-déposer) OU adresse Internet.
 * Le composant ne fait qu'émettre la valeur choisie (File ou texte) : l'envoi au serveur
 * est la responsabilité du MediaService, au moment de l'enregistrement.
 */
export const ImageInput = memo(function ImageInput({
  name, label, value, onChange, onTouched, error, help, previewClassName = 'ratio-banner',
}) {
  const [mode, setMode] = useState(isHttpUrl(value) ? 'url' : 'file');
  const [dragging, setDragging] = useState(false);
  // Aperçu d'une URL tapée : seulement après une pause dans la saisie.
  const previewValue = useDebouncedValue(value, isFile(value) ? 0 : 400);
  const id = `field-${name}`;

  const pickFile = (file) => {
    if (!file) return;
    onChange(name, file);
    onTouched(name);
  };

  const handleDrop = (event) => {
    event.preventDefault();
    setDragging(false);
    pickFile(event.dataTransfer.files?.[0]);
  };

  return (
    <div className="mb-3">
      <div className="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-2">
        <span className="form-label mb-0" id={`${id}-label`}>{label}</span>
        <div className="segmented" role="group" aria-label={`Source de ${label.toLowerCase()}`}>
          {MODES.map((m) => (
            <button
              key={m.id}
              type="button"
              className={`segmented__btn${mode === m.id ? ' is-active' : ''}`}
              aria-pressed={mode === m.id}
              onClick={() => setMode(m.id)}
            >
              <i className={`fa-solid ${m.icon} me-1`} aria-hidden="true" />{m.label}
            </button>
          ))}
        </div>
      </div>

      {mode === 'file' ? (
        <label
          htmlFor={id}
          className={`dropzone${dragging ? ' is-dragging' : ''}${error ? ' is-invalid' : ''}`}
          onDragOver={(event) => { event.preventDefault(); setDragging(true); }}
          onDragLeave={() => setDragging(false)}
          onDrop={handleDrop}
        >
          <input
            id={id}
            type="file"
            accept={ACCEPT}
            className="visually-hidden"
            aria-labelledby={`${id}-label`}
            aria-describedby={error ? `${id}-error` : undefined}
            onChange={(event) => {
              pickFile(event.target.files?.[0]);
              event.target.value = ''; // permet de choisir à nouveau le même fichier
            }}
          />
          {value ? (
            <ImageThumb src={value} alt="" className={`${previewClassName} dropzone__preview`} />
          ) : (
            <span className="dropzone__empty">
              <i className="fa-solid fa-cloud-arrow-up" aria-hidden="true" />
              <span><strong>Cliquez</strong> ou glissez une image ici</span>
              <span className="small text-body-secondary">JPG, PNG, WebP ou GIF · 5 Mo maximum</span>
            </span>
          )}
          {value && <span className="dropzone__replace">Remplacer</span>}
        </label>
      ) : (
        <>
          <input
            id={id}
            type="url"
            inputMode="url"
            placeholder="https://…"
            className={`form-control${error ? ' is-invalid' : ''}`}
            value={isFile(value) ? '' : value}
            onChange={(event) => onChange(name, event.target.value)}
            onBlur={() => onTouched(name)}
            aria-labelledby={`${id}-label`}
            aria-describedby={error ? `${id}-error` : undefined}
          />
          <div className="mt-2">
            {isHttpUrl(previewValue)
              ? <ImageThumb src={previewValue} alt="Aperçu" className={previewClassName} />
              : <div className={`thumb thumb--empty ${previewClassName}`}><span className="small">L’aperçu apparaîtra ici</span></div>}
          </div>
        </>
      )}

      {error
        ? <div id={`${id}-error`} className="invalid-feedback d-block">{error}</div>
        : help && <div className="form-text">{help}</div>}
    </div>
  );
});
