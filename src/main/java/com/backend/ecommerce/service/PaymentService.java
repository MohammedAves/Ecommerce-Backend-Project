package com.backend.ecommerce.service;

import com.backend.ecommerce.exception.ResourceNotFoundException;
import com.backend.ecommerce.model.*;
import com.backend.ecommerce.repository.PaymentRepository;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static com.backend.ecommerce.model.Order.OrderStatus.PAYMENT_PENDING;
import static com.backend.ecommerce.model.Payment.PaymentStatus.*;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;
    private final AddressService addressService;
    private final EntityManager entityManager;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createPayment(Long orderId, Long userId) throws RazorpayException {
        Order order = orderService.getLockedOrder(orderId);
        validateOwnership(order, userId);

        if (order.getStatus() != PAYMENT_PENDING) {
            throw new RuntimeException("Order is not awaiting payment");
        }

        validateDeliveryAddress(order, userId);

        if (paymentRepository.existsByOrderIdAndStatus(orderId, SUCCESS)) {
            throw new RuntimeException("Order is already paid");
        }

        for (Payment existing : paymentRepository.findByOrderId(orderId)) {
            if (existing.getStatus() == PENDING || existing.getStatus() == PROCESSING) {
                return buildPaymentResponse(existing);
            }
        }

        orderService.refreshShippingAddress(order, userId);

        RazorpayClient razorpayClient = new RazorpayClient(razorpayKeyId, razorpayKeySecret);

        JSONObject options = new JSONObject();
        options.put("amount", toPaise(order.getTotalAmount()));
        options.put("currency", "INR");
        options.put("receipt", "order_" + orderId);

        com.razorpay.Order razorpayOrder = razorpayClient.orders.create(options);

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setRazorpayOrderId(razorpayOrder.get("id"));

        return buildPaymentResponse(paymentRepository.save(payment));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPaymentDetails(Long orderId, Long userId) {
        Order order = orderService.getOrderById(orderId);
        validateOwnership(order, userId);

        if (order.getStatus() != PAYMENT_PENDING) {
            throw new RuntimeException("Order is not awaiting payment");
        }

        validateDeliveryAddress(order, userId);

        Payment payment = paymentRepository.findByOrderId(orderId).stream()
                .filter(p -> p.getStatus() == PENDING || p.getStatus() == PROCESSING)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Pending payment not found"));

        return buildPaymentResponse(payment);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> verifyPayment(String razorpayOrderId, String razorpayPaymentId,
                                             String razorpaySignature, Long userId) throws RazorpayException {

        Payment payment = paymentRepository.findByRazorpayOrderId(razorpayOrderId).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        Order order = orderService.getLockedOrder(payment.getOrder().getId());
        entityManager.refresh(payment);
        validateOwnership(order, userId);

        JSONObject attributes = new JSONObject();
        attributes.put("razorpay_order_id", payment.getRazorpayOrderId());
        attributes.put("razorpay_payment_id", razorpayPaymentId);
        attributes.put("razorpay_signature", razorpaySignature);

        if (!Utils.verifyPaymentSignature(attributes, razorpayKeySecret)) {
            throw new RuntimeException("Invalid payment signature");
        }

        confirmPayment(payment, razorpayPaymentId);

        return Map.of(
                "message", "Payment verified successfully",
                "paymentId", payment.getId(),
                "orderId", order.getId(),
                "status", payment.getStatus().name()
        );
    }

    private void confirmPayment(Payment payment, String razorpayPaymentId) throws RazorpayException {
        if (payment.getStatus() == SUCCESS) {
            if (razorpayPaymentId.equals(payment.getRazorpayPaymentId())) {
                return;
            }
            throw new RuntimeException("Order already paid");
        }

        RazorpayClient razorpayClient = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
        com.razorpay.Payment razorpayPayment = razorpayClient.payments.fetch(razorpayPaymentId);

        String status = razorpayPayment.get("status");
        String orderId = razorpayPayment.get("order_id");
        String currency = razorpayPayment.get("currency");
        long amount = ((Number) razorpayPayment.get("amount")).longValue();

        if (!payment.getRazorpayOrderId().equals(orderId)
                || amount != toPaise(payment.getAmount())
                || !payment.getCurrency().equals(currency)) {
            throw new RuntimeException("Payment details do not match");
        }

        if (!"captured".equals(status)) {
            throw new RuntimeException("Payment is not captured");
        }

        if (paymentRepository.existsByOrderIdAndStatus(payment.getOrder().getId(), SUCCESS)) {
            throw new RuntimeException("Order already paid");
        }

        orderService.confirmPaidOrder(payment.getOrder().getId());

        payment.setRazorpayPaymentId(razorpayPaymentId);
        payment.setPaymentMethod(razorpayPayment.get("method"));
        payment.setStatus(SUCCESS);
        payment.setCompletedAt(LocalDateTime.now());
        payment.setFailureReason(null);

        paymentRepository.save(payment);
    }

    private void validateOwnership(Order order, Long userId) {
        if (!order.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not own this order");
        }
    }

    private void validateDeliveryAddress(Order order, Long userId) {
        if (order.getAddressId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please create an order with a valid delivery address");
        }

        addressService.getAddressById(order.getAddressId(), userId);
    }

    private long toPaise(BigDecimal amount) {
        return amount.multiply(BigDecimal.valueOf(100)).longValueExact();
    }

    private Map<String, Object> buildPaymentResponse(Payment payment) {
        return Map.of(
                "paymentId", payment.getId(),
                "orderId", payment.getOrder().getId(),
                "razorpayOrderId", payment.getRazorpayOrderId(),
                "amount", toPaise(payment.getAmount()),
                "currency", payment.getCurrency(),
                "keyId", razorpayKeyId,
                "status", payment.getStatus().name(),
                "paymentUrl", "http://localhost:8080/payment.html?orderId=" + payment.getOrder().getId()
        );
    }
}