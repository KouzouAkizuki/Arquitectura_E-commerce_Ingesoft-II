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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.ingesoft.shop.dto.request.AddCartItemRequest;
import com.ingesoft.shop.dto.request.UpdateCartItemRequest;
import com.ingesoft.shop.dto.response.CartResponse;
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

    private CartServiceImpl nuevoServicio() {
        return new CartServiceImpl(productRepository, cartRepository, cartItemRepository,
                userResolver);
    }

    @Test
    @DisplayName("F6-2: add() busca el item existente por repositorio y suma la cantidad")
    void add_productoYaEnCarrito_sumaCantidadSinRecorrerColeccion() {
        User user = new User("Ana", EMAIL, "hash-simulado", Role.USER);
        Product product = producto("Teclado", new BigDecimal("300000.00"), 10);
        Cart cart = new Cart(user);
        CartItem existente = new CartItem(cart, product, 1, product.getPrice());
        cart.addItem(existente);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId()))
                .thenReturn(Optional.of(existente));
        when(cartRepository.save(cart)).thenReturn(cart);
        CartServiceImpl service = new CartServiceImpl(productRepository, cartRepository,
                cartItemRepository, userResolver);

        CartResponse response = service.add(EMAIL, new AddCartItemRequest(product.getId(), 2));

        verify(cartItemRepository).findByCartIdAndProductId(cart.getId(), product.getId());
        assertThat(cart.getItems()).hasSize(1);
        assertThat(existente.getQuantity()).isEqualTo(3);
        assertThat(response.subtotal()).isEqualByComparingTo("900000.00");
    }

    @Test
    @DisplayName("F6-2: add() crea un item nuevo cuando el producto no esta en el carrito")
    void add_productoNuevo_creaItemNuevo() {
        User user = new User("Ana", EMAIL, "hash-simulado", Role.USER);
        Product product = producto("Teclado", new BigDecimal("300000.00"), 10);
        Cart cart = new Cart(user);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId()))
                .thenReturn(Optional.empty());
        when(cartRepository.save(cart)).thenReturn(cart);
        CartServiceImpl service = new CartServiceImpl(productRepository, cartRepository,
                cartItemRepository, userResolver);

        service.add(EMAIL, new AddCartItemRequest(product.getId(), 2));

        verify(cartItemRepository).findByCartIdAndProductId(cart.getId(), product.getId());
        assertThat(cart.getItems()).hasSize(1);
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(2);
    }

    private Product producto(String nombre, BigDecimal precio, int stock) {
        return new Product(nombre, "Descripcion de " + nombre, precio, stock, null);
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

    @Test
    @DisplayName("F7-3: get() crea el carrito si el usuario aun no tiene uno")
    void get_usuarioSinCarrito_loCreaYDevuelveVacio() {
        User user = usuarioPersistido();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = nuevoServicio().get(EMAIL);

        ArgumentCaptor<Cart> captor = ArgumentCaptor.forClass(Cart.class);
        verify(cartRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isEqualTo(user);
        assertThat(response.items()).isEmpty();
        assertThat(response.subtotal()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("F7-3: add() con stock insuficiente lanza INSUFFICIENT_STOCK y no agrega")
    void add_stockInsuficiente_lanzaInsufficientStock() {
        User user = usuarioPersistido();
        Product product = productoPersistido("Cable USB-C", new BigDecimal("20000.00"), 2);
        Cart cart = carritoDe(user);
        CartItem existente = new CartItem(cart, product, 1, product.getPrice());
        cart.addItem(existente);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId()))
                .thenReturn(Optional.of(existente));

        BusinessException ex = catchThrowableOfType(
                () -> nuevoServicio().add(EMAIL, new AddCartItemRequest(product.getId(), 3)),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INSUFFICIENT_STOCK);
        assertThat(cart.getItems()).hasSize(1);
        assertThat(existente.getQuantity()).isEqualTo(1);
        verify(cartRepository, never()).save(any(Cart.class));
    }

    @Test
    @DisplayName("F7-3: add() sobre un producto inexistente lanza PRODUCT_NOT_FOUND")
    void add_productoInexistente_lanzaProductNotFound() {
        User user = usuarioPersistido();
        UUID productoId = UUID.randomUUID();
        Cart cart = carritoDe(user);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(productRepository.findById(productoId)).thenReturn(Optional.empty());

        BusinessException ex = catchThrowableOfType(
                () -> nuevoServicio().add(EMAIL, new AddCartItemRequest(productoId, 1)),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND);
        verify(cartRepository, never()).save(any(Cart.class));
    }

    @Test
    @DisplayName("F7-3: add() sobre un producto desactivado lanza PRODUCT_NOT_FOUND")
    void add_productoNoDisponible_lanzaProductNotFound() {
        User user = usuarioPersistido();
        Product product = productoPersistido("Teclado descontinuado", new BigDecimal("300000.00"), 10);
        product.setAvailable(false);
        Cart cart = carritoDe(user);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));

        BusinessException ex = catchThrowableOfType(
                () -> nuevoServicio().add(EMAIL, new AddCartItemRequest(product.getId(), 1)),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND);
        assertThat(cart.getItems()).isEmpty();
    }

    @Test
    @DisplayName("F7-3: updateQuantity cambia la cantidad del item propio")
    void updateQuantity_itemPropio_actualizaCantidad() {
        User user = usuarioPersistido();
        Product product = productoPersistido("Teclado", new BigDecimal("300000.00"), 10);
        Cart cart = carritoDe(user);
        CartItem item = itemPersistido(cart, product, 1);
        cart.addItem(item);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(cartItemRepository.findById(item.getId())).thenReturn(Optional.of(item));

        CartResponse response = nuevoServicio().updateQuantity(EMAIL, item.getId(),
                new UpdateCartItemRequest(4));

        assertThat(item.getQuantity()).isEqualTo(4);
        assertThat(cart.getItems()).hasSize(1);
        assertThat(response.items()).hasSize(1);
        assertThat(response.subtotal()).isEqualByComparingTo("1200000.00");
    }

    @Test
    @DisplayName("F7-3: updateQuantity por encima del stock lanza INSUFFICIENT_STOCK")
    void updateQuantity_stockInsuficiente_lanzaInsufficientStock() {
        User user = usuarioPersistido();
        Product product = productoPersistido("Cable USB-C", new BigDecimal("20000.00"), 2);
        Cart cart = carritoDe(user);
        CartItem item = itemPersistido(cart, product, 1);
        cart.addItem(item);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(cartItemRepository.findById(item.getId())).thenReturn(Optional.of(item));

        BusinessException ex = catchThrowableOfType(
                () -> nuevoServicio().updateQuantity(EMAIL, item.getId(),
                        new UpdateCartItemRequest(5)),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INSUFFICIENT_STOCK);
        assertThat(item.getQuantity()).isEqualTo(1);
    }

    @Test
    @DisplayName("F7-3: updateQuantity sobre un item de otro carrito lanza NOT_FOUND")
    void updateQuantity_itemAjeno_lanzaNotFound() {
        User user = usuarioPersistido();
        Product product = productoPersistido("Teclado", new BigDecimal("300000.00"), 10);
        Cart ajeno = carritoDe(usuarioOtroPersistido());
        CartItem itemAjeno = itemPersistido(ajeno, product, 1);
        ajeno.addItem(itemAjeno);
        Cart cart = carritoDe(user);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(cartItemRepository.findById(itemAjeno.getId())).thenReturn(Optional.of(itemAjeno));

        BusinessException ex = catchThrowableOfType(
                () -> nuevoServicio().updateQuantity(EMAIL, itemAjeno.getId(),
                        new UpdateCartItemRequest(2)),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        assertThat(ajeno.getItems()).hasSize(1);
        assertThat(itemAjeno.getQuantity()).isEqualTo(1);
    }

    @Test
    @DisplayName("F7-3: remove elimina el item propio y vacia el lado inverso (F2-2)")
    void remove_itemPropio_loEliminaYVaciaLadoInverso() {
        User user = usuarioPersistido();
        Product product = productoPersistido("Teclado", new BigDecimal("300000.00"), 10);
        Cart cart = carritoDe(user);
        CartItem item = itemPersistido(cart, product, 1);
        cart.addItem(item);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(cartItemRepository.findById(item.getId())).thenReturn(Optional.of(item));

        CartResponse response = nuevoServicio().remove(EMAIL, item.getId());

        assertThat(cart.getItems()).isEmpty();
        assertThat(item.getCart()).isNull();
        assertThat(response.items()).isEmpty();
    }

    @Test
    @DisplayName("F7-3: remove sobre un item de otro carrito lanza NOT_FOUND")
    void remove_itemAjeno_lanzaNotFound() {
        User user = usuarioPersistido();
        Product product = productoPersistido("Teclado", new BigDecimal("300000.00"), 10);
        Cart ajeno = carritoDe(usuarioOtroPersistido());
        CartItem itemAjeno = itemPersistido(ajeno, product, 1);
        ajeno.addItem(itemAjeno);
        Cart cart = carritoDe(user);

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(cartItemRepository.findById(itemAjeno.getId())).thenReturn(Optional.of(itemAjeno));

        BusinessException ex = catchThrowableOfType(() -> nuevoServicio().remove(EMAIL, itemAjeno.getId()),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        assertThat(ajeno.getItems()).hasSize(1);
    }

    @Test
    @DisplayName("F7-3: remove sobre un item inexistente lanza NOT_FOUND")
    void remove_itemInexistente_lanzaNotFound() {
        User user = usuarioPersistido();
        Cart cart = carritoDe(user);
        UUID itemId = UUID.randomUUID();

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(cartItemRepository.findById(itemId)).thenReturn(Optional.empty());

        BusinessException ex = catchThrowableOfType(() -> nuevoServicio().remove(EMAIL, itemId),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    /** Usuario con id asignado, como lo haria la persistencia. */
    private User usuarioPersistido() {
        User user = new User("Ana", EMAIL, "hash-simulado", Role.USER);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }

    /** Segundo usuario con id asignado (para los casos de propiedad ajena). */
    private User usuarioOtroPersistido() {
        User user = new User("Otro", "otro@demo.com", "hash-simulado", Role.USER);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }

    /** Carrito con id asignado, como lo haria la persistencia. */
    private Cart carritoDe(User user) {
        Cart cart = new Cart(user);
        ReflectionTestUtils.setField(cart, "id", UUID.randomUUID());
        return cart;
    }

    /** Item de carrito con id asignado, como lo haria la persistencia. */
    private CartItem itemPersistido(Cart cart, Product product, int quantity) {
        CartItem item = new CartItem(cart, product, quantity, product.getPrice());
        ReflectionTestUtils.setField(item, "id", UUID.randomUUID());
        return item;
    }

    /** Producto con id asignado, como lo haria la persistencia. */
    private Product productoPersistido(String nombre, BigDecimal precio, int stock) {
        Product product = producto(nombre, precio, stock);
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
        return product;
    }
}