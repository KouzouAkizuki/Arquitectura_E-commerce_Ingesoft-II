import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useContext } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { addCartItem, getCart, removeCartItem, updateCartItem } from '../../api/cart';
import { useAuth } from '../../hooks/useAuth';
import type { UserResponse } from '../../types/auth';
import type { CartResponse } from '../../types/cart';
import type { AuthContextValue } from '../AuthContext';

import { CartContext, CartProvider } from '../CartContext';

vi.mock('../../api/cart', () => ({
  addCartItem: vi.fn(),
  getCart: vi.fn(),
  removeCartItem: vi.fn(),
  updateCartItem: vi.fn(),
}));
vi.mock('../../hooks/useAuth', () => ({ useAuth: vi.fn() }));

const getCartMock = vi.mocked(getCart);
const addCartItemMock = vi.mocked(addCartItem);
const updateCartItemMock = vi.mocked(updateCartItem);
const removeCartItemMock = vi.mocked(removeCartItem);
const useAuthMock = vi.mocked(useAuth);

const usuario: UserResponse = {
  id: 'user-1',
  name: 'Ana',
  email: 'ana@demo.com',
  role: 'USER',
  createdAt: '2026-01-01T00:00:00Z',
};

function item(id: string, quantity: number, precio = 100000) {
  return {
    id,
    productId: `prod-${id}`,
    productName: `Producto ${id}`,
    imageUrl: null,
    unitPrice: precio,
    quantity,
    lineTotal: precio * quantity,
  };
}

function carritoDe(items: CartResponse['items'], subtotal: number): CartResponse {
  return { id: 'cart-1', items, subtotal };
}

/** Arnés mínimo: pinta el estado del contexto real para poder assert. */
function CartHarness(): JSX.Element {
  const context = useContext(CartContext);
  if (context === null) {
    throw new Error('CartContext debe usarse dentro de CartProvider');
  }
  const { items, subtotal, itemCount, loading, error, add, update, remove } = context;
  return (
    <div>
      <span data-testid="itemCount">{itemCount}</span>
      <span data-testid="subtotal">{subtotal}</span>
      <span data-testid="loading">{String(loading)}</span>
      <span data-testid="error">{error ?? 'sin-error'}</span>
      <span data-testid="items">{items.length}</span>
      <button
        type="button"
        onClick={() => {
          void add({ productId: 'prod-1', quantity: 1 });
        }}
      >
        agregar
      </button>
      <button
        type="button"
        onClick={() => {
          void update('i-1', { quantity: 5 });
        }}
      >
        actualizar
      </button>
      <button
        type="button"
        onClick={() => {
          void remove('i-1');
        }}
      >
        eliminar
      </button>
      <button
        type="button"
        onClick={() => {
          context.refresh();
        }}
      >
        refrescar
      </button>
    </div>
  );
}

function renderProvider(user: UserResponse | null) {
  useAuthMock.mockReturnValue({
    user,
    loading: false,
    login: vi.fn(),
    logout: vi.fn(),
  } as AuthContextValue);
  return render(
    <CartProvider>
      <CartHarness />
    </CartProvider>,
  );
}

function getCartPendiente(): {
  resolver: (indice: number, value: CartResponse) => void;
  rechazar: (indice: number, error: Error) => void;
} {
  const pendientes: Array<{
    resolve: (value: CartResponse) => void;
    reject: (error: Error) => void;
  }> = [];
  getCartMock.mockImplementation(
    () =>
      new Promise<CartResponse>((resolve, reject) => {
        pendientes.push({ resolve, reject });
      }),
  );
  return {
    resolver: (indice, value) => pendientes[indice - 1]?.resolve(value),
    rechazar: (indice, error) => pendientes[indice - 1]?.reject(error),
  };
}

beforeEach(() => {
  vi.clearAllMocks();
});

