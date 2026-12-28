import { useCallback, useEffect, useState } from 'react';
import { extractErrorMessage } from '../utils/errors';

/**
 * Loads a list and keeps "still loading", "failed" and "really empty" apart.
 * Pass a loader defined outside the component, so it does not change per render.
 */
export function useList(loader, enabled = true) {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const reload = useCallback(async () => {
    try {
      setItems(await loader());
      setError('');
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [loader]);

  useEffect(() => {
    if (enabled) reload();
  }, [enabled, reload]);

  return { items, loading, error, reload };
}
