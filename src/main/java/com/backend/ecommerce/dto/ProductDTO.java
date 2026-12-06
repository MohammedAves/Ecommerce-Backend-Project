package com.backend.ecommerce.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductDTO {
    private Long id;
    private String name;
    private String description;
    private String brand;
    private BigDecimal mrp;
    private BigDecimal discountPercentage;
    private BigDecimal sellingPrice;
    private Integer stockQuantity;
    private String category;
}