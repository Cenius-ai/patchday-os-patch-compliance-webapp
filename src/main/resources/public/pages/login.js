import { api, ApiError } from '../lib/api.js';
import { el, mount, clear, createField, applyFieldErrors, infoBanner, errorBanner } from '../lib/dom.js';

const EMAIL_PATTERN = /^[^@\s]+@[^@\s.]+\.[^@\s]{2,}$/;
const DEMO_EMAIL = 'cenius@cenius.ai';
const DEMO_PASSWORD = 'cenius';

function nextPath() {
  const params = new URLSearchParams(window.location.search);
  const next = params.get('next');
  if (next && next.startsWith('/') && !next.startsWith('//')) {
    return next;
  }
  return '/dashboard';
}

export function render(root, ctx) {
  document.title = 'Sign in · Patchday';

  const emailField = createField({
    label: 'Email',
    name: 'email',
    type: 'email',
    autocomplete: 'username',
    placeholder: 'ops@example.com',
    required: true,
    value: '',
  });
  emailField.input.autofocus = true;

  const passwordField = createField({
    label: 'Password',
    name: 'password',
    type: 'password',
    autocomplete: 'current-password',
    placeholder: '••••••••',
    required: true,
  });

  const toggle = el('button', {
    type: 'button',
    class: 'btn btn-sm',
    'aria-pressed': 'false',
    'aria-label': 'Show password',
    style: 'min-height:38px',
  }, 'Show');

  toggle.addEventListener('click', () => {
    const showing = passwordField.input.type === 'text';
    passwordField.input.type = showing ? 'password' : 'text';
    toggle.setAttribute('aria-pressed', String(!showing));
    toggle.setAttribute('aria-label', showing ? 'Show password' : 'Hide password');
    toggle.textContent = showing ? 'Show' : 'Hide';
    passwordField.input.focus();
  });

  const banner = el('div', { class: 'banner-slot' });
  const submit = el('button', { type: 'submit', class: 'btn btn-primary btn-block' }, 'Sign in');

  const form = el('form', { class: 'login-form', novalidate: true },
    emailField.wrap,
    el('div', { class: 'password-wrap' }, passwordField.wrap, toggle),
    banner,
    submit);

  let busy = false;

  function showBanner(node) {
    mount(banner, node);
  }

  function setBusy(next) {
    busy = next;
    submit.disabled = next;
    submit.textContent = next ? 'Signing in…' : 'Sign in';
  }

  async function submitForm(event) {
    if (event) {
      event.preventDefault();
    }
    if (busy) {
      return;
    }
    const email = emailField.value.trim();
    const password = passwordField.value;
    const errors = {};
    if (!email) {
      errors.email = 'Enter your email address.';
    } else if (!EMAIL_PATTERN.test(email)) {
      errors.email = 'Enter a valid email address, for example ops@example.com.';
    }
    if (!password) {
      errors.password = 'Enter your password.';
    }
    applyFieldErrors([emailField, passwordField], errors);
    if (Object.keys(errors).length > 0) {
      showBanner(errorBanner('Check the highlighted fields and try again.'));
      return;
    }

    setBusy(true);
    clear(banner);
    try {
      const user = await api.post('/api/auth/login', { email, password }, { skipAuthRedirect: true });
      ctx.setUser(user);
      ctx.navigate(nextPath(), { replace: true });
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        passwordField.value = '';
        passwordField.focus();
        showBanner(errorBanner('Invalid email or password.'));
      } else if (error instanceof ApiError && Object.keys(error.fieldErrors || {}).length > 0) {
        applyFieldErrors([emailField, passwordField], error.fieldErrors);
        showBanner(errorBanner(error.message));
      } else {
        showBanner(errorBanner(
          error instanceof ApiError ? error.message : 'Unable to sign in right now.',
          () => submitForm(null)));
      }
    } finally {
      setBusy(false);
    }
  }

  form.addEventListener('submit', submitForm);

  const demoButton = el('button', { type: 'button', class: 'btn btn-sm' }, 'Use demo credentials');
  demoButton.addEventListener('click', () => {
    emailField.value = DEMO_EMAIL;
    passwordField.value = DEMO_PASSWORD;
    applyFieldErrors([emailField, passwordField], {});
    passwordField.focus();
  });

  const demoHint = el('div', { class: 'demo-hint' },
    el('p', { class: 'label', text: 'Demo account' }),
    el('code', { text: `Demo: ${DEMO_EMAIL} / ${DEMO_PASSWORD}` }),
    el('p', { class: 'field-hint', text: 'Seeded on first boot — safe to explore.' }),
    demoButton);

  const card = el('div', { class: 'login-card' },
    el('div', { class: 'login-head' },
      el('p', { class: 'wordmark' },
        el('span', { class: 'prompt', text: '$' }),
        el('span', { text: 'patchday' }),
        el('span', { class: 'cursor', 'aria-hidden': 'true' })),
      el('h1', { class: 'login-title', text: 'Sign in to the patch console' }),
      el('p', { class: 'login-sub', text: 'Track pending errata, maintenance windows and compliance per host group.' })),
    ctx.sessionExpired
      ? infoBanner('Your session expired. Sign in to pick up where you left off.')
      : null,
    form,
    demoHint,
    el('div', { class: 'login-foot' },
      el('span', { text: 'Micronaut 4 · H2' }),
      el('span', {}, 'need help? ', el('kbd', {}, 'man patchday'))));

  mount(root, el('div', { class: 'login-screen' }, card));
  emailField.focus();
}
