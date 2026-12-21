import { api, ApiError } from '../lib/api.js';
import {
  el, mount, clear, createField, applyFieldErrors, createDialog, errorBanner,
  emptyState, skeletonRows, toast, severityBadge, fmtDate, plural,
} from '../lib/dom.js';

const SEVERITY_ORDER = ['CRITICAL', 'IMPORTANT', 'MODERATE', 'LOW'];
const PATCH_TYPES = ['SECURITY', 'BUGFIX', 'ENHANCEMENT'];

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

export async function render(container, ctx) {
  let errata = [];
  let filter = '';
  let loadError = null;

  const sections = el('div');
  const filterSelect = el('select', { 'aria-label': 'Filter by severity' },
    el('option', { value: '' }, 'All severities'),
    SEVERITY_ORDER.map((severity) => el('option', { value: severity }, severity)));

  async function load() {
    try {
      errata = await api.get('/api/errata');
      loadError = null;
    } catch (error) {
      errata = [];
      loadError = error instanceof ApiError ? error.message : 'Could not load errata.';
    }
    renderSections();
  }

  function counts() {
    const map = { CRITICAL: 0, IMPORTANT: 0, MODERATE: 0, LOW: 0 };
    for (const item of errata) {
      map[item.severity] = (map[item.severity] || 0) + 1;
    }
    return map;
  }

  function renderSections() {
    if (loadError) {
      mount(sections, errorBanner(loadError, () => load()));
      return;
    }
    if (errata.length === 0) {
      mount(sections, emptyState({
        title: 'No errata in the catalogue',
        description: 'Advisories you add here can be assigned to hosts.',
        action: el('button', { class: 'btn btn-primary', type: 'button', onclick: () => openForm(null) }, 'Add the first erratum'),
      }));
      return;
    }

    const countBySeverity = counts();
    const visible = filter ? SEVERITY_ORDER.filter((severity) => severity === filter) : SEVERITY_ORDER;
    const blocks = visible.map((severity) => {
      const items = errata.filter((item) => item.severity === severity);
      if (items.length === 0) {
        return el('section', { class: 'severity-section' },
          el('div', { class: 'severity-head' },
            el('span', { text: severity.toLowerCase() }),
            el('span', { class: 'bar' }),
            el('span', { text: '0 advisories' }),
            el('span', { class: 'bar' })),
          el('p', { class: 'field-hint', text: `Nothing catalogued at ${severity.toLowerCase()} severity.` }));
      }
      return el('section', { class: 'severity-section' },
        el('div', { class: 'severity-head' },
          severityBadge(severity),
          el('span', { class: 'bar' }),
          el('span', { text: plural(items.length, 'advisory', 'advisories') }),
          el('span', { class: 'bar' })),
        el('div', { class: 'panel' }, el('div', { class: 'table-scroll' },
          el('div', {}, items.map((item) => errataRow(item))))));
    });

    const matches = filter ? errata.filter((item) => item.severity === filter).length : errata.length;
    mount(sections,
      matches === 0
        ? emptyState({
          title: 'No errata match this filter',
          description: 'No advisories are catalogued at that severity.',
          action: el('button', {
            class: 'btn',
            type: 'button',
            onclick: () => {
              filter = '';
              filterSelect.value = '';
              renderSections();
            },
          }, 'Clear filter'),
        })
        : blocks);

    const allOption = filterSelect.querySelector('option[value=""]');
    allOption.textContent = `All severities (${errata.length})`;
    for (const severity of SEVERITY_ORDER) {
      const option = filterSelect.querySelector(`option[value="${severity}"]`);
      if (option) {
        option.textContent = `${severity} (${countBySeverity[severity] || 0})`;
      }
    }
  }

  function errataRow(item) {
    return el('div', { class: 'errata-row' },
      el('button', {
        type: 'button',
        class: 'link-button',
        onclick: () => openDetail(item),
      }, item.advisoryId),
      el('span', { class: 'synopsis', text: item.title }),
      el('span', { class: 'meta', text: item.patchType.toLowerCase() }),
      el('span', { class: 'meta', text: fmtDate(item.issuedAt) }),
      el('span', { class: 'row-actions' },
        el('span', { class: 'meta', text: `${item.affectedHostCount} host${item.affectedHostCount === 1 ? '' : 's'}` }),
        el('button', { class: 'btn btn-sm', type: 'button', onclick: () => openForm(item) }, 'Edit'),
        el('button', { class: 'btn btn-danger btn-sm', type: 'button', onclick: () => confirmDelete(item) }, 'Delete')));
  }

  async function openDetail(item) {
    const dialog = createDialog(`${item.advisoryId}`);
    mount(dialog.body, skeletonRows(3));
    try {
      const detail = await api.get(`/api/errata/${item.id}`);
      const hosts = detail.hosts.length > 0
        ? el('div', {},
          detail.hosts.map((host) => el('div', { class: 'patch-row' },
            el('div', { class: 'patch-main' },
              el('a', { class: 'row-link', href: `/hosts/${host.hostId}`, 'data-link': '', onclick: () => dialog.close() }, host.hostname),
              el('span', { class: 'patch-meta', text: host.hostGroupName })),
            el('div', { class: 'assign-bar' },
              el('span', { class: `badge badge-${host.status.toLowerCase()}`, text: host.status.toLowerCase() })))))
        : emptyState({
          title: 'Not assigned to any host',
          description: 'Assign this advisory from a host detail page.',
        });

      mount(dialog.body,
        el('dl', { class: 'detail-facts' },
          el('div', { class: 'fact' }, el('dt', { text: 'Severity' }), el('dd', {}, severityBadge(detail.severity))),
          el('div', { class: 'fact' }, el('dt', { text: 'Patch type' }), el('dd', { text: detail.patchType.toLowerCase() })),
          el('div', { class: 'fact' }, el('dt', { text: 'Issued' }), el('dd', { text: fmtDate(detail.issuedAt) })),
          el('div', { class: 'fact' }, el('dt', { text: 'Affected hosts' }), el('dd', { text: String(detail.affectedHostCount) }))),
        el('p', { class: 'page-sub', text: detail.synopsis }),
        el('hr', { class: 'rule' }),
        el('p', { class: 'panel-title' }, el('span', { text: '── affected hosts' })),
        hosts);
    } catch (error) {
      mount(dialog.body, errorBanner(error instanceof ApiError ? error.message : 'Could not load the erratum.'));
    }
  }

  function openForm(existing) {
    const advisoryId = createField({
      label: 'Advisory id',
      name: 'advisoryId',
      value: existing ? existing.advisoryId : '',
      placeholder: 'RHSA-2025:1601',
      required: true,
      hint: 'Vendor prefix, colon and number, e.g. RHSA-2025:1601 or USN-7412-1.',
    });
    const severity = createField({
      label: 'Severity',
      name: 'severity',
      options: SEVERITY_ORDER.map((value) => ({ value, label: value })),
      value: existing ? existing.severity : 'CRITICAL',
    });
    const title = createField({
      label: 'Title',
      name: 'title',
      value: existing ? existing.title : '',
      placeholder: 'openssl: certificate parsing flaw',
      required: true,
      span: 2,
    });
    const patchType = createField({
      label: 'Patch type',
      name: 'patchType',
      options: PATCH_TYPES.map((value) => ({ value, label: value })),
      value: existing ? existing.patchType : 'SECURITY',
    });
    const issuedAt = createField({
      label: 'Issued',
      name: 'issuedAt',
      type: 'date',
      value: existing ? existing.issuedAt : todayIso(),
      required: true,
    });
    const synopsis = createField({
      label: 'Synopsis',
      name: 'synopsis',
      type: 'textarea',
      value: existing ? existing.synopsis : '',
      placeholder: 'One sentence an on-call engineer can act on.',
      required: true,
      span: 2,
    });

    const fields = [advisoryId, title, severity, patchType, issuedAt, synopsis];
    const banner = el('div');
    const submit = el('button', { class: 'btn btn-primary', type: 'submit' }, existing ? 'Save erratum' : 'Create erratum');
    const dialog = createDialog(existing ? `Edit ${existing.advisoryId}` : 'New erratum');
    const form = el('form', { novalidate: true },
      el('div', { class: 'form-grid' }, fields.map((field) => field.wrap)),
      banner,
      el('div', { class: 'form-actions' },
        el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
        submit));
    mount(dialog.body, form);
    advisoryId.focus();

    let busy = false;
    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      if (busy) {
        return;
      }
      const localErrors = {};
      if (!advisoryId.value.trim()) {
        localErrors.advisoryId = 'Enter an advisory id.';
      }
      if (!title.value.trim()) {
        localErrors.title = 'Enter a title.';
      }
      if (!synopsis.value.trim()) {
        localErrors.synopsis = 'Enter a synopsis.';
      }
      applyFieldErrors(fields, localErrors);
      if (Object.keys(localErrors).length > 0) {
        return;
      }
      busy = true;
      submit.disabled = true;
      submit.textContent = 'Saving…';
      const payload = {
        advisoryId: advisoryId.value.trim(),
        title: title.value.trim(),
        synopsis: synopsis.value.trim(),
        severity: severity.value,
        patchType: patchType.value,
        issuedAt: issuedAt.value,
      };
      try {
        if (existing) {
          await api.put(`/api/errata/${existing.id}`, payload);
          toast('Erratum updated.');
        } else {
          await api.post('/api/errata', payload);
          toast('Erratum created.');
        }
        dialog.close();
        await load();
      } catch (error) {
        if (error instanceof ApiError && Object.keys(error.fieldErrors || {}).length > 0) {
          applyFieldErrors(fields, error.fieldErrors);
          mount(banner, errorBanner(error.message));
        } else {
          mount(banner, errorBanner(error instanceof ApiError ? error.message : 'Could not save the erratum.'));
        }
        submit.disabled = false;
        submit.textContent = existing ? 'Save erratum' : 'Create erratum';
      } finally {
        busy = false;
      }
    });
  }

  function confirmDelete(item) {
    const dialog = createDialog(`Delete ${item.advisoryId}?`);
    const confirm = el('button', { class: 'btn btn-danger', type: 'button' }, 'Delete erratum');
    let busy = false;
    confirm.addEventListener('click', async () => {
      if (busy) {
        return;
      }
      busy = true;
      confirm.disabled = true;
      try {
        await api.del(`/api/errata/${item.id}`);
        dialog.close();
        toast('Erratum deleted.');
        await load();
      } catch (error) {
        toast(error instanceof ApiError ? error.message : 'Could not delete the erratum.', 'bad');
        confirm.disabled = false;
        busy = false;
      }
    });
    mount(dialog.body,
      el('p', { text: `Any patch assignments for ${item.advisoryId} will be removed from the hosts carrying it.` }),
      el('div', { class: 'form-actions' },
        el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
        confirm));
  }

  filterSelect.addEventListener('change', () => {
    filter = filterSelect.value;
    renderSections();
  });

  mount(container,
    el('div', { class: 'page-head' },
      el('div', {},
        el('h1', { class: 'page-title', text: 'Errata' }),
        el('p', { class: 'page-sub', text: 'Vendor advisories grouped by severity, with the number of hosts each one touches.' })),
      el('button', { class: 'btn btn-primary', type: 'button', onclick: () => openForm(null) }, 'New erratum')),
    el('div', { class: 'toolbar' },
      el('div', { class: 'field' }, el('label', { text: 'Severity' }), filterSelect),
      el('div', { class: 'spacer' })),
    sections);

  mount(sections, skeletonRows(6));
  await load();
  renderSections();
}
