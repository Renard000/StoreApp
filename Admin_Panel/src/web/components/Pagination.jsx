import { memo } from 'react';

/** Numéros affichés : première, dernière, et les voisines de la page courante. */
function pageWindow(page, pages, radius = 1) {
  const set = new Set([1, pages]);
  for (let p = page - radius; p <= page + radius; p += 1) if (p >= 1 && p <= pages) set.add(p);
  const sorted = [...set].sort((a, b) => a - b);
  return sorted.flatMap((p, i) => (i > 0 && p - sorted[i - 1] > 1 ? [`gap-${p}`, p] : [p]));
}

export const Pagination = memo(function Pagination({ page, pages, onChange }) {
  if (pages <= 1) return null;
  return (
    <nav aria-label="Pagination">
      <ul className="pagination pagination-sm mb-0">
        <li className={`page-item${page <= 1 ? ' disabled' : ''}`}>
          <button type="button" className="page-link" onClick={() => onChange(page - 1)} aria-label="Page précédente">
            <i className="fa-solid fa-chevron-left" aria-hidden="true" />
          </button>
        </li>
        {pageWindow(page, pages).map((item) => (typeof item === 'string'
          ? <li key={item} className="page-item disabled"><span className="page-link">…</span></li>
          : (
            <li key={item} className={`page-item${item === page ? ' active' : ''}`}>
              <button type="button" className="page-link" onClick={() => onChange(item)} aria-current={item === page ? 'page' : undefined}>
                {item}
              </button>
            </li>
          )))}
        <li className={`page-item${page >= pages ? ' disabled' : ''}`}>
          <button type="button" className="page-link" onClick={() => onChange(page + 1)} aria-label="Page suivante">
            <i className="fa-solid fa-chevron-right" aria-hidden="true" />
          </button>
        </li>
      </ul>
    </nav>
  );
});
