package com.tally.service;

import com.tally.payload.dto.CustomerDto;

import java.util.List;

public interface CustomerService {
    CustomerDto createCustomer(CustomerDto customer) throws Exception;
    CustomerDto updateCustomer(Long id, CustomerDto customer) throws Exception;
    void deleteCustomer(Long id) throws Exception;
    CustomerDto getCustomer(Long id) throws Exception;
    List<CustomerDto> getAllCustomers() throws Exception;
    List<CustomerDto> searchCustomers(String keyword) throws  Exception;
}
