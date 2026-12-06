package com.backend.ecommerce.service;

import com.backend.ecommerce.exception.ResourceNotFoundException;
import com.backend.ecommerce.model.*;
import com.backend.ecommerce.repository.*;
import jakarta.persistence.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static com.backend.ecommerce.model.Order.OrderStatus.*;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final CartService cartService;
    private final AddressService addressService;
    private final EntityManager entityManager;

    public List<Order> getOrdersByUserId(Long userId) {
        return orderRepository.findByUserId(userId);
    }

    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    @Transactional
    public Order createOrder(Long userId, Long addressId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (addressId == null || addressId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Please select a valid delivery address");
        }

        Address address = addressService.getAddressById(addressId, userId);

        Cart cart = cartService.getCartByUserId(userId);

        if (cart.getItems().isEmpty()) {
            throw new RuntimeException("Cannot create order with empty cart");
        }

        Order order = new Order();
        order.setUser(user);
        order.setAddressId(address.getId());
        order.setShippingAddress(formatShippingAddress(address));

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getItems()) {
            Product product = cartItem.getProduct();

            if (product.getStockQuantity() < cartItem.getQuantity()) {
                throw new RuntimeException("Insufficient stock for product: " + product.getName());
            }

            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setPrice(product.getSellingPrice());

            order.addOrderItem(orderItem);
            totalAmount = totalAmount.add(orderItem.getSubtotal());
        }

        order.setTotalAmount(totalAmount);
        return orderRepository.save(order);
    }

    @Transactional
    public Order confirmPaidOrder(Long orderId) {
        Order order = getLockedOrder(orderId);

        if (order.getStatus() != PAYMENT_PENDING) {
            throw new RuntimeException("Order is not awaiting payment");
        }

        List<OrderItem> items = order.getOrderItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        for (OrderItem item : items) {
            Product product = entityManager.find(
                    Product.class, item.getProduct().getId(), LockModeType.PESSIMISTIC_WRITE);

            entityManager.refresh(product, LockModeType.PESSIMISTIC_WRITE);

            if (product.getStockQuantity() < item.getQuantity()) {
                throw new RuntimeException("Insufficient stock for product: " + product.getName());
            }

            product.setStockQuantity(product.getStockQuantity() - item.getQuantity());
            product.setUpdatedAt(LocalDateTime.now());
        }

        cartService.clearCart(order.getUser().getId());

        order.setStatus(ORDER_PLACED);
        order.setUpdatedAt(LocalDateTime.now());
        return orderRepository.save(order);
    }

    @Transactional
    public Order updateOrderStatus(Long orderId, Order.OrderStatus status) {
        Order order = getLockedOrder(orderId);

        boolean validTransition = switch (order.getStatus()) {
            case ORDER_PLACED -> status == PROCESSING || status == DELIVERED;
            case PROCESSING -> status == SHIPPED || status == DELIVERED;
            case SHIPPED -> status == DELIVERED;
            default -> false;
        };

        if (!validTransition) {
            throw new RuntimeException("Invalid order status transition");
        }

        order.setStatus(status);
        order.setUpdatedAt(LocalDateTime.now());
        return orderRepository.save(order);
    }

    @Transactional
    public void cancelOrder(Long orderId) {
        Order order = getLockedOrder(orderId);

        if (order.getStatus() == CANCELLED) {
            throw new RuntimeException("Order is already cancelled");
        }

        if (order.getStatus() == DELIVERED) {
            throw new RuntimeException("Cannot cancel delivered order");
        }

        if (order.getStatus() != PAYMENT_PENDING) {
            throw new RuntimeException("Paid orders require refund before cancellation");
        }

        boolean paymentInitiated =
                paymentRepository.existsByOrderIdAndStatus(orderId, Payment.PaymentStatus.PENDING)
                        || paymentRepository.existsByOrderIdAndStatus(orderId, Payment.PaymentStatus.PROCESSING);

        if (paymentInitiated) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Cannot cancel order while payment is pending");
        }

        order.setStatus(CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());
        orderRepository.save(order);
    }

    Order getLockedOrder(Long orderId) {
        Order order = entityManager.find(
                Order.class, orderId, LockModeType.PESSIMISTIC_WRITE);

        if (order == null) {
            throw new ResourceNotFoundException("Order not found with id: " + orderId);
        }

        return order;
    }

    void refreshShippingAddress(Order order, Long userId) {
        if (order.getAddressId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Please select a valid delivery address");
        }

        Address address = addressService.getAddressById(order.getAddressId(), userId);
        order.setShippingAddress(formatShippingAddress(address));
        order.setUpdatedAt(LocalDateTime.now());
        orderRepository.save(order);
    }

    private String formatShippingAddress(Address address) {
        StringJoiner shippingAddress = new StringJoiner(", ");

        shippingAddress.add(address.getRecipientName());
        shippingAddress.add(address.getPhone());
        shippingAddress.add(address.getHouseNumber());
        shippingAddress.add(address.getLocality());

        if (address.getLandmark() != null && !address.getLandmark().isBlank()) {
            shippingAddress.add(address.getLandmark());
        }

        shippingAddress.add(address.getCity());
        shippingAddress.add(address.getState() + " - " + address.getPinCode());

        return shippingAddress.toString();
    }
}