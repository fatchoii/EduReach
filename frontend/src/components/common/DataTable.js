import React, { useState } from 'react';
import { Pager } from './Pager';

/**
 * A table that splits long lists into pages (10 per page by default).
 * Pass pageSize={0} to show every row. The page controls only appear when needed.
 */
export const DataTable = ({ cols, rows, onRow, pageSize = 10 }) => {
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(pageSize);

  const paged = pageSize > 0;
  const perPage = paged ? size : rows.length || 1;
  const pages = Math.max(1, Math.ceil(rows.length / perPage));
  const current = Math.min(page, pages); // stay valid when rows are removed
  const start = paged ? (current - 1) * perPage : 0;
  const visible = paged ? rows.slice(start, start + perPage) : rows;

  return (
    <div className="tw">
      <table>
        <thead>
          <tr>
            {cols.map((c) => (
              <th key={c}>{c}</th>
            ))}
          </tr>
        </thead>

        <tbody>
          {visible.map((r, k) => {
            const i = start + k; // index in the full list
            return (
              <tr
                key={i}
                onClick={onRow && (() => onRow(i))}
                className={onRow ? 'click' : ''}
              >
                {r.map((c, j) => (
                  <td key={j} data-l={cols[j]}>
                    {c}
                  </td>
                ))}
              </tr>
            );
          })}
        </tbody>
      </table>

      {paged && rows.length > 10 && (
        <Pager
          total={rows.length}
          page={current}
          size={size}
          onPage={setPage}
          onSize={(s) => {
            setSize(s);
            setPage(1);
          }}
        />
      )}
    </div>
  );
};
