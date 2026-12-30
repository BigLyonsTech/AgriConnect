import { useEffect, useState, useSyncExternalStore } from 'react';
import { isWaiting, subscribeToWaiting } from '../api/wakeBackend';
import { FarmArt } from './FarmArt';

const SHOW_AFTER_MS = 2500;

/** Explains a long first wait. Not shown when the backend answers quickly. */
export default function WakeNotice() {
  const waiting = useSyncExternalStore(subscribeToWaiting, isWaiting);
  const [show, setShow] = useState(false);

  useEffect(() => {
    if (!waiting) return undefined;
    const timer = setTimeout(() => setShow(true), SHOW_AFTER_MS);
    return () => {
      clearTimeout(timer);
      setShow(false);
    };
  }, [waiting]);

  return (
    <div role="status">
      {show && (
        <div className="wake-notice">
          <FarmArt kind="poultry" />
          <div>
            <strong>Waking up the farm…</strong>
            <p>The server was resting. This can take a minute or two, then your page carries on by itself.</p>
          </div>
        </div>
      )}
    </div>
  );
}
