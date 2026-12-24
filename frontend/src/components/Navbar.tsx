import type { FC } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';

import { useAuth } from '../hooks/useAuth';
import { useCart } from '../hooks/useCart';

import styles from '../styles/Navbar.module.css';

/** Clase del NavLink según estado activo/inactivo (evita duplicar estilos). */
function navLinkClass({ isActive }: { isActive: boolean }): string {
  return isActive ? `${styles.link} ${styles.linkActive}` : styles.link;
}

export const Navbar: FC = () => {
  const { user, loading, logout } = useAuth();
  const { itemCount } = useCart();
  const navigate = useNavigate();

  // `loading` → no pintar ninguna
  // rama de sesión: evita el "destello" de enlaces equivocados al recargar.
  const authenticated = !loading && user !== null;
  const anonymous = !loading && user === null;


  /** Cierra la sesión y vuelve al catálogo (pública). */
  const handleLogout = (): void => {
    logout();
    navigate('/');
  };

  return (
    <header className={styles.navbar}>
      <div className={styles.inner}>
        <Link to="/" className={styles.brand}>
          IngShop
        </Link>

        <nav className={styles.nav} aria-label="Navegación principal">
          <NavLink to="/" end className={navLinkClass}>
            Catálogo
          </NavLink>
          {authenticated && (
            <>
              <NavLink to="/cart" className={navLinkClass}>
                Carrito
                {itemCount > 0 && (
                  <span className={styles.badge} aria-hidden="true">
                    {itemCount}
                  </span>
                )}
              </NavLink>
              <NavLink to="/orders" className={navLinkClass}>
                Mis órdenes
              </NavLink>
              <NavLink to="/profile" className={navLinkClass}>
                Perfil
              </NavLink>
              {user.role === 'ADMIN' && (
                <NavLink to="/admin/products" className={navLinkClass}>
                  Panel admin
                </NavLink>
              )}
            </>
          )}
        </nav>

        {authenticated && (
          <div className={styles.session}>
            <button type="button" className={styles.logout} onClick={handleLogout}>
              Cerrar sesión
            </button>
          </div>
        )}

        {anonymous && (
          <div className={styles.guest}>
            <NavLink to="/login" className={navLinkClass}>
              Iniciar sesión
            </NavLink>
            <Link to="/register" className={styles.register}>
              Registrarse
            </Link>
          </div>
        )}
      </div>
    </header>
  );
};
