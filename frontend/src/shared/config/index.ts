export const env = {
  apiBaseUrl: import.meta.env.VITE_API_BASE_URL ?? '/api',
  backendBaseUrl: import.meta.env.VITE_BACKEND_BASE_URL ?? window.location.origin,
} as const
