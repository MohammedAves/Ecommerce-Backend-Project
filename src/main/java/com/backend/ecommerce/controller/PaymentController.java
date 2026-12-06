package com.backend.ecommerce.controller;

import com.backend.ecommerce.model.User;
import com.backend.ecommerce.service.PaymentService;
import com.razorpay.RazorpayException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/create/{orderId}")
    public ResponseEntity<Map<String, Object>> createPayment(@PathVariable Long orderId,
                                                             @AuthenticationPrincipal User user) throws RazorpayException {
        return ResponseEntity.ok(paymentService.createPayment(orderId, user.getId()));
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<Map<String, Object>> getPayment(@PathVariable Long orderId,
                                                          @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(paymentService.getPaymentDetails(orderId, user.getId()));
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyPayment(@RequestBody Map<String, String> request,
                                                             @AuthenticationPrincipal User user) throws RazorpayException {
        return ResponseEntity.ok(paymentService.verifyPayment(
                request.get("razorpay_order_id"),
                request.get("razorpay_payment_id"),
                request.get("razorpay_signature"),
                user.getId()
        ));
    }
}