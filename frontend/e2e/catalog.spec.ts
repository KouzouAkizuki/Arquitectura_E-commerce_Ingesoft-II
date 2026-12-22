import { expect, test } from '@playwright/test';

import {
  PRODUCTO_ALTO_STOCK,
  PRODUCTO_STOCK_BAJO,
  esperarCatalogoListo,
  tarjetaProducto,
} from './helpers';

test.describe('F7-6 · Catálogo: listado, búsqueda, paginación y detalle', () => {
  test('muestra el listado inicial del seed (8 productos) y el badge de stock', async ({
    page,
  }) => {
    await page.goto('/');
    await esperarCatalogoListo(page);

    await expect(tarjetaProducto(page, PRODUCTO_ALTO_STOCK)).toBeVisible();
    await expect(tarjetaProducto(page, PRODUCTO_STOCK_BAJO)).toBeVisible();

    const cardCable = tarjetaProducto(page, PRODUCTO_STOCK_BAJO);
    await expect(cardCable.getByText('Quedan 2')).toBeVisible();

    await expect(
      cardCable.getByRole('link', { name: 'Iniciar sesión para agregar' }),
    ).toBeVisible();
  });

  test('la búsqueda con debounce filtra por nombre y limpia el estado vacío', async ({
    page,
  }) => {
    await page.goto('/');
    await esperarCatalogoListo(page);

    const search = page.getByLabel('Buscar productos');
    await search.fill('Teclado');

    await expect(tarjetaProducto(page, PRODUCTO_ALTO_STOCK)).toBeVisible();
    await expect(tarjetaProducto(page, PRODUCTO_STOCK_BAJO)).toHaveCount(0);

    await search.fill('producto-inexistente-xyz');
    await expect(page.getByText('No se encontraron productos')).toBeVisible();
    await page.getByRole('button', { name: 'Limpiar búsqueda' }).click();

    await esperarCatalogoListo(page);
    await expect(tarjetaProducto(page, PRODUCTO_ALTO_STOCK)).toBeVisible();
  });

  test('el paginador aparece solo cuando hay más de una página', async ({ page }) => {
    await page.goto('/');
    await esperarCatalogoListo(page);

    await expect(page.getByRole('navigation', { name: 'Páginas del catálogo' })).toHaveCount(0);
  });

  test('entra al detalle de un producto y vuelve al catálogo', async ({ page }) => {
    await page.goto('/');
    await esperarCatalogoListo(page);

    await page.getByRole('link', { name: PRODUCTO_ALTO_STOCK }).click();
    await expect(page).toHaveURL(/\/product\/[0-9a-f-]+$/);
    await expect(page.getByRole('heading', { name: 'Descripción', level: 2 })).toBeVisible();
    await expect(page.getByLabel('Cantidad')).toBeVisible();

    await page.getByRole('link', { name: '← Volver al catálogo' }).click();
    await esperarCatalogoListo(page);
  });
});