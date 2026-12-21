/**
 * Tiny DOM helpers. Everything renders through createElement/textContent so no
 * user-supplied value ever reaches innerHTML.
 */

export function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs || {})) {
    if (value === null || value === undefined || value === false) {
      continue;
    }
    if (key === 'class') {
      node.className = value;
    } else if (key === 'text') {
      node.textContent = value;
    } else if (key === 'dataset') {
      Object.assign(node.dataset, value);
    } else if (key.startsWith('on') && typeof value === 'function') {
      node.addEventListener(key.slice(2).toLowerCase(), value);
    } else if (key === 'value') {
      node.value = value;
    } else if (key === 'checked' || key === 'disabled' || key === 'selected' || key === 'hidden') {
      node[key] = Boolean(value);
    } else {
      node.setAttribute(key, value === true ? '' : String(value));
    }
  }
  append(node, children);
  return node;
}

export function append(parent, children) {
  for (const child of children) {
    if (child === null || child === undefined || child === false) {
      continue;
    }
    if (Array.isArray(child)) {
      append(parent, child);
    } else if (child instanceof Node) {
      parent.appendChild(child);
    } else {
      parent.appendChild(document.createTextNode(String(child)));
    }
  }
  return parent;
}

export function clear(node) {
  while (node.firstChild) {
    node.removeChild(node.firstChild);
  }
  return node;
}

export function mount(parent, ...children) {
  clear(parent);
  append(parent, children);
  return parent;
}

/* --- formatting ----------------------------------------------------------- */

const DATE = new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
const DATE_TIME = new Intl.DateTimeFormat('en-GB', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
});

function toDate(value) {
  if (!value) {
    return null;
  }
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}

export function fmtDate(value) {
  const date = toDate(value);
  return date ? DATE.format(date) : '—';
}

export function fmtDateTime(value) {
  const date = toDate(value);
  return date ? DATE_TIME.format(date).replace(',', '') : '—';
}

export function relativeTime(value) {
  const date = toDate(value);
  if (!date) {
    return '—';
  }
  const diffMs = Date.now() - date.getTime();
  const minutes = Math.round(diffMs / 60000);
  if (minutes < 0) {
    return 'just now';
  }
  if (minutes < 1) {
    return 'just now';
  }
  if (minutes < 60) {
    return `${minutes} min ago`;
  }
  const hours = Math.round(minutes / 60);
  if (hours < 24) {
    return `${hours} h ago`;
  }
  const days = Math.round(hours / 24);
  if (days < 30) {
    return `${days} d ago`;
  }
  return fmtDate(value);
}

export function plural(count, singular, pluralForm = `${singular}s`) {
  return `${count} ${count === 1 ? singular : pluralForm}`;
}

export function band(percent) {
  if (percent >= 90) {
    return 'ok';
  }
  if (percent >= 70) {
    return 'warn';
  }
  return 'bad';
}

/* --- small components ----------------------------------------------------- */

export function severityBadge(severity) {
  return el('span', { class: `badge badge-${String(severity).toLowerCase()}`, text: severity });
}

export function statusBadge(status) {
  const key = String(status).toLowerCase();
  return el('span', { class: `badge badge-${key}`, text: status });
}

export function meter(percent) {
  const wrapper = el('div', { class: `meter band-${band(percent)}`, role: 'presentation' });
  wrapper.appendChild(el('span', { style: `width:${Math.max(0, Math.min(100, percent))}%` }));
  return wrapper;
}

export function skeletonRows(count = 5) {
  const wrap = el('div', { class: 'skeleton-rows', 'aria-hidden': 'true' });
  for (let i = 0; i < count; i += 1) {
    wrap.appendChild(el('span', { class: 'skeleton', style: `width:${60 + ((i * 13) % 35)}%` }));
  }
  return wrap;
}

export function emptyState({ title, description, action }) {
  return el('div', { class: 'state-empty' },
    el('p', { class: 'title', text: title }),
    description ? el('p', { text: description }) : null,
    action || null);
}

