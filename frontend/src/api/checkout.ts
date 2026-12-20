import { client } from './client';

import type { CheckoutConfig, CheckoutRequest, OrderResponse } from '../types/order';

/**
 * Finaliza la compra del carrito del usuario autenticado.
 * El backend valida stock bajo bloqueo de fila, crea la orden y procesa el pago.
 */
export async function checkout(request: CheckoutRequest): Promise<OrderResponse> {
  const { data } = await client.post<OrderResponse>('/checkout', request);
  return data;
}

/**
 * Configuracion publica del checkout (tarifa de envio y moneda).
 */
export async function getCheckoutConfig(): Promise<CheckoutConfig> {
  const { data } = await client.get<CheckoutConfig>('/checkout/config');
  return data;
}
