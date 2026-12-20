package com.ingesoft.shop.service.impl;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ingesoft.shop.dto.request.AdjustStockRequest;
import com.ingesoft.shop.dto.request.ProductRequest;
import com.ingesoft.shop.dto.response.ProductResponse;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.service.IProductAdminService;
import com.ingesoft.shop.service.support.PageableFactory;

/**
 * Implementación de {@link IProductAdminService}
 */
@Service
public class ProductAdminServiceImpl implements IProductAdminService {

    private static final String DEFAULT_SORT_FIELD = "name";

    private final ProductRepository productRepository;

    private final PageableFactory pageableFactory;

    public ProductAdminServiceImpl(ProductRepository productRepository, PageableFactory pageableFactory) {
        this.productRepository = productRepository;
        this.pageableFactory = pageableFactory;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> listAll(int page, int size, String search, String sort) {

        String normalizedSearch = (search == null || search.isBlank()) ? "" : search.trim();
        Pageable pageable = pageableFactory.of(page, size, sort, DEFAULT_SORT_FIELD);
        return productRepository.findCatalogPage(normalizedSearch, false, pageable)
                .map(ProductResponse::from);
    }

    @Override
    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product(request.name(), request.description(),
                request.price(), request.stock(), request.imageUrl());
        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse update(UUID id, ProductRequest request) {
        Product product = findProduct(id);
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setImageUrl(request.imageUrl());
        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse deactivate(UUID id) {
        Product product = findProduct(id);
        product.setAvailable(false);
        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse adjustStock(UUID id, AdjustStockRequest request) {
        Product product = findProduct(id);
        product.setStock(request.stock());
        return ProductResponse.from(productRepository.save(product));
    }

    private Product findProduct(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND,
                        "El producto " + id + " no existe"));
    }

}
