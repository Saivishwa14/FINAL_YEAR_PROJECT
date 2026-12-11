import { apiFetch } from './client';

export function saveFile(data, name, type) {
  const content = typeof data === 'string' ? data : JSON.stringify(data, null, 2);
  const url = URL.createObjectURL(new Blob([content], { type }));
  Object.assign(document.createElement('a'), { href: url, download: name }).click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export async function download(path, name, type = 'text/csv') {
  saveFile(await apiFetch(path), name, type);
}
