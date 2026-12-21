import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getCart } from '../../api/cart';
import type { CartContextValue } from '../../context/CartContext';
import type { AuthContextValue } from '../../context/AuthContext';
import { useAuth } from '../../hooks/useAuth';
import { useCart } from '../../hooks/useCart';
import type { UserResponse } from '../../types/auth';

import { Navbar } from '../Navbar';

vi.mock('../../hooks/useAuth', () => ({ useAuth: vi.fn() }));
vi.mock('../../hooks/useCart', () => ({ useCart: vi.fn() }));
vi.mock('../../api/cart', () => ({ getCart: vi.fn() }));

const useAuthMock = vi.mocked(useAuth);
const useCartMock = vi.mocked(useCart);
const getCartMock = vi.mocked(getCart);

const user: UserResponse = {
  id: 'user-1',
  name: 'Ana',
  email: 'ana@demo.com',
  role: 'USER',
  createdAt: '2026-01-01T00:00:00Z',
};

const logoutMock = vi.fn();

function cartValue(overrides: Partial<CartContextValue> = {}): CartContextValue {
  return {
    items: [],
    subtotal: 0,
    itemCount: 0,
    loading: false,
    error: null,
    add: vi.fn(),
    update: vi.fn(),
    remove: vi.fn(),
    refresh: vi.fn(),
    ...overrides,
  };
}

/** F6-5: simula catálogo -> carrito -> checkout sin recargar el árbol. */
function NavigationHarness(): JSX.Element {
  const navigate = useNavigate();
  return (
    <div>
      <button type="button" onClick={() => navigate('/cart')}>
        ir-carrito
      </button>
      <button type="button" onClick={() => navigate('/checkout')}>
        ir-checkout
      </button>
    </div>
  );
}

function renderNavbar(cart: CartContextValue, authOverrides: Partial<AuthContextValue> = {}): void {
  useCartMock.mockReturnValue(cart);
  useAuthMock.mockReturnValue({
    user,
    loading: false,
    login: vi.fn(),
    logout: logoutMock,
    ...authOverrides,
  });
  render(
    <MemoryRouter initialEntries={['/']}>
      <Routes>
        <Route path="/" element={<><Navbar /><NavigationHarness /></>} />
        <Route path="/cart" element={<><Navbar /><NavigationHarness /></>} />
        <Route path="/checkout" element={<><Navbar /><NavigationHarness /></>} />
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
});

describe('Navbar (F6-5: insignia desde CartContext)', () => {
  it('pinta la insignia con el itemCount del CartContext sin consultar /api/cart', () => {
    renderNavbar(cartValue({ itemCount: 3 }));

    expect(screen.getByRole('link', { name: /Carrito/ })).toHaveTextContent('3');
    expect(getCartMock).not.toHaveBeenCalled();
  });

  it('sin sesión no muestra la insignia ni el acceso al carrito', () => {
    renderNavbar(cartValue({ itemCount: 3 }), { user: null, loading: false });

    expect(screen.queryByRole('link', { name: /Carrito/ })).not.toBeInTheDocument();
    expect(getCartMock).not.toHaveBeenCalled();
  });

  it('navegar catálogo -> carrito -> checkout no dispara peticiones de /api/cart', async () => {
    renderNavbar(cartValue({ itemCount: 1 }));

    const agent = userEvent.setup();
    await agent.click(screen.getByRole('button', { name: 'ir-carrito' }));
    await agent.click(screen.getByRole('button', { name: 'ir-checkout' }));

    expect(getCartMock).not.toHaveBeenCalled();
    expect(screen.getByRole('link', { name: /Carrito/ })).toBeInTheDocument();
  });

  it('la insignia desaparece al cerrar sesión (el contexto deja de contar ítems)', async () => {
    renderNavbar(cartValue({ itemCount: 2 }));

    expect(screen.getByRole('link', { name: /Carrito/ })).toHaveTextContent('2');

    const agent = userEvent.setup();
    await agent.click(screen.getByRole('button', { name: 'Cerrar sesión' }));

    expect(logoutMock).toHaveBeenCalled();

    renderNavbar(cartValue({ itemCount: 0 }));
    const carrito = screen.getAllByRole('link', { name: /Carrito/ });
    expect(carrito[carrito.length - 1]).not.toHaveTextContent('2');
  });
});