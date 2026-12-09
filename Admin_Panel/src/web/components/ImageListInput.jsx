import { memo, useState } from 'react';
import { ACCEPTED_IMAGE_TYPES, isHttpUrl } from '../../domain/validators';
import { ImageThumb } from './ImageThumb';

const ACCEPT = ACCEPTED_IMAGE_TYPES.join(',');

// Un File n'a pas d'identifiant : on lui en donne un, stable, sans le modifier.
// WeakMap : l'entrée disparaît d'elle-même quand le fichier n'est plus utilisé (pas de fuite mémoire).
const fileKeys = new WeakMap();
let nextKey = 0;
const keyOf = (item) => {
  if (typeof item === 'string') return item;
  if (!fileKeys.has(item)) fileKeys.set(item, `file-${(nextKey += 1)}`);
  return fileKeys.get(item);
};

const ImageItem = memo(function ImageItem({ item, index, onRemove }) {
  return (
    <li className="image-list__item">
      <ImageThumb src={item} alt={`Image ${index + 1}`} className="ratio-square" />
      {index === 0 && <span className="image-list__badge">Principale</span>}
      <button type="button" className="image-list__remove" onClick={() => onRemove(index)} aria-label={`Retirer l'image ${index + 1}`}>
        <i className="fa-solid fa-xmark" aria-hidden="true" />
      </button>
    </li>
  );
});

/** Plusieurs images : fichiers de l'ordinateur (sélection multiple, glisser-déposer) et/ou URL. */
export function ImageListInput({ name, label, value, onChange, onTouched, error, max = 8 }) {
  const [url, setUrl] = useState('');
  const [dragging, setDragging] = useState(false);
  const id = `field-${name}`;
  const remaining = max - value.length;

  const add = (items) => {
    if (!items.length) return;
    onChange(name, [...value, ...items].slice(0, max));
    onTouched(name);
  };
  const remove = (index) => {
    onChange(name, value.filter((_, i) => i !== index));
    onTouched(name);
  };
  const addUrl = () => {
    if (!isHttpUrl(url)) return;
    add([url.trim()]);
    setUrl('');
  };

  return (
    <div className="mb-3">
      <span className="form-label d-block" id={`${id}-label`}>{label}</span>

      <ul className="image-list" aria-labelledby={`${id}-label`}>
        {value.map((item, index) => <ImageItem key={keyOf(item)} item={item} index={index} onRemove={remove} />)}
        {remaining > 0 && (
          <li>
            <label
              htmlFor={id}
              className={`image-list__add${dragging ? ' is-dragging' : ''}${error ? ' is-invalid' : ''}`}
              onDragOver={(event) => { event.preventDefault(); setDragging(true); }}
              onDragLeave={() => setDragging(false)}
              onDrop={(event) => {
                event.preventDefault();
                setDragging(false);
                add([...event.dataTransfer.files]);
              }}
            >
              <input
                id={id}
                type="file"
                accept={ACCEPT}
                multiple
                className="visually-hidden"
                onChange={(event) => {
                  add([...event.target.files]);
                  event.target.value = '';
                }}
              />
              <i className="fa-solid fa-plus" aria-hidden="true" />
              <span className="small">Ajouter</span>
            </label>
          </li>
        )}
      </ul>

      {remaining > 0 && (
        <div className="input-group input-group-sm mt-2">
          <span className="input-group-text"><i className="fa-solid fa-link" aria-hidden="true" /></span>
          <input
            type="url"
            inputMode="url"
            className="form-control"
            placeholder="… ou collez l'URL d'une image (https://…)"
            value={url}
            onChange={(event) => setUrl(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') {
                event.preventDefault(); // n'envoie pas le formulaire
                addUrl();
              }
            }}
            aria-label="URL d'une image"
          />
          <button type="button" className="btn btn-outline-secondary" onClick={addUrl} disabled={!isHttpUrl(url)}>Ajouter</button>
        </div>
      )}

      {error
        ? <div className="invalid-feedback d-block">{error}</div>
        : <div className="form-text">La première image est l’image principale. {value.length}/{max}</div>}
    </div>
  );
}
