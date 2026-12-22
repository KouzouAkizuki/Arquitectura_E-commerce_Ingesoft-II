import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useContext } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getMe, login as loginApi } from '../../api/auth';
import { ApiError, TOKEN_STORAGE_KEY } from '../../api/client';
import type { LoginResponse, UserResponse } from '../../types/auth';

import { AuthProvider, PROFILE_STORAGE_KEY, AuthContext as AuthContextType } from '../AuthContext';

vi.mock('../../api/auth', () => ({
  getMe: vi.fn(),
  login: vi.fn(),
}));

const getMeMock = vi.mocked(getMe);
const loginApiMock = vi.mocked(loginApi);

const perfil: UserResponse = {
  id: 'user-1',
  name: 'Ana',
  email: 'ana@demo.com',
  role: 'USER',
  createdAt: '2026-01-01T00:00:00Z',
};

function useAuthContext() {
  const context = useContext(AuthContextType);
  if (context === null) {
    throw new Error('useAuth debe usarse dentro de AuthProvider');
  }
  return context;
}

function AuthHarness(): JSX.Element {
  const { user, loading, login, logout } = useAuthContext();
  return (
    <div>
      <span data-testid="user">{user === null ? 'sin-sesion' : user.email}</span>
      <span data-testid="loading">{String(loading)}</span>
      <button
        type="button"
        onClick={() => {
          void login({ email: 'ana@demo.com', password: 'User123!' });
        }}
      >
        entrar
      </button>
      <button type="button" onClick={logout}>
        salir
      </button>
    </div>
  );
}

function renderProvider(): void {
  render(
    <AuthProvider>
      <AuthHarness />
    </AuthProvider>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  window.localStorage.clear();
});

describe('AuthContext (F7-4: sesión global JWT + perfil)', () => {
  it('F7-4: sin token al montar, no hay sesión y no se consulta /users/me', async () => {
    renderProvider();

    await waitFor(() => {
      expect(screen.getByTestId('loading')).toHaveTextContent('false');
    });
    expect(screen.getByTestId('user')).toHaveTextContent('sin-sesion');
    expect(getMeMock).not.toHaveBeenCalled();
  });

  it('F7-4: login persiste token y perfil en localStorage y actualiza el estado', async () => {
    const respuesta: LoginResponse = { token: 'jwt-nuevo', user: perfil };
    loginApiMock.mockResolvedValue(respuesta);
    renderProvider();

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'entrar' }));
    });

    expect(window.localStorage.getItem(TOKEN_STORAGE_KEY)).toBe('jwt-nuevo');
    expect(window.localStorage.getItem(PROFILE_STORAGE_KEY)).toBe(JSON.stringify(perfil));
    expect(screen.getByTestId('user')).toHaveTextContent('ana@demo.com');
  });

  it('F7-4: logout limpia token y perfil de localStorage y el estado', async () => {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, 'jwt-existente');
    window.localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(perfil));
    getMeMock.mockResolvedValue(perfil);
    renderProvider();

    await waitFor(() => {
      expect(screen.getByTestId('user')).toHaveTextContent('ana@demo.com');
    });

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'salir' }));
    });

    expect(window.localStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
    expect(window.localStorage.getItem(PROFILE_STORAGE_KEY)).toBeNull();
    expect(screen.getByTestId('user')).toHaveTextContent('sin-sesion');
  });

  it('F7-4: con token persistido, valida con GET /users/me y prevalece el perfil del backend', async () => {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, 'jwt-existente');
    window.localStorage.setItem(
      PROFILE_STORAGE_KEY,
      JSON.stringify({ ...perfil, name: 'Nombre cacheado' }),
    );
    const fresh: UserResponse = { ...perfil, name: 'Ana del backend' };
    getMeMock.mockResolvedValue(fresh);
    renderProvider();

    await waitFor(() => {
      expect(screen.getByTestId('loading')).toHaveTextContent('false');
    });
    expect(getMeMock).toHaveBeenCalledTimes(1);
    expect(screen.getByTestId('user')).toHaveTextContent('ana@demo.com');
    expect(window.localStorage.getItem(PROFILE_STORAGE_KEY)).toBe(JSON.stringify(fresh));
  });

  it('F7-4: 401 en GET /users/me limpia token y perfil', async () => {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, 'jwt-expirado');
    window.localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(perfil));
    getMeMock.mockRejectedValue(
      new ApiError({
        status: 401,
        code: 'UNAUTHORIZED',
        message: 'No autenticado: falta el token JWT o no es valido.',
        timestamp: '2026-01-01T00:00:00Z',
      }),
    );
    renderProvider();

    await waitFor(() => {
      expect(screen.getByTestId('loading')).toHaveTextContent('false');
    });

    expect(window.localStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
    expect(window.localStorage.getItem(PROFILE_STORAGE_KEY)).toBeNull();
    expect(screen.getByTestId('user')).toHaveTextContent('sin-sesion');
  });

  it('F7-4: error 500 en GET /users/me conserva el token y el perfil cacheado', async () => {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, 'jwt-existente');
    window.localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(perfil));
    getMeMock.mockRejectedValue(new Error('fallo de red'));
    renderProvider();

    await waitFor(() => {
      expect(screen.getByTestId('loading')).toHaveTextContent('false');
    });

    expect(window.localStorage.getItem(TOKEN_STORAGE_KEY)).toBe('jwt-existente');
    expect(window.localStorage.getItem(PROFILE_STORAGE_KEY)).not.toBeNull();
  });

  it('F7-4: perfil corrupto en localStorage se ignora (null) sin romperse', async () => {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, 'jwt-existente');
    window.localStorage.setItem(PROFILE_STORAGE_KEY, '{json-invalido');
    getMeMock.mockResolvedValue(perfil);
    renderProvider();

    await waitFor(() => {
      expect(screen.getByTestId('loading')).toHaveTextContent('false');
    });

    expect(screen.getByTestId('user')).toHaveTextContent('ana@demo.com');
    expect(window.localStorage.getItem(PROFILE_STORAGE_KEY)).toBe(JSON.stringify(perfil));
  });

  it('F7-4: perfil cacheado con forma inválida (rol desconocido) no se pinta', async () => {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, 'jwt-existente');
    window.localStorage.setItem(
      PROFILE_STORAGE_KEY,
      JSON.stringify({ ...perfil, role: 'GOD' }),
    );
    getMeMock.mockResolvedValue(perfil);
    renderProvider();

    expect(screen.getByTestId('user')).toHaveTextContent('sin-sesion');

    await waitFor(() => {
      expect(screen.getByTestId('loading')).toHaveTextContent('false');
    });
    expect(screen.getByTestId('user')).toHaveTextContent('ana@demo.com');
  });

  it('F7-4: AuthContext sin proveedor lanza un error explícito', () => {
    function FueraDelProveedor(): JSX.Element {
      useAuthContext();
      return <div />;
    }

    expect(() => render(<FueraDelProveedor />)).toThrow(
      'useAuth debe usarse dentro de AuthProvider',
    );
  });
});