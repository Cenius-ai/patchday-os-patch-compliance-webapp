import { api, ApiError } from '../lib/api.js';
import {
  el, mount, createField, applyFieldErrors, createDialog, errorBanner, toast,
} from '../lib/dom.js';

const OS_FAMILIES = ['RHEL', 'UBUNTU', 'SLES', 'DEBIAN'];
const ENVIRONMENTS = ['PRODUCTION', 'STAGING', 'LAB'];

/**
 * Create/edit dialog shared by the host list and the host detail view.
 * Resolves through `onSaved` only after the API has accepted the record.
 */
export function openHostForm({ host = null, groups = [], onSaved }) {
  const hostname = createField({
    label: 'Hostname',
    name: 'hostname',
    value: host ? host.hostname : '',
    placeholder: 'web06.prod.example.com',
    required: true,
    span: 2,
  });
  const osFamily = createField({
    label: 'OS family',
    name: 'osFamily',
    options: OS_FAMILIES.map((value) => ({ value, label: value })),
    value: host ? host.osFamily : 'RHEL',
  });
  const osVersion = createField({
    label: 'OS version',
    name: 'osVersion',
    value: host ? host.osVersion : '',
    placeholder: '9.4',
    required: true,
  });
  const environment = createField({
    label: 'Environment',
    name: 'environment',
    options: ENVIRONMENTS.map((value) => ({ value, label: value })),
    value: host ? host.environment : 'PRODUCTION',
  });
  const group = createField({
    label: 'Host group',
    name: 'hostGroupId',
    options: groups.map((item) => ({ value: item.id, label: item.name })),
    value: host ? host.hostGroupId : (groups[0] ? groups[0].id : ''),
    required: true,
    span: 2,
  });

  const fields = [hostname, osFamily, osVersion, environment, group];
  const banner = el('div');
  const submit = el('button', { class: 'btn btn-primary', type: 'submit' }, host ? 'Save host' : 'Create host');
  const dialog = createDialog(host ? `Edit ${host.hostname}` : 'New host');

  const form = el('form', { novalidate: true },
    el('div', { class: 'form-grid' }, fields.map((field) => field.wrap)),
    banner,
    el('div', { class: 'form-actions' },
      el('button', { class: 'btn', type: 'button', onclick: () => dialog.close() }, 'Cancel'),
      submit));

  mount(dialog.body, form);
  hostname.focus();

  let busy = false;
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (busy) {
      return;
    }
    const localErrors = {};
    if (!hostname.value.trim()) {
      localErrors.hostname = 'Enter a hostname.';
    }
    if (!osVersion.value.trim()) {
      localErrors.osVersion = 'Enter the OS version.';
    }
    applyFieldErrors(fields, localErrors);
    if (Object.keys(localErrors).length > 0) {
      return;
    }

    busy = true;
    submit.disabled = true;
    submit.textContent = 'Saving…';
    const payload = {
      hostname: hostname.value.trim(),
      osFamily: osFamily.value,
      osVersion: osVersion.value.trim(),
      environment: environment.value,
      hostGroupId: Number(group.value),
    };
    try {
      const saved = host
        ? await api.put(`/api/hosts/${host.id}`, payload)
        : await api.post('/api/hosts', payload);
      toast(host ? 'Host updated.' : 'Host created.');
      dialog.close();
      if (onSaved) {
        await onSaved(saved);
      }
    } catch (error) {
      if (error instanceof ApiError && Object.keys(error.fieldErrors || {}).length > 0) {
        applyFieldErrors(fields, error.fieldErrors);
        mount(banner, errorBanner(error.message));
      } else {
        mount(banner, errorBanner(error instanceof ApiError ? error.message : 'Could not save the host.'));
      }
      submit.disabled = false;
      submit.textContent = host ? 'Save host' : 'Create host';
    } finally {
      busy = false;
    }
  });

  return dialog;
}
