/**
 * Extracts a human-readable message from an axios error, matching the
 * shape returned by the backend's GlobalExceptionHandler:
 *   { timestamp, status, error, message, fieldErrors? }
 *
 * The fallback is only for a reply without a usable message. No reply at
 * all is a connection problem and always says so.
 */
export function extractErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  if (error?.isAxiosError && !error.response) {
    return error.code === 'ECONNABORTED'
      ? 'The server took too long to answer. Check whether your change was saved before trying again.'
      : "Can't reach the server. Check your connection and try again.";
  }

  const firstField = Object.values(extractFieldErrors(error))[0];
  return firstField || error?.response?.data?.message || fallback;
}

/** Validation messages keyed by field name, or an empty object. */
export function extractFieldErrors(error) {
  const fieldErrors = error?.response?.data?.fieldErrors;
  return fieldErrors && typeof fieldErrors === 'object' ? fieldErrors : {};
}
