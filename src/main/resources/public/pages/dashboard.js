import { api, ApiError } from '../lib/api.js';
import { el, mount, fmtDateTime, errorBanner, skeletonRows, band, plural } from '../lib/dom.js';

function kpi(label, value, note, bandClass) {
  return el('div', { class: 'kpi' },
    el('p', { class: 'kpi-label', text: label }),
    el('p', { class: `kpi-value ${bandClass || ''}`, text: value }),
    note ? el('p', { class: 'kpi-note', text: note }) : null);
}

function panel(title, count, children) {
  return el('section', { class: 'panel' },
    el('div', { class: 'panel-head' },
      el('p', { class: 'panel-title' },
        el('span', { text: '── ' }),
        el('span', { text: title }),
        count === null || count === undefined ? null : el('span', { class: 'count', text: ` ${count}` }))),
    children);
}

function groupRow(group) {
  const bandClass = `band-${band(group.compliancePercent)}`;
  return el('a', { class: 'list-row', href: '/groups', 'data-link': '' },
    el('span', { class: 'primary', text: group.name }),
    el('span', { class: 'value' },
      el('span', { class: bandClass, text: `${group.compliancePercent}%` }),
      el('span', { class: 'secondary', text: ` · ${plural(group.totalAssignments, 'patch', 'patches')}` })));
}

function windowRow(window) {
  return el('a', { class: 'list-row', href: '/windows', 'data-link': '' },
    el('span', { class: 'primary', text: window.name },
      el('span', { class: 'secondary', text: ` ${window.hostGroupName}` })),
    el('span', { class: 'value', text: fmtDateTime(window.startsAt) }));
}

function hostRow(host) {
  return el('a', { class: 'list-row', href: `/hosts/${host.hostId}`, 'data-link': '' },
    el('span', { class: 'primary', text: host.hostname }),
    el('span', { class: 'value' },
      el('span', { class: 'badge badge-critical', text: `${host.pendingCritical} open` })));
}

export async function render(container, ctx) {
  const reload = () => render(container, ctx);
  mount(container,
    el('div', { class: 'page-head' },
      el('div', {},
        el('h1', { class: 'page-title', text: 'Fleet overview' }),
        el('p', { class: 'page-sub', text: 'Compliance is applied patch assignments over total assignments, computed on every load.' }))),
    skeletonRows(8));

  let summary;
  try {
    summary = await api.get('/api/dashboard/summary');
  } catch (error) {
    mount(container,
      el('div', { class: 'page-head' },
        el('div', {},
          el('h1', { class: 'page-title', text: 'Fleet overview' }),
          el('p', { class: 'page-sub', text: 'Compliance is applied patch assignments over total assignments, computed on every load.' }))),
      errorBanner(
        error instanceof ApiError ? `Could not load the summary: ${error.message}` : 'Could not load the summary.',
        reload));
    return;
  }

  const percent = summary.fleetPercent;
  const bandClass = `band-${band(percent)}`;

  const severityCells = summary.pendingBySeverity.map((row) => el('div', { class: 'severity-cell' },
    el('span', { class: `badge badge-${row.severity.toLowerCase()}`, text: row.severity }),
    el('span', { class: 'value', text: String(row.count) }),
    el('span', { class: 'kpi-note', text: 'pending' })));

  const groupsBlock = summary.leastCompliantGroups.length > 0
    ? el('div', { class: 'list-rows' }, summary.leastCompliantGroups.map(groupRow))
    : el('div', { class: 'state-empty' },
      el('p', { class: 'title', text: 'No host groups yet' }),
      el('a', { class: 'btn btn-sm', href: '/groups', 'data-link': '' }, 'Create a host group'));

  const windowsBlock = summary.upcomingWindows.length > 0
    ? el('div', { class: 'list-rows' }, summary.upcomingWindows.map(windowRow))
    : el('div', { class: 'state-empty' },
      el('p', { class: 'title', text: 'No maintenance windows scheduled' }),
      el('a', { class: 'btn btn-sm', href: '/windows', 'data-link': '' }, 'Schedule a window'));

  const hostsBlock = summary.worstHosts.length > 0
    ? el('div', { class: 'list-rows' }, summary.worstHosts.map(hostRow))
    : el('div', { class: 'state-empty' },
      el('p', { class: 'title', text: 'No pending critical errata' }),
      el('p', { text: 'Every host carrying a critical advisory has been patched.' }));

  mount(container,
    el('div', { class: 'page-head' },
      el('div', {},
        el('h1', { class: 'page-title', text: 'Fleet overview' }),
        el('p', { class: 'page-sub', text: 'Compliance is applied patch assignments over total assignments, computed on every load.' })),
      el('button', { class: 'btn', type: 'button', onclick: reload }, 'Refresh')),

    el('div', { class: 'kpi-grid' },
      kpi('Fleet compliance', `${percent}%`, `${summary.appliedAssignments} of ${summary.totalAssignments} patches applied`, bandClass),
      kpi('Pending patches', String(summary.pendingAssignments), 'waiting on a maintenance window'),
      kpi('Managed hosts', String(summary.hostCount), `across ${plural(summary.groupCount, 'host group')}`),
      kpi('Errata tracked', String(summary.errataCount), 'vendor advisories in the catalogue')),

    el('div', { class: 'severity-grid' }, severityCells),

    el('div', { class: 'dash-grid' },
      panel('Least compliant groups', summary.leastCompliantGroups.length, groupsBlock),
      panel('Next maintenance windows', summary.upcomingWindows.length, windowsBlock),
      panel('Hosts with pending critical errata', summary.worstHosts.length, hostsBlock)));
}
