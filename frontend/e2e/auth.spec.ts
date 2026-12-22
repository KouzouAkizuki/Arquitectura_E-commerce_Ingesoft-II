import { expect, test } from '@playwright/test';

import {
  CREDENCIALES_USUARIO,
  esperarCatalogoListo,
  loginComo,
  vaciarCarritoPorApi,
} from './helpers';

test.describe('F7-6 · Auth: registro, login, persistencia y logout', () => {
  test('registro → login → sesión persiste tras recargar → logout limpia el navbar', async ({
    page,
  }) => {
    const emailUnico = `e2e-auth-${Date.now()}@demo.com`;
    const password = 'ClaveE2E123';

    await page.goto('/register');
    await expect(page.getByRole('heading', { name: 'Crear cuenta', level: 1 })).toBeVisible();
    await page.getByLabel('Nombre').fill('Usuario E2E');
    await page.getByLabel('Email').fill(emailUnico);
    await page.getByLabel('Contraseña', { exact: true }).fill(password);
    await page.getByLabel('Confirmar contraseña').fill(password);
    await page.getByRole('button', { name: 'Registrarme' }).click();

    await expect(page).toHaveURL(/\/login$/);

    await expect(page.getByRole('heading', { name: 'Iniciar sesión', level: 1 })).toBeVisible();
    await page.getByLabel('Email').fill(emailUnico);
    await page.getByLabel('Contraseña', { exact: true }).fill(password);
    await page.getByRole('button', { name: 'Ingresar' }).click();

    await expect(page).toHaveURL(/\/$/);
    await esperarCatalogoListo(page);
    await expect(page.getByRole('button', { name: 'Cerrar sesión' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Mis órdenes' })).toBeVisible();

    await page.reload();
    await esperarCatalogoListo(page);
    await expect(page.getByRole('button', { name: 'Cerrar sesión' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Perfil' })).toBeVisible();

    await page.getByRole('button', { name: 'Cerrar sesión' }).click();
    await expect(page.getByRole('banner').getByRole('link', { name: 'Iniciar sesión' }).first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Cerrar sesión' })).toHaveCount(0);
    await page.goto('/orders');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('login con el usuario seed del catálogo funciona y el carrito arranca vacío', async ({
    page,
  }) => {
    await loginComo(page, CREDENCIALES_USUARIO.email, CREDENCIALES_USUARIO.password);
    await expect(page).toHaveURL(/\/$/);

    await vaciarCarritoPorApi(page);
    await expect(page.getByRole('heading', { name: 'Mi carrito', level: 1 })).toBeVisible();
    await expect(page.getByText('Tu carrito está vacío')).toBeVisible();
  });
});