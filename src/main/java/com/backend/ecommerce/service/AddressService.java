package com.backend.ecommerce.service;

import com.backend.ecommerce.dto.AddressDTO;
import com.backend.ecommerce.exception.ResourceNotFoundException;
import com.backend.ecommerce.model.*;
import com.backend.ecommerce.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static com.backend.ecommerce.model.Order.OrderStatus.PAYMENT_PENDING;
import static com.backend.ecommerce.model.Payment.PaymentStatus.*;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    @Transactional
    public AddressDTO addAddress(User user, AddressDTO addressDTO) {
        validateAddress(addressDTO);

        Address address = new Address();
        address.setUser(user);
        updateAddressFields(address, addressDTO);
        return convertToDTO(addressRepository.save(address));
    }

    @Transactional(readOnly = true)
    public List<AddressDTO> getAddresses(Long userId) {
        return addressRepository.findByUserId(userId)
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public Address getAddressById(Long addressId, Long userId) {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Address not found with id: " + addressId));

        if (!address.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Access denied to this address");
        }

        return address;
    }

    @Transactional
    public AddressDTO updateAddress(Long addressId, Long userId, AddressDTO addressDTO) {
        Address address = getAddressById(addressId, userId);
        validateAddressModification(addressId);
        validateAddress(addressDTO);
        updateAddressFields(address, addressDTO);
        return convertToDTO(addressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(Long addressId, Long userId) {
        Address address = getAddressById(addressId, userId);
        validateAddressModification(addressId);
        addressRepository.delete(address);
    }

    private void validateAddress(AddressDTO dto) {
        if (dto.getRecipientName() == null || dto.getRecipientName().isBlank()
                || dto.getRecipientName().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid recipient name");
        }

        if (dto.getPhone() == null || !dto.getPhone().matches("[0-9]{10}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Phone number must contain 10 digits");
        }

        if (dto.getHouseNumber() == null || dto.getHouseNumber().isBlank()
                || dto.getHouseNumber().length() > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid house number");
        }

        if (dto.getLocality() == null || dto.getLocality().isBlank()
                || dto.getLocality().length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid locality");
        }

        if (dto.getLandmark() != null && dto.getLandmark().length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Landmark is too long");
        }

        if (dto.getCity() == null || dto.getCity().isBlank()
                || dto.getCity().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid city");
        }

        if (dto.getState() == null || dto.getState().isBlank()
                || dto.getState().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid state");
        }

        if (dto.getPinCode() == null || !dto.getPinCode().matches("[0-9]{6}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "PIN code must contain 6 digits");
        }

        if (dto.getAddressType() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Address type is required");
        }
    }

    private void validateAddressModification(Long addressId) {
        List<Order> orders = orderRepository.findByAddressIdAndStatus(
                addressId, PAYMENT_PENDING);

        for (Order order : orders) {
            boolean paymentInitiated =
                    paymentRepository.existsByOrderIdAndStatus(order.getId(), PENDING)
                            || paymentRepository.existsByOrderIdAndStatus(order.getId(), PROCESSING);

            if (paymentInitiated) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot modify or delete address while payment is pending");
            }
        }
    }

    private void updateAddressFields(Address address, AddressDTO dto) {
        address.setRecipientName(dto.getRecipientName());
        address.setPhone(dto.getPhone());
        address.setHouseNumber(dto.getHouseNumber());
        address.setLocality(dto.getLocality());
        address.setLandmark(dto.getLandmark());
        address.setCity(dto.getCity());
        address.setState(dto.getState());
        address.setPinCode(dto.getPinCode());
        address.setAddressType(dto.getAddressType());
    }

    private AddressDTO convertToDTO(Address address) {
        return new AddressDTO(
                address.getId(),
                address.getRecipientName(),
                address.getPhone(),
                address.getHouseNumber(),
                address.getLocality(),
                address.getLandmark(),
                address.getCity(),
                address.getState(),
                address.getPinCode(),
                address.getAddressType()
        );
    }
}