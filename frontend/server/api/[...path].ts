import { createError, defineEventHandler, proxyRequest } from 'h3';
import { getBackendUrl } from '../utils/backend-url';

export default defineEventHandler((event) => {
  const backendUrl = getBackendUrl(event);
  if (!backendUrl) {
    throw createError({ statusCode: 503, statusMessage: 'Backend API URL is not configured' });
  }

  // Keep session cookies first-party by proxying from the frontend origin.
  return proxyRequest(event, `${backendUrl}${event.path}`);
});
