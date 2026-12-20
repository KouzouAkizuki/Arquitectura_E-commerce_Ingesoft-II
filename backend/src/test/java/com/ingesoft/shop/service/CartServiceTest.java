package com.ingesoft.shop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ingesoft.shop.entity.Cart;
import com.ingesoft.shop.entity.CartItem;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.enums.Role;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.CartItemRepository;
import com.ingesoft.shop.repository.CartRepository;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.repository.UserRepository;
import com.ingesoft.shop.service.impl.CartServiceImpl;
import com.ingesoft.shop.service.support.UserResolver;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final String EMAIL = "ana@demo.com";

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    private UserResolver userResolver;

    @BeforeEach
    void setUp() {
        userResolver = new UserResolver(userRepository);
    }

    @Test
    @DisplayName("F2-2: removeItem deja el lado inverso del ítem en null")
    void removeItem_eliminaItemVaciaLadoInverso() {
        User user = new User("Ana", EMAIL, "hash-simulado", Role.USER);
        Cart cart = new Cart(user);
        Product product = new Product("Teclado", "Teclado mecánico", new BigDecimal("300000.00"), 10, null);
        CartItem item = new CartItem(cart, product, 1, product.getPrice());
        cart.addItem(item);

        cart.removeItem(item);

        assertThat(cart.getItems()).doesNotContain(item);
        assertThat(item.getCart()).isNull();
    }

    @Test
    @DisplayName("F2-3: usuario inexistente al pedir el carrito lanza USER_NOT_FOUND")
    void get_usuarioInexistente_lanzaUserNotFound() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        CartServiceImpl service = new CartServiceImpl(productRepository, cartRepository,
                cartItemRepository, userResolver);

        BusinessException ex = catchThrowableOfType(() -> service.get(EMAIL), BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND);
        verify(cartRepository, never()).findByUserId(any(UUID.class));
    }

    @Test
    @DisplayName("F2-3: el mensaje conserva el email del usuario inexistente")
    void get_usuarioInexistente_mensajeIncluyeEmail() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        CartServiceImpl service = new CartServiceImpl(productRepository, cartRepository,
                cartItemRepository, userResolver);

        BusinessException ex = catchThrowableOfType(() -> service.get(EMAIL), BusinessException.class);

        assertThat(ex.getMessage()).contains(EMAIL);
    }
}