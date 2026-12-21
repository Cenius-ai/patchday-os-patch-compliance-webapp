import { api, ApiError } from '../lib/api.js';
import {
  el, mount, createField, errorBanner, emptyState, skeletonRows, plural,
} from '../lib/dom.js';
import { openHostForm } from './host-form.js';

let shortcutHandler = null;

function osLabel(host) {
  return `${host.osFamily} ${host.osVersion}`;
}

export async function render(container, ctx) {
  let groups = [];
  let hosts = [];
  let loadError = null;
  const filters = { q: '', groupId: '' };

  const tableRegion = el('div', { class: 'panel' });
  const countLabel = el('span', { class: 'brand-tag' });

  async function loadGroups() {
    try {
      groups = await api.get('/api/host-groups');
    } catch (error) {
      groups = [];
    }
  }

  async function loadHosts() {
    const params = new URLSearchParams();
    if (filters.q) {
      params.set('q', filters.q);
    }
    if (filters.groupId) {
      params.set('groupId', filters.groupId);
    }
    const suffix = params.toString() ? `?${params.toString()}` : '';
    try {
      hosts = await api.get(`/api/hosts${suffix}`);
      loadError = null;
    } catch (error) {
      hosts = [];
      loadError = error instanceof ApiError ? error.message : 'Could not load hosts.';
    }
    renderTable();
  }

  function openHostDialog(existing) {
    openHostForm({
      host: existing,
      groups,
      onSaved: () => loadHosts(),
    });
  }

  const searchField = createField({
    label: 'Search',
    name: 'q',
    placeholder: 'hostname or version',
  });
  searchField.input.type = 'search';
  searchField.input.autocomplete = 'off';

  const groupFilter = el('select', { name: 'groupId', 'aria-label': 'Filter by host group' },
    el('option', { value: '' }, 'All host groups'));

  function renderTable() {
    countLabel.textContent = loadError ? 'unavailable' : plural(hosts.length, 'host');
    if (loadError) {
      mount(tableRegion, errorBanner(loadError, () => loadHosts()));
      return;
    }
    if (hosts.length === 0) {
      const filtered = Boolean(filters.q || filters.groupId);
      mount(tableRegion,
        filtered
          ? emptyState({
            title: 'No hosts match this filter',
            description: 'Try a different hostname or clear the host-group filter.',
            action: el('button', {
              class: 'btn',
              type: 'button',
              onclick: () => {
                filters.q = '';
                filters.groupId = '';
                searchField.value = '';
                groupFilter.value = '';
                loadHosts();
              },
            }, 'Clear filters'),
          })
          : emptyState({
            title: 'No hosts yet',
            description: 'The demo seeder usually fills this in — create a host to get started.',
            action: el('button', {
              class: 'btn btn-primary',
              type: 'button',
              onclick: () => openHostDialog(null),
            }, 'Create your first host'),
          }));
      return;
    }

    const rows = hosts.map((host) => el('tr', {},
      el('td', {},
        el('a', { class: 'row-link', href: `/hosts/${host.id}`, 'data-link': '' }, host.hostname)),
      el('td', { class: 'mono', text: osLabel(host) }),
      el('td', { text: host.hostGroupName }),
      el('td', {}, el('span', { class: 'badge badge-plain', text: host.environment.toLowerCase() })),
      el('td', { class: 'num' },
        host.pendingCount > 0
          ? el('span', { class: 'badge badge-pending', text: String(host.pendingCount) })
          : el('span', { class: 'badge badge-applied', text: '0' })),
      el('td', { class: 'num', text: String(host.appliedCount) })));

    mount(tableRegion,
      el('div', { class: 'table-scroll' },
        el('table', { class: 'table' },
          el('thead', {},
            el('tr', {},
              el('th', { text: 'Hostname' }),
              el('th', { text: 'Operating system' }),
              el('th', { text: 'Host group' }),
              el('th', { text: 'Environment' }),
              el('th', { class: 'num', text: 'Pending' }),
              el('th', { class: 'num', text: 'Applied' }))),
          el('tbody', {}, rows))));
  }

  mount(container,
    el('div', { class: 'page-head' },
      el('div', {},
        el('h1', { class: 'page-title', text: 'Hosts' }),
        el('p', { class: 'page-sub', text: 'Every managed machine, its operating system and how many errata it still owes.' })),
      el('button', { class: 'btn btn-primary', type: 'button', onclick: () => openHostDialog(null) }, 'New host')),
    el('div', { class: 'toolbar' },
      searchField.wrap,
      el('div', { class: 'field' }, el('label', { text: 'Host group' }), groupFilter),
      el('div', { class: 'spacer' }),
      el('span', { class: 'brand-tag' }, 'press ', el('kbd', {}, '/'), ' to search'),
      countLabel),
    tableRegion);

  mount(tableRegion, skeletonRows(6));
  await loadGroups();
  for (const group of groups) {
    groupFilter.appendChild(el('option', { value: group.id }, group.name));
  }
  groupFilter.value = '';

  let debounce = null;
  searchField.input.addEventListener('input', () => {
    filters.q = searchField.value.trim();
    window.clearTimeout(debounce);
    debounce = window.setTimeout(() => loadHosts(), 220);
  });
  groupFilter.addEventListener('change', () => {
    filters.groupId = groupFilter.value;
    loadHosts();
  });

  if (shortcutHandler) {
    document.removeEventListener('keydown', shortcutHandler);
  }
  shortcutHandler = (event) => {
    if (event.key !== '/' || event.metaKey || event.ctrlKey) {
      return;
    }
    const tag = document.activeElement ? document.activeElement.tagName : '';
    if (/^(INPUT|TEXTAREA|SELECT)$/.test(tag)) {
      return;
    }
    event.preventDefault();
    searchField.focus();
  };
  document.addEventListener('keydown', shortcutHandler);

  await loadHosts();
}
