import { api, ApiError } from '../lib/api.js';
import {
  el, mount, createField, applyFieldErrors, createDialog, errorBanner,
  emptyState, skeletonRows, toast, band, meter, plural,
} from '../lib/dom.js';

export async function render(container, ctx) {
  let groups = [];
  let loadError = null;

  const gridRegion = el('div');

  async function load() {
    try {
      const [hostGroups, compliance] = await Promise.all([
        api.get('/api/host-groups'),
        api.get('/api/compliance/groups'),
      ]);
      const byId = new Map(compliance.groups.map((row) => [row.groupId, row]));
      groups = hostGroups.map((group) => ({
        ...group,
        compliance: byId.get(group.id) || null,
      }));
      loadError = null;
    } catch (error) {
      groups = [];
      loadError = error instanceof ApiError ? error.message : 'Could not load host groups.';
    }
    renderGrid();
  }

  function renderGrid() {
    if (loadError) {
      mount(gridRegion, errorBanner(loadError, () => load()));
      return;
    }
    if (groups.length === 0) {
      mount(gridRegion, emptyState({
        title: 'No host groups yet',
        description: 'Compliance appears once groups exist and patches are assigned.',
        action: el('button', { class: 'btn btn-primary', type: 'button', onclick: () => openForm(null) }, 'Create group'),
      }));
      return;
    }

    const cards = groups.map((group) => {
      const percent = group.compliance ? group.compliance.compliancePercent : 0;
      const bandClass = `band-${band(percent)}`;
      const tracked = group.compliance ? group.compliance.totalAssignments : 0;
      return el('article', { class: 'group-card' },
        el('header', {},
          el('p', { class: 'group-name', text: group.name }),
          el('p', { class: 'group-desc', text: group.description || 'No description yet.' })),
        el('div', { class: 'group-score' },
          el('span', { class: `value ${bandClass}`, text: `${percent}%` }),
          el('span', { class: 'unit', text: 'compliant' })),
        meter(percent),
        el('div', { class: 'group-foot' },
          el('span', { text: `${plural(group.hostCount, 'host')} · ${tracked > 0 ? plural(tracked, 'patch', 'patches') : 'no patches tracked yet'}` }),
          el('div', { class: 'row-actions' },
            el('button', { class: 'btn btn-sm', type: 'button', onclick: () => openForm(group) }, 'Edit'),
            el('button', { class: 'btn btn-danger btn-sm', type: 'button', onclick: () => confirmDelete(group) }, 'Delete'))));
    });

    mount(gridRegion, el('div', { class: 'group-grid' }, cards));
  }

  function openForm(existing) {
    const name = createField({
      label: 'Group name',
      name: 'name',
      value: existing ? existing.name : '',
      placeholder: 'Edge – Production',
      required: true,
    });
    const description = createField({
      label: 'Description',
      name: 'description',
      type: 'textarea',
      value: existing ? (existing.description || '') : '',
      placeholder: 'What the group covers and who owns it.',
      span: 2,
    });

    const fields = [name, description];
    const banner = el('div');
    const submit = el('button', { class: 'btn btn-primary', type: 'submit' }, existing ? 'Save group' : 'Create group');
    const dialog = createDialog(existing ? `Edit ${existing.name}` : 'New host group');
    const form = el('form', { novalidate: true },
      el('div', { class: 'form-grid' }, fields.map((field) => field.wrap)),
      banner,
      el('div', { class: 'form-actions' },
        el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
        submit));
    mount(dialog.body, form);
    name.focus();

    let busy = false;
    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      if (busy) {
        return;
      }
      const localErrors = {};
      if (!name.value.trim()) {
        localErrors.name = 'Enter a group name.';
      }
      applyFieldErrors(fields, localErrors);
      if (Object.keys(localErrors).length > 0) {
        return;
      }
      busy = true;
      submit.disabled = true;
      submit.textContent = 'Saving…';
      const payload = { name: name.value.trim(), description: description.value.trim() };
      try {
        if (existing) {
          await api.put(`/api/host-groups/${existing.id}`, payload);
          toast('Host group updated.');
        } else {
          await api.post('/api/host-groups', payload);
          toast('Host group created.');
        }
        dialog.close();
        await load();
      } catch (error) {
        if (error instanceof ApiError && Object.keys(error.fieldErrors || {}).length > 0) {
          applyFieldErrors(fields, error.fieldErrors);
          mount(banner, errorBanner(error.message));
        } else {
          mount(banner, errorBanner(error instanceof ApiError ? error.message : 'Could not save the group.'));
        }
        submit.disabled = false;
        submit.textContent = existing ? 'Save group' : 'Create group';
      } finally {
        busy = false;
      }
    });
  }

  function confirmDelete(group) {
    const dialog = createDialog(`Delete ${group.name}?`);
    const confirm = el('button', { class: 'btn btn-danger', type: 'button' }, 'Delete group');
    let busy = false;
    confirm.addEventListener('click', async () => {
      if (busy) {
        return;
      }
      busy = true;
      confirm.disabled = true;
      try {
        await api.del(`/api/host-groups/${group.id}`);
        dialog.close();
        toast('Host group deleted.');
        await load();
      } catch (error) {
        dialog.close();
        toast(error instanceof ApiError ? error.message : 'Could not delete the group.', 'bad');
      } finally {
        busy = false;
      }
    });
    mount(dialog.body,
      el('p', { text: 'A group can only be deleted once it has no hosts and no maintenance windows.' }),
      el('div', { class: 'form-actions' },
        el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
        confirm));
  }

  mount(container,
    el('div', { class: 'page-head' },
      el('div', {},
        el('h1', { class: 'page-title', text: 'Host groups & compliance' }),
        el('p', { class: 'page-sub', text: 'Applied patch assignments over total assignments, per group. 90% and above is green, 70–89% amber, below 70% red.' })),
      el('button', { class: 'btn btn-primary', type: 'button', onclick: () => openForm(null) }, 'New group')),
    gridRegion);

  mount(gridRegion, skeletonRows(4));
  await load();
}