export function errorBanner(message, onRetry) {
  return el('div', { class: 'banner', role: 'alert' },
    el('span', { text: message }),
    onRetry ? el('button', { class: 'btn btn-sm', type: 'button', onclick: onRetry }, 'Retry') : null);
}

export function warnBanner(message) {
  return el('div', { class: 'banner warn', role: 'status' }, el('span', { text: message }));
}

export function infoBanner(message) {
  return el('div', { class: 'banner info', role: 'status' }, el('span', { text: message }));
}

/* --- toasts --------------------------------------------------------------- */

export function toast(message, kind = 'ok') {
  const region = document.getElementById('toast-region');
  if (!region) {
    return;
  }
  const node = el('div', { class: `toast ${kind}`, text: message });
  region.appendChild(node);
  window.setTimeout(() => {
    node.remove();
  }, 4200);
}

/* --- dialogs -------------------------------------------------------------- */

export function createDialog(title, { onClose } = {}) {
  const dialog = el('dialog', { class: 'app-dialog' });
  const closeButton = el('button', {
    type: 'button',
    class: 'dialog-close',
    'aria-label': 'Close dialog',
    onclick: () => close(),
  }, '×');
  const body = el('div', { class: 'dialog-body' });
  dialog.appendChild(el('div', { class: 'dialog-head' },
    el('h2', { class: 'dialog-title', text: title }),
    closeButton));
  dialog.appendChild(body);

  function close() {
    if (dialog.open) {
      dialog.close();
    }
    dialog.remove();
    if (onClose) {
      onClose();
    }
  }

  dialog.addEventListener('cancel', (event) => {
    event.preventDefault();
    close();
  });

  document.body.appendChild(dialog);
  dialog.showModal();
  return { dialog, body, close };
}

/* --- form fields ---------------------------------------------------------- */

let fieldSeq = 0;

export function createField(config) {
  fieldSeq += 1;
  const id = `field-${config.name}-${fieldSeq}`;
  const attrs = { id, name: config.name, ...(config.attrs || {}) };
  let input;
  if (config.options) {
    input = el('select', attrs);
    for (const option of config.options) {
      input.appendChild(el('option', { value: option.value }, option.label));
    }
    input.value = config.value === undefined || config.value === null ? '' : String(config.value);
  } else if (config.type === 'textarea') {
    input = el('textarea', attrs);
    input.value = config.value || '';
  } else {
    input = el('input', { ...attrs, type: config.type || 'text' });
    input.value = config.value === undefined || config.value === null ? '' : String(config.value);
  }
  if (config.required) {
    input.required = true;
  }
  if (config.placeholder) {
    input.placeholder = config.placeholder;
  }
  if (config.autocomplete) {
    input.autocomplete = config.autocomplete;
  }
  if (config.min !== undefined) {
    input.min = config.min;
  }
  if (config.max !== undefined) {
    input.max = config.max;
  }

  const error = el('p', { class: 'field-error', role: 'alert' });
  const wrap = el('div', { class: `field${config.span === 2 ? ' span-2' : ''}` },
    el('label', { for: id, text: config.label }),
    input,
    config.hint ? el('p', { class: 'field-hint', text: config.hint }) : null,
    error);

  return {
    wrap,
    input,
    name: config.name,
    get value() {
      return input.value;
    },
    set value(next) {
      input.value = next;
    },
    setError(message) {
      error.textContent = message || '';
      if (message) {
        input.setAttribute('aria-invalid', 'true');
      } else {
        input.removeAttribute('aria-invalid');
      }
    },
    focus() {
      input.focus();
    },
  };
}

export function applyFieldErrors(fields, errors) {
  let firstInvalid = null;
  for (const field of fields) {
    const message = errors ? errors[field.name] : null;
    field.setError(message || '');
    if (message && !firstInvalid) {
      firstInvalid = field;
    }
  }
  if (firstInvalid) {
    firstInvalid.focus();
  }
  return Boolean(firstInvalid);
}
