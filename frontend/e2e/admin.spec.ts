import { expect, test } from '@playwright/test';

import {
  CREDENCIALES_ADMIN,
  CREDENCIALES_USUARIO,
  PRODUCTO_ALTO_STOCK,
  TARJETA_RECHAZADA,
  loginComo,
  tarjetaProducto,
  vaciarCarritoPorApi,
} from './helpers';

test.describe('F7-6 · Checkout rechazado (402) y cambio de estado por admin', () => {
  test('pago rechazado muestra ORD-… estructurado y el admin cancela la orden PENDING', async ({
    page,
    browser,
  }) => {
    // ---- Parte 1: comprador intenta pagar con tarjeta rechazada ----
    await loginComo(page, CREDENCIALES_USUARIO.email, CREDENCIALES_USUARIO.password);

    await vaciarCarritoPorApi(page);

    await page.goto('/');
    const card = tarjetaProducto(page, PRODUCTO_ALTO_STOCK);
    await expect(card).toBeVisible();
    await card.getByRole('button', { name: 'Agregar al carrito' }).click();
    await page.getByRole('link', { name: 'Carrito' }).click();
    await expect(page.getByRole('heading', { name: 'Mi carrito', level: 1 })).toBeVisible();
    await page.getByRole('link', { name: 'Ir a checkout' }).click();
    await expect(page.getByRole('heading', { name: 'Finalizar compra', level: 1 })).toBeVisible();

    await page.getByLabel('Dirección').fill('Calle 123 #45-67, Bogotá');
    await page.getByLabel('Número de tarjeta').fill(TARJETA_RECHAZADA);
    await page.getByLabel(/Nombre del titular/).fill('Usuario Demo E2E');
    await page.getByRole('button', { name: /Pagar/ }).click();

    const rechazo = page.getByRole('alert').filter({ hasText: 'No se pudo procesar el pago' });
    await expect(rechazo).toBeVisible();
    const numeroOrden = (await rechazo.getByText(/^Orden/).textContent())?.match(/ORD-[A-Z0-9]+/)?.[0];
    expect(numeroOrden).toMatch(/^ORD-[A-Z0-9]+$/);
    await expect(rechazo.getByText('PENDING').first()).toBeVisible();

    await page.getByRole('button', { name: 'Reintentar el pago' }).click();
    await expect(
      page.getByRole('heading', { name: 'Finalizar compra', level: 1 }),
    ).toBeVisible();

    // ---- Parte 2: admin cambia el estado de la orden PENDING ----
    const contextoAdmin = await browser.newContext();
    const pageAdmin = await contextoAdmin.newPage();

    pageAdmin.on('dialog', (dialog) => void dialog.accept());

    await loginComo(pageAdmin, CREDENCIALES_ADMIN.email, CREDENCIALES_ADMIN.password);
    await pageAdmin.goto('/admin/orders');
    await expect(pageAdmin.getByRole('heading', { name: 'Órdenes', level: 1 })).toBeVisible();

    await pageAdmin.getByLabel('Filtrar por estado').selectOption('PENDING');
    const fila = pageAdmin
      .getByRole('row')
      .filter({ hasText: numeroOrden ?? '' })
      .first();
    await expect(fila).toBeVisible();
    await expect(fila.getByText('Pendiente de pago')).toBeVisible();

    await fila.getByRole('button', { name: 'Cancelar' }).click();
    await expect(pageAdmin.getByRole('status')).toContainText('fue cancelada');

    await pageAdmin.reload();
    await expect(pageAdmin.getByRole('heading', { name: 'Órdenes', level: 1 })).toBeVisible();
    await pageAdmin.getByLabel('Filtrar por estado').selectOption('PENDING');
    await expect(
      pageAdmin.getByRole('row').filter({ hasText: numeroOrden ?? '' }),
    ).toHaveCount(0);

    await expect(page.getByRole('link', { name: 'Mis órdenes' })).toBeVisible();
    await page.getByRole('link', { name: 'Mis órdenes' }).click();
    const ordenComprador = page
      .getByRole('listitem')
      .filter({ hasText: numeroOrden ?? '' });
    await expect(ordenComprador).toBeVisible();
    await expect(ordenComprador.getByText('Cancelada')).toBeVisible();

    await contextoAdmin.close();
  });
});