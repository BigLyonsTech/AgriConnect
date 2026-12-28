import { useCallback, useRef, useState } from 'react';
import { extractErrorMessage, extractFieldErrors } from '../utils/errors';

const IDLE = { busy: null, error: '', fieldErrors: {}, notice: '' };

/**
 * Runs one request at a time and tracks its outcome. A second click while a
 * request is in flight is ignored, so it cannot create a duplicate record.
 *
 * `busy` is the key of the running action (null when idle), which lets a
 * page show progress on the right button.
 */
export function useAction() {
  const [state, setState] = useState(IDLE);
  const running = useRef(false);

  /** Resolves to true on success, false if it failed or was ignored. */
  const run = useCallback(async (request, { key = 'submit', success = '', fallback } = {}) => {
    if (running.current) return false;
    running.current = true;
    setState({ ...IDLE, busy: key });
    try {
      const result = await request();
      setState({ ...IDLE, notice: typeof success === 'function' ? success(result) : success });
      return true;
    } catch (err) {
      setState({ ...IDLE, error: extractErrorMessage(err, fallback), fieldErrors: extractFieldErrors(err) });
      return false;
    } finally {
      running.current = false;
    }
  }, []);

  return { ...state, run };
}
