package com.backend.ecommerce.service;

import com.backend.ecommerce.exception.ResourceNotFoundException;
import com.backend.ecommerce.model.Product;
import com.backend.ecommerce.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.*;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    public List<Product> getProductsByCategory(String category) {
        return productRepository.findByCategory(category);
    }

    public List<Product> searchProducts(String keyword) {
        return productRepository.findByNameContainingIgnoreCase(keyword);
    }

    @Transactional
    public Product createProduct(Product product) {
        validateProduct(product);
        product.setId(null);
        product.setSellingPrice(calculateSellingPrice(product));
        product.setCreatedAt(LocalDateTime.now());
        product.setUpdatedAt(null);

        return productRepository.save(product);
    }

    @Transactional
    public Product updateProduct(Long id, Product productDetails) {
        Product product = getProductById(id);
        validateProduct(productDetails);

        product.setName(productDetails.getName());
        product.setDescription(productDetails.getDescription());
        product.setBrand(productDetails.getBrand());
        product.setMrp(productDetails.getMrp());
        product.setDiscountPercentage(productDetails.getDiscountPercentage());
        product.setSellingPrice(calculateSellingPrice(productDetails));
        product.setStockQuantity(productDetails.getStockQuantity());
        product.setCategory(productDetails.getCategory());
        product.setUpdatedAt(LocalDateTime.now());

        return productRepository.save(product);
    }

    @Transactional
    public void deleteProduct(Long id) {
        productRepository.delete(getProductById(id));
    }

    private BigDecimal calculateSellingPrice(Product product) {
        BigDecimal discountAmount = product.getMrp()
                .multiply(product.getDiscountPercentage())
                .movePointLeft(2);

        return product.getMrp()
                .subtract(discountAmount)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void validateProduct(Product product) {
        if (product.getName() == null || product.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product name is required");
        }

        if (product.getMrp() == null || product.getMrp().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "MRP must be greater than zero");
        }

        if (product.getDiscountPercentage() == null) {
            product.setDiscountPercentage(BigDecimal.ZERO);
        }

        if (product.getDiscountPercentage().compareTo(BigDecimal.ZERO) < 0 ||
                product.getDiscountPercentage().compareTo(BigDecimal.valueOf(100)) >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount must be between 0 and less than 100 percent");
        }

        if (product.getMrp().stripTrailingZeros().scale() > 2 ||
                product.getDiscountPercentage().stripTrailingZeros().scale() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "MRP and discount must have at most two decimal places");
        }

        if (calculateSellingPrice(product).compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selling price must be greater than zero");
        }

        if (product.getStockQuantity() == null || product.getStockQuantity() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stock quantity cannot be negative or missing");
        }
    }
}