import { memo } from 'react';

export const SearchInput = memo(function SearchInput({ value, onChange, placeholder, label = 'Rechercher' }) {
  return (
    <div className="search-input">
      <i className="fa-solid fa-magnifying-glass" aria-hidden="true" />
      <input
        type="search"
        className="form-control"
        value={value}
        onChange={(event) => onChange(event.target.value)}
        placeholder={placeholder}
        aria-label={label}
      />
    </div>
  );
});
