/**
 * Render's free plan stops the backend after 15 quiet minutes, and starting it
 * again can take longer than a normal request may last. So requests first wait
 * until the health endpoint answers. Nothing is sent twice: only the health
 * check is repeated, never an order or a payment.
 */
export const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

const AWAKE_FOR_MS = 10 * 60 * 1000; // Trust an answer for less than Render's 15 minutes.
const GIVE_UP_AFTER_MS = 3 * 60 * 1000;
const CHECK_TIMEOUT_MS = 30 * 1000;
const PAUSE_MS = 2000;

let lastAnswerAt = 0;
let waking = null;
let waiting = 0;
const listeners = new Set();

const pause = (ms) => new Promise((resolve) => { setTimeout(resolve, ms); });

function setWaiting(count) {
  waiting = count;
  listeners.forEach((listener) => listener());
}

async function isUp() {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), CHECK_TIMEOUT_MS);
  try {
    const response = await fetch(`${baseURL}/actuator/health`, { cache: 'no-store', signal: controller.signal });
    return response.ok;
  } catch {
    return false; // No answer yet, or an error page from the host while it starts.
  } finally {
    clearTimeout(timer);
  }
}

async function checkUntilUp() {
  const giveUpAt = Date.now() + GIVE_UP_AFTER_MS;
  while (!(await isUp())) {
    if (Date.now() >= giveUpAt) return; // Let the request go out and report its own error.
    await pause(PAUSE_MS);
  }
  lastAnswerAt = Date.now();
}

/** Starts waking the backend. Safe to call often: calls share one check. */
export function wakeBackend() {
  if (Date.now() - lastAnswerAt < AWAKE_FOR_MS) return Promise.resolve();
  waking ??= checkUntilUp().finally(() => { waking = null; });
  return waking;
}

/** Resolves when the backend is up, or when it is time to give up waiting. */
export async function untilAwake() {
  if (Date.now() - lastAnswerAt < AWAKE_FOR_MS) return;
  setWaiting(waiting + 1);
  try {
    await wakeBackend();
  } finally {
    setWaiting(waiting - 1);
  }
}

export function backendAnswered() {
  lastAnswerAt = Date.now();
}

/** After a request without a reply, check again before the next one. */
export function backendSilent() {
  lastAnswerAt = 0;
}

export function subscribeToWaiting(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export const isWaiting = () => waiting > 0;
