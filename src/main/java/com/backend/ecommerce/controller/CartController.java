package com.backend.ecommerce.controller;

import com.backend.ecommerce.dto.*;
import com.backend.ecommerce.dto.response.ApiResponse;
import com.backend.ecommerce.model.User;
import com.backend.ecommerce.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class CartController {

    private final CartService cartService;

    @GetMapping
    public ResponseEntity<CartDTO> getCart(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(cartService.getCartDTOByUserId(user.getId()));
    }

    @PostMapping("/items")
    public ResponseEntity<CartDTO> addItemToCart(@AuthenticationPrincipal User user,
                                                 @RequestBody Map<String, Object> request) {
        Long productId;
        Integer quantity;

        try {
            productId = Long.valueOf(String.valueOf(request.get("productId")));
            quantity = Integer.valueOf(String.valueOf(request.get("quantity")));
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid product ID or quantity");
        }

        if (productId <= 0 || quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product ID and quantity must be positive");
        }

        return ResponseEntity.ok(cartService.addItemToCart(user.getId(), productId, quantity));
    }

    @PutMapping("/items/{cartItemId}")
    public ResponseEntity<CartDTO> updateCartItem(@AuthenticationPrincipal User user,
                                                  @PathVariable Long cartItemId,
                                                  @RequestBody Map<String, Integer> request) {
        Integer quantity = request.get("quantity");

        if (quantity == null || quantity < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid quantity");
        }

        return ResponseEntity.ok(cartService.updateCartItemQuantity(user.getId(), cartItemId, quantity));
    }

    @DeleteMapping("/items/{cartItemId}")
    public ResponseEntity<CartDTO> removeItemFromCart(@AuthenticationPrincipal User user,
                                                      @PathVariable Long cartItemId) {
        return ResponseEntity.ok(cartService.removeItemFromCart(user.getId(), cartItemId));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<ApiResponse> clearCart(@AuthenticationPrincipal User user) {
        cartService.clearCart(user.getId());
        return ResponseEntity.ok(new ApiResponse(true, "Cart cleared successfully"));
    }
}