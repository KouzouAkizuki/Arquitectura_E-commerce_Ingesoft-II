import { expect, test } from '@playwright/test';

import {
  CREDENCIALES_USUARIO,
  PRODUCTO_ALTO_STOCK,
  TARJETA_APROBADA,
  loginComo,
  tarjetaProducto,
  vaciarCarritoPorApi,
} from './helpers';

test.describe('F7-6 · Checkout feliz: crear orden con tarjeta aprobada', () => {
  test.beforeEach(async ({ page }) => {
    await loginComo(page, CREDENCIALES_USUARIO.email, CREDENCIALES_USUARIO.password);
    await vaciarCarritoPorApi(page);
  });

  test('comprar con tarjeta aprobada crea la orden y aparece en Mis órdenes', async ({
    page,
  }) => {
    await page.goto('/');
    const card = tarjetaProducto(page, PRODUCTO_ALTO_STOCK);
    await expect(card).toBeVisible();
    await card.getByRole('button', { name: 'Agregar al carrito' }).click();
    await expect(page.getByRole('link', { name: 'Carrito' })).toContainText('1');

    await page.getByRole('link', { name: 'Carrito' }).click();
    await expect(page.getByRole('heading', { name: 'Mi carrito', level: 1 })).toBeVisible();
    await page.getByRole('link', { name: 'Ir a checkout' }).click();
    await expect(page.getByRole('heading', { name: 'Finalizar compra', level: 1 })).toBeVisible();

    await page.getByLabel('Dirección').fill('Calle 123 #45-67, Bogotá');
    await page.getByLabel('Número de tarjeta').fill(TARJETA_APROBADA);
    await page.getByLabel(/Nombre del titular/).fill('Usuario Demo E2E');

    const submit = page.getByRole('button', { name: /Pagar/ });
    await expect(submit).toBeVisible();
    await submit.click();

    const exito = page.getByRole('status').filter({ hasText: 'Compra realizada' });
    await expect(exito).toBeVisible();
    const numeroOrden = (await exito.getByText(/^Su orden/).textContent())?.match(/ORD-[A-Z0-9]+/)?.[0];
    expect(numeroOrden).toMatch(/^ORD-[A-Z0-9]+$/);

    await page.getByRole('link', { name: 'Ver mis órdenes' }).click();
    await expect(page.getByRole('heading', { name: 'Mis órdenes', level: 1 })).toBeVisible();
    const orden = page.getByRole('listitem').filter({ hasText: numeroOrden ?? '' });
    await expect(orden).toBeVisible();
    await expect(orden.getByText('Pagada')).toBeVisible();

    await page.getByRole('link', { name: 'Carrito' }).click();
    await expect(page.getByText('Tu carrito está vacío')).toBeVisible();
  });
});