describe('CartContext (F7-4: estado global del carrito)', () => {
  it('F7-4: sin sesión no consulta el carrito y expone estado vacío', () => {
    renderProvider(null);

    expect(getCartMock).not.toHaveBeenCalled();
    expect(screen.getByTestId('itemCount')).toHaveTextContent('0');
    expect(screen.getByTestId('items')).toHaveTextContent('0');
    expect(screen.getByTestId('loading')).toHaveTextContent('false');
  });

  it('F7-4: con sesión carga el carrito y itemCount suma las cantidades', async () => {
    getCartMock.mockResolvedValue(carritoDe([item('i-1', 2), item('i-2', 3)], 500000));
    renderProvider(usuario);

    await waitFor(() => {
      expect(screen.getByTestId('itemCount')).toHaveTextContent('5');
    });
    expect(screen.getByTestId('subtotal')).toHaveTextContent('500000');
    expect(getCartMock).toHaveBeenCalledTimes(1);
  });

  it('F7-4: add agrega el ítem devuelto por el backend y actualiza itemCount', async () => {
    getCartMock.mockResolvedValue(carritoDe([], 0));
    addCartItemMock.mockResolvedValue(carritoDe([item('i-1', 1)], 100000));
    renderProvider(usuario);

    await waitFor(() => {
      expect(getCartMock).toHaveBeenCalledTimes(1);
    });

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'agregar' }));
    });

    expect(addCartItemMock).toHaveBeenCalledWith({ productId: 'prod-1', quantity: 1 });
    await waitFor(() => {
      expect(screen.getByTestId('itemCount')).toHaveTextContent('1');
    });
  });

  it('F7-4: update cambia la cantidad del ítem y el estado refleja la respuesta', async () => {
    getCartMock.mockResolvedValue(carritoDe([item('i-1', 1)], 100000));
    updateCartItemMock.mockResolvedValue(carritoDe([item('i-1', 5)], 500000));
    renderProvider(usuario);

    await waitFor(() => {
      expect(screen.getByTestId('itemCount')).toHaveTextContent('1');
    });

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'actualizar' }));
    });

    expect(updateCartItemMock).toHaveBeenCalledWith('i-1', { quantity: 5 });
    await waitFor(() => {
      expect(screen.getByTestId('itemCount')).toHaveTextContent('5');
    });
  });

  it('F7-4: remove elimina el ítem y el estado refleja la respuesta', async () => {
    getCartMock.mockResolvedValue(carritoDe([item('i-1', 1)], 100000));
    removeCartItemMock.mockResolvedValue(carritoDe([], 0));
    renderProvider(usuario);

    await waitFor(() => {
      expect(screen.getByTestId('itemCount')).toHaveTextContent('1');
    });

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'eliminar' }));
    });

    expect(removeCartItemMock).toHaveBeenCalledWith('i-1');
    await waitFor(() => {
      expect(screen.getByTestId('itemCount')).toHaveTextContent('0');
    });
  });

  it('F7-4: error de red al cargar expone mensaje visible en el estado error', async () => {
    getCartMock.mockRejectedValue(new Error('network down'));
    renderProvider(usuario);

    await waitFor(() => {
      expect(screen.getByTestId('error')).toHaveTextContent(
        'Ocurrió un error inesperado al cargar el carrito.',
      );
    });
    expect(screen.getByTestId('items')).toHaveTextContent('0');
    expect(screen.getByTestId('loading')).toHaveTextContent('false');
  });

  it('F7-4: ApiError del backend se muestra textualmente en el estado error', async () => {
    const { ApiError } = await import('../../api/client');
    getCartMock.mockRejectedValue(
      new ApiError({
        status: 500,
        code: 'INTERNAL_ERROR',
        message: 'Error interno simulado',
        timestamp: '2026-01-01T00:00:00Z',
      }),
    );
    renderProvider(usuario);

    await waitFor(() => {
      expect(screen.getByTestId('error')).toHaveTextContent('Error interno simulado');
    });
  });

  it('F7-4: race guard descarta la respuesta obsoleta de la petición anterior', async () => {
    const controlado = getCartPendiente();
    renderProvider(usuario);

    await waitFor(() => {
      expect(getCartMock).toHaveBeenCalledTimes(1);
    });

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'refrescar' }));
    });
    expect(getCartMock).toHaveBeenCalledTimes(2);

    await act(async () => {
      controlado.resolver(2, carritoDe([item('i-1', 1), item('i-2', 1)], 200000));
    });
    await waitFor(() => {
      expect(screen.getByTestId('itemCount')).toHaveTextContent('2');
    });

    await act(async () => {
      controlado.resolver(1, carritoDe([item('i-9', 7)], 700000));
    });

    expect(screen.getByTestId('itemCount')).toHaveTextContent('2');
    expect(screen.getByTestId('subtotal')).toHaveTextContent('200000');
  });

  it('F7-4: cambio de sesión a null vacía el carrito y cancela cargas previas', async () => {
    const controlado = getCartPendiente();
    const { unmount } = renderProvider(usuario);

    await waitFor(() => {
      expect(getCartMock).toHaveBeenCalledTimes(1);
    });

    unmount();
    renderProvider(null);

    expect(getCartMock).toHaveBeenCalledTimes(1);
    expect(screen.getByTestId('itemCount')).toHaveTextContent('0');
    expect(screen.getByTestId('error')).toHaveTextContent('sin-error');

    await act(async () => {
      controlado.resolver(1, carritoDe([item('i-1', 3)], 300000));
    });
    expect(screen.getByTestId('itemCount')).toHaveTextContent('0');
  });
});