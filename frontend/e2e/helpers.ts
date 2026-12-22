import { expect, type Locator, type Page } from '@playwright/test';

import { API_BASE_URL } from './e2e-env';

export const PRODUCTO_ALTO_STOCK = 'Teclado Mecanico RGB';
export const PRODUCTO_STOCK_BAJO = 'Cable USB-C 100W';

export const TARJETA_APROBADA = '4242 4242 4242 4242';
export const TARJETA_RECHAZADA = '4000 0000 0000 0002';

export const CREDENCIALES_USUARIO = { email: 'user@demo.com', password: 'User123!' };
export const CREDENCIALES_ADMIN = { email: 'admin@demo.com', password: 'Admin123!' };

export async function loginComo(page: Page, email: string, password: string): Promise<void> {
  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Contraseña', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Ingresar' }).click();
  await expect(page.getByRole('button', { name: 'Cerrar sesión' })).toBeVisible();
}

export function tarjetaProducto(page: Page, nombre: string): Locator {
  const slug = nombre
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/(^-|-$)/g, '');
  return page.getByTestId(`product-card-${slug}`);
}

export async function esperarCatalogoListo(page: Page): Promise<void> {
  await expect(page.getByRole('heading', { name: 'Catálogo', level: 1 })).toBeVisible();
  await expect(page.getByRole('status', { name: 'Cargando productos…' })).toHaveCount(0);
}

export async function vaciarCarritoPorApi(page: Page): Promise<void> {
  await page.goto('/cart');
  const token = await page.evaluate(() => window.localStorage.getItem('shop_token'));
  if (token === null) {
    return;
  }
  const respuesta = await page.request.get(`${API_BASE_URL}/cart`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!respuesta.ok()) {
    return;
  }
  const cuerpo = (await respuesta.json()) as { items?: Array<{ id: string }> };
  const items = cuerpo.items ?? [];
  for (const item of items) {
    await page.request.delete(`${API_BASE_URL}/cart/items/${item.id}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
  }
  await page.reload();
}