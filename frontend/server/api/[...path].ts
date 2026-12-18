import { createError, defineEventHandler, proxyRequest } from 'h3';

export default defineEventHandler((event) => {
  const { apiBase } = useRuntimeConfig(event);
  const backendUrl = apiBase.trim().replace(/\/+$/, '');
  if (!backendUrl) {
    throw createError({ statusCode: 503, statusMessage: 'Backend API URL is not configured' });
  }

  // Keep session cookies first-party by proxying from the frontend origin.
  return proxyRequest(event, `${backendUrl}${event.path}`);
});
