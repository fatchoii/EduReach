import React from 'react';

// 1 ... 4 5 6 ... 12: always show first, last and the pages around the current one.
const windowOf = (page, pages) => {
  if (pages <= 7) return Array.from({ length: pages }, (_, i) => i + 1);
  const shown = new Set([1, pages, page - 1, page, page + 1]);
  const list = [...shown].filter((n) => n >= 1 && n <= pages).sort((a, b) => a - b);
  const out = [];
  list.forEach((n, i) => {
    if (i > 0 && n - list[i - 1] > 1) out.push(`gap${n}`);
    out.push(n);
  });
  return out;
};

/** Page numbers, Previous/Next and a rows-per-page choice. Pages start at 1. */
export const Pager = ({ total, page, size, onPage, onSize, sizes = [10, 25, 50] }) => {
  const pages = Math.max(1, Math.ceil(total / size));
  const from = total === 0 ? 0 : (page - 1) * size + 1;
  const to = Math.min(page * size, total);

  return (
    <div className="pager">
      <small className="muted">
        Showing {from}–{to} of {total}
      </small>

      <div className="pages">
        <button type="button" className="btn ghost" disabled={page <= 1} onClick={() => onPage(page - 1)}>
          Prev
        </button>
        {windowOf(page, pages).map((n) =>
          typeof n === 'string' ? (
            <span key={n} className="gap">
              …
            </span>
          ) : (
            <button
              type="button"
              key={n}
              className={`btn ${n === page ? 'primary' : 'ghost'}`}
              aria-current={n === page ? 'page' : undefined}
              onClick={() => onPage(n)}
            >
              {n}
            </button>
          )
        )}
        <button type="button" className="btn ghost" disabled={page >= pages} onClick={() => onPage(page + 1)}>
          Next
        </button>
      </div>

      <label className="per-page">
        <small className="muted">Rows</small>
        <select value={size} onChange={(e) => onSize(Number(e.target.value))}>
          {sizes.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
      </label>
    </div>
  );
};
