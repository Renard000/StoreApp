import { memo } from 'react';
import { formatNumber } from '../utils/format';

/** Barres horizontales (classements). Pur SVG/CSS : aucune bibliothèque de graphiques. */
export const BarList = memo(function BarList({ rows, labelKey = 'label', valueKey = 'n', empty = 'Aucune donnée', tone = 'primary', format = formatNumber }) {
  if (!rows?.length) return <p className="text-body-secondary small mb-0">{empty}</p>;
  const max = Math.max(...rows.map((r) => r[valueKey] || 0), 1);
  return (
    <ul className="bar-list">
      {rows.map((r, i) => (
        <li key={`${r[labelKey]}-${i}`}>
          <div className="bar-list__label" title={r[labelKey]}>{r[labelKey]}</div>
          <div className="bar-list__track"><span className={`bar-list__bar tone-bg-${tone}`} style={{ width: `${(100 * (r[valueKey] || 0)) / max}%` }} /></div>
          <div className="bar-list__value">{format(r[valueKey])}</div>
        </li>
      ))}
    </ul>
  );
});

const SERIES = [
  { key: 'view', label: 'Consultations', color: '#6366f1' },
  { key: 'search', label: 'Recherches', color: '#0ea5e9' },
  { key: 'add_to_cart', label: 'Ajouts au panier', color: '#f59e0b' },
  { key: 'purchase', label: 'Achats', color: '#10b981' },
];

/** Courbes d'activité par jour. */
export const ActivityChart = memo(function ActivityChart({ days }) {
  if (!days?.length) return <p className="text-body-secondary small mb-0">Pas encore d'activité enregistrée.</p>;
  const W = 640, H = 200, P = 28;
  const max = Math.max(1, ...days.flatMap((d) => SERIES.map((s) => d[s.key] || 0)));
  const x = (i) => P + (days.length === 1 ? (W - 2 * P) / 2 : (i * (W - 2 * P)) / (days.length - 1));
  const y = (v) => H - P - (v * (H - 2 * P)) / max;
  return (
    <div>
      <svg viewBox={`0 0 ${W} ${H}`} className="w-100" role="img" aria-label="Activité par jour">
        {[0, 0.5, 1].map((t) => <line key={t} x1={P} x2={W - P} y1={y(max * t)} y2={y(max * t)} className="chart-grid" />)}
        <text x={4} y={y(max) + 4} className="chart-axis">{formatNumber(max)}</text>
        {SERIES.map((s) => (
          <polyline key={s.key} fill="none" stroke={s.color} strokeWidth="2.5" strokeLinejoin="round"
            points={days.map((d, i) => `${x(i)},${y(d[s.key] || 0)}`).join(' ')} />
        ))}
        <text x={P} y={H - 6} className="chart-axis">{days[0].day}</text>
        <text x={W - P} y={H - 6} textAnchor="end" className="chart-axis">{days[days.length - 1].day}</text>
      </svg>
      <div className="d-flex flex-wrap gap-3 small">
        {SERIES.map((s) => <span key={s.key}><span className="legend-dot" style={{ background: s.color }} />{s.label}</span>)}
      </div>
    </div>
  );
});

/** Entonnoir de conversion : clients qui consultent → ajoutent au panier → achètent. */
export const Funnel = memo(function Funnel({ funnel }) {
  const steps = [
    { label: 'Ont consulté', n: funnel?.view ?? 0 },
    { label: 'Ont ajouté au panier', n: funnel?.add_to_cart ?? 0 },
    { label: 'Ont acheté', n: funnel?.purchase ?? 0 },
  ];
  const top = Math.max(1, steps[0].n);
  return (
    <div className="funnel">
      {steps.map((s, i) => (
        <div key={s.label} className="funnel__step" style={{ width: `${Math.max(18, (100 * s.n) / top)}%` }}>
          <strong>{formatNumber(s.n)}</strong> <span>{s.label}</span>
          {i > 0 && steps[i - 1].n > 0 && <em>{Math.round((100 * s.n) / steps[i - 1].n)} %</em>}
        </div>
      ))}
    </div>
  );
});
