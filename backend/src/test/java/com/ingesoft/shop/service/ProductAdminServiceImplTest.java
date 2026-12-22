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

import com.ingesoft.shop.dto.request.AdjustStockRequest;
import com.ingesoft.shop.dto.request.ProductRequest;
import com.ingesoft.shop.dto.response.ProductResponse;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.service.impl.ProductAdminServiceImpl;
import com.ingesoft.shop.service.support.PageableFactory;

@ExtendWith(MockitoExtension.class)
class ProductAdminServiceImplTest {

    private static final BigDecimal PRECIO = new BigDecimal("250000.00");

    @Mock
    private ProductRepository productRepository;

    private ProductAdminServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProductAdminServiceImpl(productRepository, new PageableFactory());
    }

    @Test
    @DisplayName("F7-3: create persiste el producto con los datos del request")
    void create_persisteProductoConDatosDelRequest() {
        ProductRequest request = new ProductRequest("Teclado", "Teclado mecánico", PRECIO, 10,
                "/img/productos/teclado.webp");
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = service.create(request);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        Product guardado = captor.getValue();
        assertThat(guardado.getName()).isEqualTo("Teclado");
        assertThat(guardado.getDescription()).isEqualTo("Teclado mecánico");
        assertThat(guardado.getPrice()).isEqualByComparingTo(PRECIO);
        assertThat(guardado.getStock()).isEqualTo(10);
        assertThat(guardado.getImageUrl()).isEqualTo("/img/productos/teclado.webp");
        assertThat(response.name()).isEqualTo("Teclado");
        assertThat(response.price()).isEqualByComparingTo(PRECIO);
    }

    @Test
    @DisplayName("F7-3: update sobreescribe todos los campos del producto existente")
    void update_sobrescribeCamposExistentes() {
        Product existente = producto("Teclado viejo", 3);
        ProductRequest request = new ProductRequest("Teclado nuevo", "Nueva descripcion",
                new BigDecimal("300000.00"), 7, null);
        when(productRepository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(productRepository.save(existente)).thenReturn(existente);

        ProductResponse response = service.update(existente.getId(), request);

        assertThat(existente.getName()).isEqualTo("Teclado nuevo");
        assertThat(existente.getDescription()).isEqualTo("Nueva descripcion");
        assertThat(existente.getPrice()).isEqualByComparingTo("300000.00");
        assertThat(existente.getStock()).isEqualTo(7);
        assertThat(existente.getImageUrl()).isNull();
        assertThat(response.name()).isEqualTo("Teclado nuevo");
        assertThat(response.stock()).isEqualTo(7);
    }

    @Test
    @DisplayName("F7-3: update sobre un producto inexistente lanza PRODUCT_NOT_FOUND")
    void update_productoInexistente_lanzaProductNotFound() {
        UUID id = UUID.randomUUID();
        when(productRepository.findById(id)).thenReturn(Optional.empty());
        ProductRequest request = new ProductRequest("Teclado", "Descripcion", PRECIO, 1, null);

        BusinessException ex = catchThrowableOfType(
                () -> service.update(id, request), BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND);
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    @DisplayName("F7-3: deactivate marca el producto como no disponible")
    void deactivate_marcaNoDisponible() {
        Product existente = producto("Teclado", 3);
        when(productRepository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(productRepository.save(existente)).thenReturn(existente);

        ProductResponse response = service.deactivate(existente.getId());

        assertThat(existente.isAvailable()).isFalse();
        assertThat(response.available()).isFalse();
    }

    @Test
    @DisplayName("F7-3: adjustStock fija el stock exacto enviado por el admin")
    void adjustStock_fijaStockExacto() {
        Product existente = producto("Teclado", 3);
        when(productRepository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(productRepository.save(existente)).thenReturn(existente);

        ProductResponse response = service.adjustStock(existente.getId(), new AdjustStockRequest(25));

        assertThat(existente.getStock()).isEqualTo(25);
        assertThat(response.stock()).isEqualTo(25);
    }

    @Test
    @DisplayName("F7-3: adjustStock acepta stock cero (reposicion vaciada)")
    void adjustStock_aceptaStockCero() {
        Product existente = producto("Teclado", 3);
        when(productRepository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(productRepository.save(existente)).thenReturn(existente);

        service.adjustStock(existente.getId(), new AdjustStockRequest(0));

        assertThat(existente.getStock()).isZero();
    }

    @Test
    @DisplayName("F7-3: adjustStock sobre un producto inexistente lanza PRODUCT_NOT_FOUND")
    void adjustStock_productoInexistente_lanzaProductNotFound() {
        UUID id = UUID.randomUUID();
        when(productRepository.findById(id)).thenReturn(Optional.empty());

        BusinessException ex = catchThrowableOfType(
                () -> service.adjustStock(id, new AdjustStockRequest(5)), BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND);
        verify(productRepository, never()).save(any(Product.class));
    }

    private Product producto(String nombre, int stock) {
        return new Product(nombre, "Descripcion de " + nombre, PRECIO, stock, null);
    }
}