package com.chandra.ecommerce.service;

import com.chandra.ecommerce.entity.Product;
import com.chandra.ecommerce.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class CatalogService {
    private final ProductRepository products;

    public CatalogService(ProductRepository products) {
        this.products = products;
    }

    public record Results(List<Product> items, int page, int size, long totalItems, int totalPages) {}

    public Results search(String name, BigDecimal min, BigDecimal max, Integer threshold,
                          int page, int size, String sort, String direction) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Use a valid zero-based page and size 1 to 100");
        if (!Set.of("productId","name","price","quantity").contains(sort)
                || !Set.of("asc","desc").contains(direction))
            throw new IllegalArgumentException("Invalid sort field or direction");
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)
                || (min != null && max != null && min.compareTo(max) > 0))
            throw new IllegalArgumentException("Invalid price range");
        if (threshold != null && threshold < 0)
            throw new IllegalArgumentException("Threshold cannot be negative");

        Specification<Product> spec = (root,query,cb) -> cb.conjunction();
        if (name != null && !name.isBlank()) {
            String needle = name.strip().toLowerCase(Locale.ROOT);
            spec = spec.and((root,q,cb) -> cb.gt(cb.locate(cb.lower(root.get("name")), needle),0));
        }
        if (min != null) spec = spec.and((r,q,c) -> c.ge(r.get("price"),min));
        if (max != null) spec = spec.and((r,q,c) -> c.le(r.get("price"),max));
        if (threshold != null) spec = spec.and((r,q,c) -> c.le(r.get("quantity"),threshold));
        Sort order = Sort.by(Sort.Direction.fromString(direction),sort);
        if (!sort.equals("productId")) order = order.and(Sort.by("productId"));
        var result = products.findAll(spec, PageRequest.of(page,size,order));
        return new Results(result.getContent(), page, size, result.getTotalElements(), result.getTotalPages());
    }
}
