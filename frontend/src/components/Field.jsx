import { cloneElement, useId } from 'react';

/** A labelled input with its validation message underneath. Wraps exactly one input or select. */
export default function Field({ label, error, children }) {
  const errorId = useId();
  return (
    <label>
      {label}
      {cloneElement(children, error ? { 'aria-invalid': true, 'aria-describedby': errorId } : {})}
      {error && <span id={errorId} className="field-error">{error}</span>}
    </label>
  );
}
