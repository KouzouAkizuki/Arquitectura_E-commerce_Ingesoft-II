package com.ingesoft.shop.service.impl;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ingesoft.shop.dto.response.ProductResponse;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.service.IProductService;
import com.ingesoft.shop.service.support.PageableFactory;

/**
 * Implementación de {@link IProductService}
 */
@Service
public class ProductServiceImpl implements IProductService {

    private static final String DEFAULT_SORT_FIELD = "name";

    private final ProductRepository productRepository;

    private final PageableFactory pageableFactory;

    public ProductServiceImpl(ProductRepository productRepository, PageableFactory pageableFactory) {
        this.productRepository = productRepository;
        this.pageableFactory = pageableFactory;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> list(int page, int size, String search, String sort) {

        String normalizedSearch = (search == null || search.isBlank()) ? "" : search.trim();
        Pageable pageable = pageableFactory.of(page, size, sort, DEFAULT_SORT_FIELD);
        return productRepository.findCatalogPage(normalizedSearch, true, pageable)
                .map(ProductResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id) {
        Product product = productRepository.findById(id)
                .filter(Product::isAvailable)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND,
                        "El producto " + id + " no existe o no está disponible"));
        return ProductResponse.from(product);
    }

}
