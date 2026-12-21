import { api, ApiError } from '../lib/api.js';
import {
  el, mount, createField, applyFieldErrors, createDialog, errorBanner,
  emptyState, skeletonRows, toast, statusBadge, fmtDateTime, warnBanner,
} from '../lib/dom.js';

function toLocalInputValue(date) {
  const pad = (value) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export async function render(container, ctx) {
  let windows = [];
  let groups = [];
  let loadError = null;

  const tableRegion = el('div', { class: 'panel' });

  async function load() {
    try {
      [windows, groups] = await Promise.all([
        api.get('/api/maintenance-windows'),
        api.get('/api/host-groups'),
      ]);
      loadError = null;
    } catch (error) {
      windows = [];
      loadError = error instanceof ApiError ? error.message : 'Could not load maintenance windows.';
    }
    renderTable();
  }

  function renderTable() {
    if (loadError) {
      mount(tableRegion, errorBanner(loadError, () => load()));
      return;
    }
    if (windows.length === 0) {
      mount(tableRegion, emptyState({
        title: 'No maintenance windows yet',
        description: 'A window is the agreed slot in which a host group gets patched.',
        action: el('button', { class: 'btn btn-primary', type: 'button', onclick: () => openForm(null) }, 'Schedule a window'),
      }));
      return;
    }

    const rows = windows.map((window) => el('tr', {},
      el('td', {},
        el('span', { class: 'row-link', text: window.name }),
        window.notes ? el('div', { class: 'field-hint', text: window.notes }) : null),
      el('td', { text: window.hostGroupName }),
      el('td', { class: 'mono', text: fmtDateTime(window.startsAt) }),
      el('td', { class: 'mono', text: fmtDateTime(window.endsAt) }),
      el('td', {}, statusBadge(window.state === 'ACTIVE' ? 'ACTIVE' : window.state)),
      el('td', { class: 'num' },
        el('div', { class: 'row-actions' },
          el('button', { class: 'btn btn-sm', type: 'button', onclick: () => openForm(window) }, 'Edit'),
          el('button', { class: 'btn btn-danger btn-sm', type: 'button', onclick: () => confirmDelete(window) }, 'Delete')))));

    mount(tableRegion, el('div', { class: 'table-scroll' },
      el('table', { class: 'table' },
        el('thead', {},
          el('tr', {},
            el('th', { text: 'Window' }),
            el('th', { text: 'Host group' }),
            el('th', { text: 'Starts' }),
            el('th', { text: 'Ends' }),
            el('th', { text: 'State' }),
            el('th', { class: 'num', text: 'Actions' }))),
        el('tbody', {}, rows))));
  }

  function openForm(existing) {
    const name = createField({
      label: 'Window name',
      name: 'name',
      value: existing ? existing.name : '',
      placeholder: 'Web tier – monthly rollup',
      required: true,
      span: 2,
    });
    const group = createField({
      label: 'Host group',
      name: 'hostGroupId',
      options: groups.map((item) => ({ value: item.id, label: item.name })),
      value: existing ? existing.hostGroupId : (groups[0] ? groups[0].id : ''),
      required: true,
    });
    const startsAt = createField({
      label: 'Starts',
      name: 'startsAt',
      type: 'datetime-local',
      value: existing ? toLocalInputValue(new Date(existing.startsAt)) : toLocalInputValue(new Date(Date.now() + 86400000)),
      required: true,
    });
    const endsAt = createField({
      label: 'Ends',
      name: 'endsAt',
      type: 'datetime-local',
      value: existing ? toLocalInputValue(new Date(existing.endsAt)) : toLocalInputValue(new Date(Date.now() + 86400000 + 4 * 3600000)),
      required: true,
    });
    const notes = createField({
      label: 'Notes',
      name: 'notes',
      type: 'textarea',
      value: existing ? (existing.notes || '') : '',
      placeholder: 'What happens inside the window, and who is on call.',
      span: 2,
    });

    const fields = [name, group, startsAt, endsAt, notes];
    const banner = el('div');
    const overlapSlot = el('div');
    const submit = el('button', { class: 'btn btn-primary', type: 'submit' }, existing ? 'Save window' : 'Schedule window');
    const dialog = createDialog(existing ? `Edit ${existing.name}` : 'New maintenance window');
    const form = el('form', { novalidate: true },
      el('div', { class: 'form-grid' }, fields.map((field) => field.wrap)),
      overlapSlot,
      banner,
      el('div', { class: 'form-actions' },
        el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
        submit));
    mount(dialog.body, form);
    name.focus();

    let overlapTimer = null;
    let lastOverlap = [];

    async function checkOverlap() {
      if (!group.value || !startsAt.value || !endsAt.value) {
        lastOverlap = [];
        mount(overlapSlot);
        return;
      }
      const params = new URLSearchParams({
        hostGroupId: group.value,
        startsAt: startsAt.value,
        endsAt: endsAt.value,
      });
      if (existing) {
        params.set('excludeId', existing.id);
      }
      try {
        lastOverlap = await api.get(`/api/maintenance-windows/overlaps?${params.toString()}`);
      } catch (error) {
        lastOverlap = [];
      }
      if (lastOverlap.length === 0) {
        mount(overlapSlot);
        return;
      }
      mount(overlapSlot, warnBanner(
        `Overlaps ${lastOverlap.length === 1 ? 'an existing window' : `${lastOverlap.length} existing windows`} for this group: ${lastOverlap.map((item) => item.name).join(', ')}.`));
    }

    function scheduleCheck() {
      window.clearTimeout(overlapTimer);
      overlapTimer = window.setTimeout(checkOverlap, 250);
    }
    startsAt.input.addEventListener('change', scheduleCheck);
    endsAt.input.addEventListener('change', scheduleCheck);
    group.input.addEventListener('change', scheduleCheck);
    checkOverlap();

    let busy = false;
    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      if (busy) {
        return;
      }
      const localErrors = {};
      if (!name.value.trim()) {
        localErrors.name = 'Enter a window name.';
      }
      if (!startsAt.value) {
        localErrors.startsAt = 'Choose a start time.';
      }
      if (!endsAt.value) {
        localErrors.endsAt = 'Choose an end time.';
      } else if (startsAt.value && endsAt.value && new Date(endsAt.value) <= new Date(startsAt.value)) {
        localErrors.endsAt = 'The end time must be after the start time.';
      }
      applyFieldErrors(fields, localErrors);
      if (Object.keys(localErrors).length > 0) {
        return;
      }
      busy = true;
      submit.disabled = true;
      submit.textContent = 'Saving…';
      const payload = {
        name: name.value.trim(),
        hostGroupId: Number(group.value),
        startsAt: startsAt.value,
        endsAt: endsAt.value,
        notes: notes.value.trim(),
      };
      try {
        if (existing) {
          await api.put(`/api/maintenance-windows/${existing.id}`, payload);
          toast('Maintenance window updated.');
        } else {
          await api.post('/api/maintenance-windows', payload);
          toast('Maintenance window scheduled.');
        }
        dialog.close();
        await load();
      } catch (error) {
        if (error instanceof ApiError && Object.keys(error.fieldErrors || {}).length > 0) {
          applyFieldErrors(fields, error.fieldErrors);
          mount(banner, errorBanner(error.message));
        } else {
          mount(banner, errorBanner(error instanceof ApiError ? error.message : 'Could not save the window.'));
        }
        submit.disabled = false;
        submit.textContent = existing ? 'Save window' : 'Schedule window';
      } finally {
        busy = false;
      }
    });
  }

  function confirmDelete(window) {
    const dialog = createDialog(`Delete ${window.name}?`);
    const confirm = el('button', { class: 'btn btn-danger', type: 'button' }, 'Delete window');
    let busy = false;
    confirm.addEventListener('click', async () => {
      if (busy) {
        return;
      }
      busy = true;
      confirm.disabled = true;
      try {
        await api.del(`/api/maintenance-windows/${window.id}`);
        dialog.close();
        toast('Maintenance window deleted.');
        await load();
      } catch (error) {
        toast(error instanceof ApiError ? error.message : 'Could not delete the window.', 'bad');
        confirm.disabled = false;
        busy = false;
      }
    });
    mount(dialog.body,
      el('p', { text: 'Hosts and errata in this group are not touched — only the scheduled slot is removed.' }),
      el('div', { class: 'form-actions' },
        el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
        confirm));
  }

  mount(container,
    el('div', { class: 'page-head' },
      el('div', {},
        el('h1', { class: 'page-title', text: 'Maintenance windows' }),
        el('p', { class: 'page-sub', text: 'Agreed patching slots per host group. The badge follows the clock, not a stored status.' })),
      el('button', { class: 'btn btn-primary', type: 'button', onclick: () => openForm(null) }, 'New window')),
    tableRegion);

  mount(tableRegion, skeletonRows(5));
  await load();
}
