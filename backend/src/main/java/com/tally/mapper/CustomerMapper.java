package com.tally.mapper;

import com.tally.model.Customer;
import com.tally.payload.dto.CustomerDto;

public final class CustomerMapper {

    private CustomerMapper() {
    }

    public static CustomerDto toDTO(Customer customer) {
        if (customer == null) return null;
        CustomerDto dto = new CustomerDto();
        dto.setId(customer.getId());
        dto.setFullName(customer.getFullName());
        dto.setEmail(customer.getEmail());
        dto.setPhone(customer.getPhone());
        dto.setCreatedAt(customer.getCreatedAt());
        return dto;
    }
}
