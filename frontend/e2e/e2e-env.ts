/**
 * Constantes compartidas del arnés E2E.
 * IPv4/IPv6 de `localhost` en Windows (el backend enlaza solo IPv4).
 */
export const BACKEND_HOST = 'http://127.0.0.1';
export const BACKEND_PORT = process.env.E2E_BACKEND_PORT ?? '8081';
export const BACKEND_URL = `${BACKEND_HOST}:${BACKEND_PORT}`;
export const API_BASE_URL = `${BACKEND_URL}/api`;