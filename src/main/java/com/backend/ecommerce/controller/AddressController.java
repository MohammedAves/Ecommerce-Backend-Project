package com.backend.ecommerce.controller;

import com.backend.ecommerce.dto.AddressDTO;
import com.backend.ecommerce.model.User;
import com.backend.ecommerce.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AddressController {

    private final AddressService addressService;

    @PostMapping
    public ResponseEntity<AddressDTO> addAddress(
            @AuthenticationPrincipal User user,
            @RequestBody AddressDTO addressDTO) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(addressService.addAddress(user, addressDTO));
    }

    @GetMapping
    public ResponseEntity<List<AddressDTO>> getAddresses(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(addressService.getAddresses(user.getId()));
    }

    @PutMapping("/{addressId}")
    public ResponseEntity<AddressDTO> updateAddress(
            @AuthenticationPrincipal User user,
            @PathVariable Long addressId,
            @RequestBody AddressDTO addressDTO) {
        return ResponseEntity.ok(
                addressService.updateAddress(addressId, user.getId(), addressDTO));
    }

    @DeleteMapping("/{addressId}")
    public ResponseEntity<Void> deleteAddress(
            @AuthenticationPrincipal User user,
            @PathVariable Long addressId) {
        addressService.deleteAddress(addressId, user.getId());
        return ResponseEntity.noContent().build();
    }
}