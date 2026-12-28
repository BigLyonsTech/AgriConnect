import { useEffect, useState } from 'react';

/**
 * For actions that cannot be undone: the first click arms the button, the
 * second one acts. It disarms itself after 4 seconds.
 */
export default function ConfirmButton({ onConfirm, disabled, busy, children }) {
  const [armed, setArmed] = useState(false);

  useEffect(() => {
    if (!armed) return undefined;
    const timer = setTimeout(() => setArmed(false), 4000);
    return () => clearTimeout(timer);
  }, [armed]);

  const handleClick = () => {
    setArmed(!armed);
    if (armed) onConfirm();
  };

  let label = children;
  if (busy) label = 'Working…';
  else if (armed) label = 'Click to confirm';

  return (
    <button type="button" className={'btn-danger-sm' + (armed ? ' armed' : '')} disabled={disabled} onClick={handleClick}>
      {label}
    </button>
  );
}
