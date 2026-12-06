package com.backend.ecommerce.controller;

import com.backend.ecommerce.dto.response.ApiResponse;
import com.backend.ecommerce.model.*;
import com.backend.ecommerce.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    public ResponseEntity<List<Order>> getUserOrders(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(orderService.getOrdersByUserId(user.getId()));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrderById(@PathVariable Long orderId,
                                              @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(getAuthorizedOrder(orderId, user));
    }

    @PostMapping
    public ResponseEntity<Order> createOrder(@AuthenticationPrincipal User user,
                                             @RequestBody Map<String, Object> request) {
        Long addressId;

        try {
            addressId = Long.valueOf(String.valueOf(request.get("addressId")));
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Please select a valid delivery address");
        }

        return new ResponseEntity<>(
                orderService.createOrder(user.getId(), addressId), HttpStatus.CREATED);
    }

    @DeleteMapping("/{orderId}")
    public ResponseEntity<ApiResponse> cancelOrder(@PathVariable Long orderId,
                                                   @AuthenticationPrincipal User user) {
        getAuthorizedOrder(orderId, user);
        orderService.cancelOrder(orderId);
        return ResponseEntity.ok(new ApiResponse(true, "Order cancelled successfully"));
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Order>> getAllOrders() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @PutMapping("/admin/{orderId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Order> updateOrderStatus(@PathVariable Long orderId,
                                                   @RequestBody Map<String, String> request) {
        Order.OrderStatus status;

        try {
            status = Order.OrderStatus.valueOf(request.get("status"));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid order status");
        }

        return ResponseEntity.ok(orderService.updateOrderStatus(orderId, status));
    }

    private Order getAuthorizedOrder(Long orderId, User user) {
        Order order = orderService.getOrderById(orderId);

        if (user.getRole() != User.Role.ADMIN && !order.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this order");
        }

        return order;
    }
}