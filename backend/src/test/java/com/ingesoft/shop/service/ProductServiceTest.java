package com.ingesoft.shop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.ingesoft.shop.dto.request.ProductRequest;
import com.ingesoft.shop.dto.response.ProductResponse;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.service.impl.ProductAdminServiceImpl;
import com.ingesoft.shop.service.impl.ProductServiceImpl;
import com.ingesoft.shop.service.support.PageableFactory;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    private ProductServiceImpl publicService;

    private ProductAdminServiceImpl adminService;

    private PageableFactory pageableFactory;

    @BeforeEach
    void setUp() {
        pageableFactory = new PageableFactory();
        publicService = new ProductServiceImpl(productRepository, pageableFactory);
        adminService = new ProductAdminServiceImpl(productRepository, pageableFactory);
    }

    @Test
    @DisplayName("R2: crear producto válido persiste la entidad y devuelve el DTO")
    void create_productoValido_loPersisteYDevuelveRespuesta() {
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ProductRequest request = new ProductRequest("Teclado mecánico", "Teclado 60%",
                new BigDecimal("150000.00"), 10, null);

        ProductResponse response = adminService.create(request);

        verify(productRepository).save(any(Product.class));
        assertThat(response.name()).isEqualTo("Teclado mecánico");
        assertThat(response.price()).isEqualByComparingTo("150000.00");
        assertThat(response.stock()).isEqualTo(10);
        assertThat(response.available()).isTrue();
    }

    @Test
    @DisplayName("R5: el catálogo público consulta solo productos disponibles (onlyAvailable=true)")
    void list_catalogoPublico_filtraSoloDisponibles() {
        Product disponible = new Product("Monitor", "Monitor 27\"",
                new BigDecimal("1200000.00"), 5, null);
        when(productRepository.findCatalogPage(anyString(), eq(true), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(disponible)));

        Page<ProductResponse> page = publicService.list(0, 20, "monitor", null);

        verify(productRepository).findCatalogPage(eq("monitor"), eq(true),
                eq(PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "name"))));
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).name()).isEqualTo("Monitor");
        assertThat(page.getContent().get(0).available()).isTrue();
    }

    @Test
    @DisplayName("R5: el listado admin incluye desactivados (onlyAvailable=false)")
    void listAll_listadoAdmin_incluyeDesactivados() {
        Product desactivado = new Product("Laptop", "Laptop 15\"",
                new BigDecimal("3500000.00"), 3, null);
        desactivado.setAvailable(false);
        when(productRepository.findCatalogPage(anyString(), anyBoolean(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(desactivado)));

        Page<ProductResponse> page = adminService.listAll(0, 20, null, null);

        verify(productRepository).findCatalogPage(eq(""), eq(false),
                eq(PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "name"))));
        assertThat(page.getContent().get(0).available()).isFalse();
    }

    @ParameterizedTest(name = "sort=\"{0}\" -> {1} {2}")
    @CsvSource({
            "name, ASC, name",
            "price, ASC, price",
            "-price, DESC, price",
            "'price,desc', DESC, price",
            "injection, ASC, name",
            "'', ASC, name",
    })
    @DisplayName("F3-2: la fábrica de paginación normaliza el sort y nunca lanza excepción")
    void list_sortParametrizado_normalizaPaginacion(String sort, Sort.Direction direction, String property) {
        when(productRepository.findCatalogPage(anyString(), anyBoolean(), any(Pageable.class)))
                .thenReturn(Page.empty());

        publicService.list(0, 20, null, sort);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findCatalogPage(anyString(), anyBoolean(), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getSort()).isEqualTo(Sort.by(direction, property));
        assertThat(pageable.getPageSize()).isEqualTo(20);
    }

    @Test
    @DisplayName("F3-2: un tamaño extremo se acota a [1, 100] sin excepción")
    void list_tamanoExtremo_acotaPaginacion() {
        when(productRepository.findCatalogPage(anyString(), anyBoolean(), any(Pageable.class)))
                .thenReturn(Page.empty());

        publicService.list(0, 1000, null, null);
        publicService.list(-5, 0, null, null);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository, times(2)).findCatalogPage(anyString(), anyBoolean(), captor.capture());
        assertThat(captor.getAllValues().get(0).getPageSize()).isEqualTo(100);
        Pageable segundo = captor.getAllValues().get(1);
        assertThat(segundo.getPageNumber()).isZero();
        assertThat(segundo.getPageSize()).isEqualTo(1);
    }

    @Test
    @DisplayName("F3-2: el servicio admin y el público aceptan exactamente el mismo conjunto de sort")
    void list_ambosServicios_compartenConjuntoDeSort() {
        when(productRepository.findCatalogPage(anyString(), anyBoolean(), any(Pageable.class)))
                .thenReturn(Page.empty());

        publicService.list(0, 10, null, "price");
        adminService.listAll(0, 10, null, "price");

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository, times(2)).findCatalogPage(anyString(), anyBoolean(), captor.capture());
        Pageable publico = captor.getAllValues().get(0);
        Pageable admin = captor.getAllValues().get(1);
        assertThat(publico.getSort()).isEqualTo(admin.getSort());
        assertThat(publico.getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "price"));
    }

    @Test
    @DisplayName("F7-1: getById de un producto inexistente lanza PRODUCT_NOT_FOUND")
    void getById_inexistente_lanzaProductNotFound() {
        UUID id = UUID.randomUUID();
        when(productRepository.findById(id)).thenReturn(Optional.empty());

        BusinessException ex = org.assertj.core.api.Assertions.catchThrowableOfType(
                () -> publicService.getById(id), BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND);
    }

    @Test
    @DisplayName("F7-1: getById de un producto no disponible lanza PRODUCT_NOT_FOUND")
    void getById_noDisponible_lanzaProductNotFound() {
        Product noDisponible = new Product("Monitor", "Monitor 27\"",
                new BigDecimal("1200000.00"), 5, null);
        noDisponible.setAvailable(false);
        when(productRepository.findById(any())).thenReturn(Optional.of(noDisponible));

        BusinessException ex = org.assertj.core.api.Assertions.catchThrowableOfType(
                () -> publicService.getById(noDisponible.getId()), BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND);
    }
}
