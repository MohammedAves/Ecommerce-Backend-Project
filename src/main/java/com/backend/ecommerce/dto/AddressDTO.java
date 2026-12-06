package com.backend.ecommerce.dto;

import com.backend.ecommerce.model.Address.AddressType;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddressDTO {
    private Long id;
    private String recipientName;
    private String phone;
    private String houseNumber;
    private String locality;
    private String landmark;
    private String city;
    private String state;
    private String pinCode;
    private AddressType addressType;
}