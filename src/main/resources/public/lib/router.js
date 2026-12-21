/**
 * History-based router. Page modules only ever see a matched route plus its
 * path parameters; links are ordinary <a data-link href> elements so the
 * browser keeps its normal affordances (middle-click, copy link, keyboard).
 */

function segments(path) {
  return path.split('?')[0].split('/').filter((part) => part.length > 0);
}

export function matchRoute(routes, path) {
  const requested = segments(path);
  for (const route of routes) {
    const expected = segments(route.path);
    if (expected.length !== requested.length) {
      continue;
    }
    const params = {};
    let matched = true;
    for (let i = 0; i < expected.length; i += 1) {
      if (expected[i].startsWith(':')) {
        params[expected[i].slice(1)] = decodeURIComponent(requested[i]);
      } else if (expected[i] !== requested[i]) {
        matched = false;
        break;
      }
    }
    if (matched) {
      return { route, params };
    }
  }
  return null;
}

export function createRouter({ routes, fallback, onChange }) {
  let current = null;

  function resolve() {
    const path = window.location.pathname || '/';
    const match = matchRoute(routes, path);
    current = match
      ? { route: match.route, params: match.params, path }
      : { route: fallback, params: {}, path };
    onChange(current);
  }

  function navigate(path, { replace = false } = {}) {
    if (replace) {
      window.history.replaceState({}, '', path);
    } else {
      window.history.pushState({}, '', path);
    }
    resolve();
  }

  window.addEventListener('popstate', resolve);

  document.addEventListener('click', (event) => {
    if (event.defaultPrevented || event.button !== 0) {
      return;
    }
    if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) {
      return;
    }
    const anchor = event.target.closest('a[data-link]');
    if (!anchor) {
      return;
    }
    const href = anchor.getAttribute('href');
    if (!href || !href.startsWith('/')) {
      return;
    }
    event.preventDefault();
    navigate(href);
  });

  return {
    start: resolve,
    navigate,
    current: () => current,
  };
}
