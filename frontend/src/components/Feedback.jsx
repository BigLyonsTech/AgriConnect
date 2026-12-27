/** Result of the last action: an error or a success notice. */
export function ActionMessage({ action }) {
  const hasFieldErrors = Object.keys(action.fieldErrors).length > 0;
  return (
    <>
      {action.error && (
        <div className="page-error" role="alert">
          {hasFieldErrors ? 'Please check the highlighted fields.' : action.error}
        </div>
      )}
      {action.notice && <div className="page-notice" role="status">{action.notice}</div>}
    </>
  );
}

/** What to show in place of (or above) a table: load error, loading, or the empty text. */
export function ListStatus({ list, empty }) {
  if (list.error) {
    return (
      <div className="page-error" role="alert">
        {list.error}{' '}
        <button type="button" className="btn-danger-sm" onClick={list.reload}>Retry</button>
      </div>
    );
  }
  if (list.loading) return <p className="page-empty">Loading…</p>;
  if (list.items.length === 0 && empty) return <p className="page-empty">{empty}</p>;
  return null;
}
