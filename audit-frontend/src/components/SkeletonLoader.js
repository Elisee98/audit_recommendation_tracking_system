import './SkeletonLoader.css';

/**
 * Reusable skeleton shimmer components.
 *
 * Usage:
 *   {loading && <SkeletonTable rows={5} cols={4} />}
 *   {loading && <SkeletonCards count={3} />}
 *   {loading && <SkeletonForm fields={4} />}
 */

export function SkeletonLine({ width = '100%', height = 14, style }) {
  return (
    <div
      className="skeleton skeleton-text"
      style={{ width, height, ...style }}
    />
  );
}

export function SkeletonTable({ rows = 5, cols = 4 }) {
  return (
    <table className="skeleton-table" aria-hidden="true">
      <thead>
        <tr>
          {Array.from({ length: cols }).map((_, i) => (
            <th key={i} style={{ padding: '12px 8px' }}>
              <div className="skeleton skeleton-text" style={{ width: '70%' }} />
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {Array.from({ length: rows }).map((_, r) => (
          <tr key={r}>
            {Array.from({ length: cols }).map((_, c) => (
              <td key={c}>
                <div
                  className="skeleton skeleton-text"
                  style={{ width: `${60 + Math.random() * 30}%` }}
                />
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}

export function SkeletonCards({ count = 3 }) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }} aria-hidden="true">
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="skeleton skeleton-card" />
      ))}
    </div>
  );
}

export function SkeletonForm({ fields = 4 }) {
  return (
    <div className="skeleton-block" aria-hidden="true">
      <div className="skeleton skeleton-title" />
      {Array.from({ length: fields }).map((_, i) => (
        <div key={i} style={{ marginBottom: 16 }}>
          <div className="skeleton skeleton-text" style={{ width: '30%', marginBottom: 6 }} />
          <div className="skeleton" style={{ height: 38, borderRadius: 8 }} />
        </div>
      ))}
      <div className="skeleton skeleton-btn" />
    </div>
  );
}
