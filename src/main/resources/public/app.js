import { api, ApiError, onUnauthorized } from './lib/api.js';
import { el, mount, clear } from './lib/dom.js';
import { createRouter } from './lib/router.js';
import * as loginPage from './pages/login.js';
import * as dashboardPage from './pages/dashboard.js';
import * as hostsPage from './pages/hosts.js';
import * as hostDetailPage from './pages/host-detail.js';
import * as errataPage from './pages/errata.js';
import * as windowsPage from './pages/windows.js';
import * as groupsPage from './pages/groups.js';

const NAV_ITEMS = [
  { href: '/dashboard', label: 'Dashboard' },
  { href: '/hosts', label: 'Hosts' },
  { href: '/errata', label: 'Errata' },
  { href: '/windows', label: 'Windows' },
  { href: '/groups', label: 'Groups' },
];

const ROUTES = [
  { path: '/login', page: loginPage, public: true, title: 'Sign in', trail: ['auth', 'sign in'] },
  { path: '/dashboard', page: dashboardPage, title: 'Dashboard', trail: ['console', 'dashboard'] },
  { path: '/hosts', page: hostsPage, title: 'Hosts', trail: ['console', 'hosts'] },
  { path: '/hosts/:id', page: hostDetailPage, title: 'Host', trail: ['console', 'hosts', 'detail'] },
  { path: '/errata', page: errataPage, title: 'Errata', trail: ['console', 'errata'] },
  { path: '/windows', page: windowsPage, title: 'Maintenance windows', trail: ['console', 'windows'] },
  { path: '/groups', page: groupsPage, title: 'Host groups', trail: ['console', 'groups'] },
];

const FALLBACK = {
  path: '*',
  title: 'Not found',
  trail: ['console', '404'],
  page: {
    render(container, ctx) {
      mount(container,
        el('div', { class: 'state-empty' },
          el('p', { class: 'title', text: 'That page does not exist.' }),
          el('p', { text: 'The console has no route for this address.' }),
          el('a', { class: 'btn', href: '/dashboard', 'data-link': '' }, 'Back to the dashboard')));
    },
  },
};

const state = {
  user: null,
  sessionExpired: false,
};

const root = document.getElementById('root');
let shell = null;

const router = createRouter({
  routes: ROUTES,
  fallback: FALLBACK,
  onChange: handleRoute,
});

const ctx = {
  get user() {
    return state.user;
  },
  get sessionExpired() {
    return state.sessionExpired;
  },
  navigate: (path, options) => router.navigate(path, options),
  setUser(user) {
    state.user = user;
    state.sessionExpired = false;
    shell = null;
  },
  signOut,
};

onUnauthorized(() => {
  if (!state.user) {
    return;
  }
  state.user = null;
  state.sessionExpired = true;
  shell = null;
  router.navigate('/login', { replace: true });
});

function buildShell(user) {
  const navLinks = NAV_ITEMS.map((item) => el('a', {
    class: 'nav-link',
    href: item.href,
    'data-link': '',
    dataset: { route: item.href },
  },
  el('span', { class: 'glyph', 'aria-hidden': 'true' }, '>'),
  el('span', { text: item.label })));

  const crumbs = el('div', { class: 'crumbs' });
  const content = el('main', { class: 'content', id: 'main-content' });

  const signOutButton = el('button', {
    type: 'button',
    class: 'btn btn-sm',
    onclick: signOut,
  }, 'Sign out');

  const sidebar = el('aside', { class: 'sidebar' },
    el('div', { class: 'brand' },
      el('p', { class: 'wordmark' },
        el('span', { class: 'prompt', text: '$' }),
        el('span', { text: 'patchday' }),
        el('span', { class: 'cursor', 'aria-hidden': 'true' })),
      el('p', { class: 'brand-tag', text: 'OS patch compliance' })),
    el('nav', { class: 'nav', 'aria-label': 'Main' },
      el('p', { class: 'nav-label', text: 'console' }),
      navLinks),
    el('div', { class: 'sidebar-foot' },
      el('div', { class: 'identity' },
        el('p', { class: 'identity-name', text: user.displayName }),
        el('p', { class: 'identity-mail', text: user.email })),
      signOutButton));

  const topbar = el('header', { class: 'topbar' },
    crumbs,
    el('div', { class: 'topbar-meta' },
      el('span', { text: `role ${user.role} · h2` })));

  const shellEl = el('div', { class: 'shell' },
    sidebar,
    el('div', { class: 'main' }, topbar, content));

  mount(root, shellEl);
  return { el: shellEl, content, crumbs, navLinks };
}

function ensureShell(user) {
  if (!shell || shell.userId !== user.id) {
    shell = buildShell(user);
    shell.userId = user.id;
  }
  return shell;
}

function setActiveNav(path) {
  if (!shell) {
    return;
  }
  for (const link of shell.navLinks) {
    const route = link.dataset.route;
    const active = path === route || path.startsWith(`${route}/`);
    if (active) {
      link.setAttribute('aria-current', 'page');
    } else {
      link.removeAttribute('aria-current');
    }
  }
}

function setCrumbs(trail) {
  if (!shell) {
    return;
  }
  clear(shell.crumbs);
  trail.forEach((part, index) => {
    if (index > 0) {
      shell.crumbs.appendChild(el('span', { class: 'sep', text: '>' }));
    }
    shell.crumbs.appendChild(el('span', { text: part }));
  });
}

async function handleRoute(match) {
  const route = match.route;
  const path = match.path === '/' ? '/dashboard' : match.path;

  if (match.path === '/') {
    router.navigate('/dashboard', { replace: true });
    return;
  }

  if (route.public) {
    shell = null;
    state.sessionExpired = route.path === '/login' ? state.sessionExpired : false;
    document.title = `${route.title} · Patchday`;
    route.page.render(root, { ...ctx, params: match.params, path });
    return;
  }

  if (!state.user) {
    router.navigate('/login', { replace: true });
    return;
  }

  const active = ensureShell(state.user);
  setActiveNav(path);
  setCrumbs(route.trail);
  document.title = `${route.title} · Patchday`;
  clear(active.content);

  try {
    await route.page.render(active.content, { ...ctx, params: match.params, path });
  } catch (error) {
    const message = error instanceof ApiError
      ? error.message
      : 'Something went wrong while rendering this page.';
    mount(active.content, el('div', { class: 'banner', role: 'alert' }, el('span', { text: message })));
    if (!(error instanceof ApiError)) {
      console.error(error);
    }
  }
}

async function signOut() {
  try {
    await api.post('/api/auth/logout', {}, { skipAuthRedirect: true });
  } catch (error) {
    console.warn('Sign out request failed', error);
  }
  state.user = null;
  state.sessionExpired = false;
  shell = null;
  router.navigate('/login', { replace: true });
}

async function boot() {
  let user = null;
  try {
    user = await api.get('/api/auth/me', { skipAuthRedirect: true });
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) {
      mount(root, el('div', { class: 'login-screen' },
        el('div', { class: 'login-card' },
          el('h1', { class: 'login-title', text: 'Patchday is unreachable' }),
          el('p', { class: 'login-sub', text: error.message }),
          el('button', { class: 'btn btn-primary', type: 'button', onclick: () => window.location.reload() }, 'Retry'))));
      return;
    }
  }
  state.user = user;
  const current = window.location.pathname;
  if (user && (current === '/' || current === '/login')) {
    router.navigate('/dashboard', { replace: true });
    return;
  }
  router.start();
}

boot();
