import { expect, test } from '@playwright/test';

import {
  CREDENCIALES_USUARIO,
  PRODUCTO_ALTO_STOCK,
  loginComo,
  tarjetaProducto,
  vaciarCarritoPorApi,
} from './helpers';

test.describe('F7-6 · Carrito: agregar, cantidad, eliminar y badge', () => {
  test.beforeEach(async ({ page }) => {
    await loginComo(page, CREDENCIALES_USUARIO.email, CREDENCIALES_USUARIO.password);
    await vaciarCarritoPorApi(page);
  });

  test('agregar producto actualiza la insignia del navbar; cambiar cantidad y quitar sincronizan', async ({
    page,
  }) => {
    await page.goto('/');
    const card = tarjetaProducto(page, PRODUCTO_ALTO_STOCK);
    await expect(card).toBeVisible();

    await card.getByRole('button', { name: 'Agregar al carrito' }).click();
    await expect(card.getByText('Agregado ✓')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Carrito' })).toContainText('1');

    await page.getByRole('link', { name: 'Carrito' }).click();
    await expect(page.getByRole('heading', { name: 'Mi carrito', level: 1 })).toBeVisible();
    const item = page.getByRole('listitem').filter({ hasText: PRODUCTO_ALTO_STOCK });
    await expect(item).toBeVisible();

    const quantityInput = item.getByRole('spinbutton');
    await expect(quantityInput).toHaveValue('1');

    await item.getByRole('button', { name: 'Aumentar cantidad' }).click();
    await expect(quantityInput).toHaveValue('2');
    await expect(page.getByRole('link', { name: 'Carrito' })).toContainText('2');

    await item.getByRole('button', { name: 'Disminuir cantidad' }).click();
    await expect(quantityInput).toHaveValue('1');
    await expect(page.getByRole('link', { name: 'Carrito' })).toContainText('1');

    await item.getByRole('button', { name: 'Quitar' }).click();
    await expect(page.getByText('Tu carrito está vacío')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Carrito' })).not.toContainText(/\d/);
  });

  test('el carrito arranca vacío para el usuario seed (estado limpio garantizado)', async ({
    page,
  }) => {
    await page.goto('/cart');
    await expect(page.getByRole('heading', { name: 'Mi carrito', level: 1 })).toBeVisible();
    await expect(page.getByText('Tu carrito está vacío')).toBeVisible();
  });
});