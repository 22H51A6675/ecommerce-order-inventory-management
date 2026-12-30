package com.chandra.ecommerce.service;

import com.chandra.ecommerce.dto.ProductRequest;
import com.chandra.ecommerce.entity.Product;
import com.chandra.ecommerce.exception.BusinessException;
import com.chandra.ecommerce.exception.ResourceNotFoundException;
import com.chandra.ecommerce.repository.ProductRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    // Create product
    @Transactional
    public Product addProduct(ProductRequest request) {

        Product product = new Product(
                request.getName().trim(),
                request.getPrice(),
                request.getQuantity()
        );

        return productRepository.save(product);
    }

    // Get all products
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    // Get product by ID
    public Product getProductById(Long id) {

        return productRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found with ID: " + id));
    }

    // Update product
    @Transactional
    public Product updateProduct(Long id,
                                 ProductRequest request) {

        Product existingProduct = getProductById(id);

        if (request.getVersion() == null) {
            throw new IllegalArgumentException(
                    "Product version is required for updates");
        }

        if (!request.getVersion().equals(
                existingProduct.getVersion())) {

            throw new BusinessException(
                    "Product has already been modified. "
                    + "Refresh and try again.");
        }

        existingProduct.setName(request.getName().trim());
        existingProduct.setPrice(request.getPrice());
        existingProduct.setQuantity(request.getQuantity());

        return productRepository.saveAndFlush(existingProduct);
    }

    // Delete product
    @Transactional
    public void deleteProduct(Long id) {

        Product product = getProductById(id);

        productRepository.delete(product);
        productRepository.flush();
    }
}