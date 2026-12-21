/**
 * JSON client for the Patchday API. Every call is same-origin and carries the
 * HttpOnly session cookie; a 401 anywhere outside the sign-in probe hands
 * control back to the app shell so it can return the user to /login.
 */

export class ApiError extends Error {
  constructor(status, payload) {
    super((payload && payload.message) || `Request failed with status ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = (payload && payload.errors) || {};
  }
}

let unauthorizedHandler = null;

export function onUnauthorized(handler) {
  unauthorizedHandler = handler;
}

async function request(method, path, body, options = {}) {
  const init = {
    method,
    credentials: 'same-origin',
    headers: { Accept: 'application/json' },
  };
  if (body !== undefined) {
    init.headers['Content-Type'] = 'application/json';
    init.body = JSON.stringify(body);
  }

  let response;
  try {
    response = await fetch(path, init);
  } catch (cause) {
    throw new ApiError(0, { message: 'Cannot reach the Patchday API. Is the server running?' });
  }

  if (response.status === 204) {
    return null;
  }

  const text = await response.text();
  let payload = null;
  if (text) {
    try {
      payload = JSON.parse(text);
    } catch (cause) {
      payload = { message: text };
    }
  }

  if (response.status === 401 && !options.skipAuthRedirect && unauthorizedHandler) {
    unauthorizedHandler();
  }

  if (!response.ok) {
    throw new ApiError(response.status, payload);
  }
  return payload;
}

export const api = {
  get: (path, options) => request('GET', path, undefined, options),
  post: (path, body, options) => request('POST', path, body === undefined ? {} : body, options),
  put: (path, body, options) => request('PUT', path, body === undefined ? {} : body, options),
  patch: (path, body, options) => request('PATCH', path, body === undefined ? {} : body, options),
  del: (path, options) => request('DELETE', path, undefined, options),
};
