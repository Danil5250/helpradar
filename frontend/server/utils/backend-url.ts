import type { H3Event } from 'h3';

export function getBackendUrl(event: H3Event): string {
  const url = useRuntimeConfig(event).apiBase.trim();
  let end = url.length;
  while (end > 0 && url[end - 1] === '/') {
    end -= 1;
  }
  return url.slice(0, end);
}
