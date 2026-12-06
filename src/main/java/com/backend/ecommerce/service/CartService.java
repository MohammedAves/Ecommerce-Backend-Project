package com.backend.ecommerce.service;

import com.backend.ecommerce.dto.*;
import com.backend.ecommerce.exception.ResourceNotFoundException;
import com.backend.ecommerce.model.*;
import com.backend.ecommerce.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductService productService;

    public Cart getCartByUserId(Long userId) {
        return cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found for user: " + userId));
    }

    @Transactional(readOnly = true)
    public CartDTO getCartDTOByUserId(Long userId) {
        return convertToDTO(getCartByUserId(userId));
    }

    @Transactional
    public CartDTO addItemToCart(Long userId, Long productId, Integer quantity) {
        Cart cart = getCartByUserId(userId);
        Product product = productService.getProductById(productId);

        CartItem cartItem = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElse(null);

        if (cartItem != null) {
            cartItem.setQuantity(cartItem.getQuantity() + quantity);
        } else {
            cartItem = new CartItem();
            cartItem.setProduct(product);
            cartItem.setQuantity(quantity);
            cart.addItem(cartItem);
        }

        cart.setUpdatedAt(LocalDateTime.now());
        return convertToDTO(cartRepository.save(cart));
    }

    @Transactional
    public CartDTO updateCartItemQuantity(Long userId, Long cartItemId, Integer quantity) {
        Cart cart = getCartByUserId(userId);
        CartItem cartItem = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));

        if (!cartItem.getCart().getId().equals(cart.getId())) {
            throw new AccessDeniedException("Cart item does not belong to user");
        }

        if (quantity <= 0) {
            cart.removeItem(cartItem);
        } else {
            cartItem.setQuantity(quantity);
        }

        cart.setUpdatedAt(LocalDateTime.now());
        return convertToDTO(cartRepository.save(cart));
    }

    @Transactional
    public CartDTO removeItemFromCart(Long userId, Long cartItemId) {
        return updateCartItemQuantity(userId, cartItemId, 0);
    }

    @Transactional
    public void clearCart(Long userId) {
        Cart cart = getCartByUserId(userId);
        cart.getItems().clear();
        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);
    }

    private CartDTO convertToDTO(Cart cart) {
        BigDecimal totalMrp = cart.getItems().stream()
                .map(item -> item.getProduct().getMrp()
                        .multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPrice = cart.getTotalPrice();
        BigDecimal totalDiscount = totalMrp.subtract(totalPrice);

        CartDTO dto = new CartDTO();
        dto.setId(cart.getId());
        dto.setItems(cart.getItems().stream().map(this::convertToCartItemDTO).toList());
        dto.setTotalMrp(totalMrp);
        dto.setTotalDiscount(totalDiscount);
        dto.setTotalPrice(totalPrice);
        dto.setCreatedAt(cart.getCreatedAt());
        dto.setUpdatedAt(cart.getUpdatedAt());
        return dto;
    }

    private CartItemDTO convertToCartItemDTO(CartItem cartItem) {
        CartItemDTO dto = new CartItemDTO();
        dto.setId(cartItem.getId());
        dto.setProduct(convertToProductDTO(cartItem.getProduct()));
        dto.setQuantity(cartItem.getQuantity());
        dto.setSubtotal(cartItem.getSubtotal());
        return dto;
    }

    private ProductDTO convertToProductDTO(Product product) {
        ProductDTO dto = new ProductDTO();
        dto.setId(product.getId());
        dto.setName(product.getName());
        dto.setDescription(product.getDescription());
        dto.setBrand(product.getBrand());
        dto.setMrp(product.getMrp());
        dto.setDiscountPercentage(product.getDiscountPercentage());
        dto.setSellingPrice(product.getSellingPrice());
        dto.setStockQuantity(product.getStockQuantity());
        dto.setCategory(product.getCategory());
        return dto;
    }
}