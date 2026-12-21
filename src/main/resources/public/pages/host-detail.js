import { api, ApiError } from '../lib/api.js';
import {
  el, mount, clear, createField, applyFieldErrors, createDialog, errorBanner,
  emptyState, skeletonRows, toast, severityBadge, statusBadge, fmtDateTime, plural,
} from '../lib/dom.js';
import { openHostForm } from './host-form.js';

function fact(term, value) {
  return el('div', { class: 'fact' },
    el('dt', { text: term }),
    el('dd', {}, value));
}

export async function render(container, ctx) {
  const hostId = Number(ctx.params.id);

  const listPane = el('aside', { class: 'pane-list', 'aria-label': 'Hosts' });
  const detailPane = el('section', { class: 'pane-detail' });

  mount(container,
    el('div', { class: 'page-head' },
      el('div', {},
        el('h1', { class: 'page-title', text: 'Host detail' }),
        el('p', { class: 'page-sub', text: 'Pending and applied errata for one machine, with the group it rolls up to.' })),
      el('a', { class: 'btn', href: '/hosts', 'data-link': '' }, 'Back to hosts')),
    el('div', { class: 'console-grid' }, listPane, detailPane));

  mount(detailPane, skeletonRows(8));

  let host = null;
  let hosts = [];
  let groups = [];
  let errata = [];

  async function loadAll() {
    try {
      [hosts, groups, errata] = await Promise.all([
        api.get('/api/hosts'),
        api.get('/api/host-groups'),
        api.get('/api/errata'),
      ]);
    } catch (error) {
      mount(detailPane, errorBanner(
        error instanceof ApiError ? error.message : 'Could not load the host workspace.',
        () => loadAll()));
      return;
    }
    renderList();
    await loadHost();
  }

  function renderList() {
    clear(listPane);
    if (hosts.length === 0) {
      mount(listPane, emptyState({ title: 'No hosts yet', description: 'Create a host to assign errata to it.' }));
      return;
    }
    for (const item of hosts) {
      const selected = item.id === hostId;
      const button = el('button', {
        type: 'button',
        class: 'host-pick',
        'aria-selected': String(selected),
        onclick: () => {
          if (!selected) {
            ctx.navigate(`/hosts/${item.id}`);
          }
        },
      },
      el('span', { class: 'name', text: item.hostname }),
      el('span', { class: 'meta', text: `${item.osFamily} ${item.osVersion} · ${item.hostGroupName}` }),
      el('span', { class: 'meta', text: `${item.pendingCount} pending · ${item.appliedCount} applied` }));
      listPane.appendChild(button);
    }
  }

  async function loadHost() {
    let patches = [];
    try {
      host = await api.get(`/api/hosts/${hostId}`);
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) {
        mount(detailPane, emptyState({
          title: 'That host does not exist',
          description: 'It may have been deleted from the inventory.',
          action: el('a', { class: 'btn', href: '/hosts', 'data-link': '' }, 'Back to hosts'),
        }));
        return;
      }
      mount(detailPane, errorBanner(
        error instanceof ApiError ? error.message : 'Could not load the host.',
        () => loadHost()));
      return;
    }
    try {
      patches = await api.get(`/api/hosts/${hostId}/patches`);
    } catch (error) {
      mount(detailPane, errorBanner(
        error instanceof ApiError ? error.message : 'Could not load the patch list.',
        () => loadHost()));
      return;
    }
    renderDetail(patches);
  }

  function renderDetail(patches) {
    const pending = patches.filter((patch) => patch.status === 'PENDING');
    const applied = patches.filter((patch) => patch.status === 'APPLIED');

    const editButton = el('button', {
      class: 'btn btn-sm',
      type: 'button',
      onclick: () => openHostForm({
        host,
        groups,
        onSaved: async (saved) => {
          await loadAll();
          ctx.navigate(`/hosts/${saved.id}`, { replace: true });
        },
      }),
    }, 'Edit');

    const deleteButton = el('button', {
      class: 'btn btn-danger btn-sm',
      type: 'button',
      onclick: () => confirmDelete(),
    }, 'Delete');

    const assignedIds = new Set(patches.map((patch) => patch.errataId));
    const assignable = errata.filter((item) => !assignedIds.has(item.id));
    const assignSelect = createField({
      label: 'Assign an erratum',
      name: 'errataId',
      options: assignable.map((item) => ({ value: item.id, label: `${item.advisoryId} — ${item.title}` })),
    });
    const assignButton = el('button', { class: 'btn', type: 'button' }, 'Assign erratum');
    let assigning = false;
    assignButton.addEventListener('click', async () => {
      if (assigning) {
        return;
      }
      if (!assignSelect.value) {
        assignSelect.setError('Choose an erratum first.');
        return;
      }
      assigning = true;
      assignButton.disabled = true;
      try {
        await api.post(`/api/hosts/${hostId}/patches`, { errataId: Number(assignSelect.value) });
        toast('Erratum assigned.');
        await loadHost();
        await refreshListCounts();
      } catch (error) {
        if (error instanceof ApiError && Object.keys(error.fieldErrors || {}).length > 0) {
          assignSelect.setError(error.fieldErrors.errataId || error.message);
        } else {
          toast(error instanceof ApiError ? error.message : 'Could not assign the erratum.', 'bad');
        }
      } finally {
        assigning = false;
        assignButton.disabled = false;
      }
    });

    const pendingRows = pending.length > 0
      ? pending.map((patch) => el('div', { class: 'patch-row' },
        el('div', { class: 'patch-main' },
          el('span', { class: 'patch-advisory', text: patch.advisoryId }),
          el('span', { class: 'patch-title', text: patch.title }),
          el('span', { class: 'patch-meta', text: `${patch.patchType.toLowerCase()} · assigned ${fmtDateTime(patch.assignedAt)}` })),
        el('div', { class: 'assign-bar' },
          severityBadge(patch.severity),
          el('button', {
            class: 'btn btn-sm',
            type: 'button',
            onclick: (event) => markApplied(patch, event.currentTarget),
          }, 'Mark applied'))))
      : el('div', { class: 'state-empty' },
        el('p', { class: 'title', text: 'No pending patches' }),
        el('p', { text: 'Every assigned erratum on this host has been applied.' }));

    const appliedRows = applied.length > 0
      ? applied.map((patch) => el('div', { class: 'patch-row' },
        el('div', { class: 'patch-main' },
          el('span', { class: 'patch-advisory', text: patch.advisoryId }),
          el('span', { class: 'patch-title', text: patch.title }),
          el('span', { class: 'patch-meta', text: `applied ${fmtDateTime(patch.appliedAt)}` })),
        el('div', { class: 'assign-bar' }, severityBadge(patch.severity), statusBadge('APPLIED'))))
      : el('div', { class: 'state-empty' },
        el('p', { class: 'title', text: 'Nothing applied yet' }),
        el('p', { text: 'Applied errata appear here with the time they were recorded.' }));

    mount(detailPane,
      el('div', { class: 'detail-head' },
        el('div', {},
          el('h2', { class: 'detail-title', text: host.hostname }),
          el('div', { class: 'assign-bar' },
            el('span', { class: 'badge badge-plain', text: host.environment.toLowerCase() }),
            el('span', { class: 'badge badge-upcoming', text: host.hostGroupName }))),
        el('div', { class: 'assign-bar' }, editButton, deleteButton)),
      el('dl', { class: 'detail-facts' },
        fact('Operating system', `${host.osFamily} ${host.osVersion}`),
        fact('Host group', host.hostGroupName),
        fact('Environment', host.environment.toLowerCase()),
        fact('Pending patches', String(host.pendingCount)),
        fact('Applied patches', String(host.appliedCount)),
        fact('Last change', fmtDateTime(host.updatedAt))),
      el('div', { class: 'patch-section' },
        el('p', { class: 'panel-title' }, el('span', { text: '── assign erratum' })),
        assignable.length > 0
          ? el('div', { class: 'assign-bar' }, assignSelect.wrap, assignButton)
          : el('p', { class: 'field-hint', text: 'Every erratum in the catalogue is already assigned to this host.' })),
      el('div', { class: 'patch-section' },
        el('p', { class: 'panel-title' },
          el('span', { text: '── pending' }),
          el('span', { class: 'count', text: ` ${plural(pending.length, 'patch', 'patches')}` })),
        pendingRows),
      el('div', { class: 'patch-section' },
        el('p', { class: 'panel-title' },
          el('span', { text: '── applied' }),
          el('span', { class: 'count', text: ` ${plural(applied.length, 'patch', 'patches')}` })),
        appliedRows));
  }

  async function refreshListCounts() {
    try {
      hosts = await api.get('/api/hosts');
      renderList();
    } catch (error) {
      console.warn('Could not refresh the host list', error);
    }
  }

  async function markApplied(patch, button) {
    button.disabled = true;
    button.textContent = 'Applying…';
    try {
      await api.patch(`/api/patch-assignments/${patch.id}`, { status: 'APPLIED' });
      toast(`${patch.advisoryId} marked applied.`);
      await loadHost();
      await refreshListCounts();
    } catch (error) {
      toast(error instanceof ApiError ? error.message : 'Could not mark the patch applied.', 'bad');
      button.disabled = false;
      button.textContent = 'Mark applied';
    }
  }

  function confirmDelete() {
    const dialog = createDialog(`Delete ${host.hostname}?`);
    const confirm = el('button', { class: 'btn btn-danger', type: 'button' }, 'Delete host');
    let busy = false;
    confirm.addEventListener('click', async () => {
      if (busy) {
        return;
      }
      busy = true;
      confirm.disabled = true;
      try {
        await api.del(`/api/hosts/${hostId}`);
        dialog.close();
        toast('Host deleted.');
        ctx.navigate('/hosts');
      } catch (error) {
        toast(error instanceof ApiError ? error.message : 'Could not delete the host.', 'bad');
        confirm.disabled = false;
        busy = false;
      }
    });
    mount(dialog.body,
      el('p', { text: 'Its patch assignments are deleted with it. This cannot be undone.' }),
      el('div', { class: 'form-actions' },
        el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
        confirm));
  }

  await loadAll();
}
