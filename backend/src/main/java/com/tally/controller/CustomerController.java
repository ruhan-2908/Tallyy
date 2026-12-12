package com.tally.controller;


import com.tally.payload.response.ApiResponse;
import com.tally.payload.dto.CustomerDto;
import com.tally.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping({"/api/customers", "/api/cutomers"})
public class CustomerController {

    private final CustomerService customerService;

    @PostMapping
    public ResponseEntity<CustomerDto> create(@Valid @RequestBody CustomerDto customer) throws Exception
    {
        return ResponseEntity.ok(customerService.createCustomer(customer));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CustomerDto> update(@PathVariable Long id,
                                           @Valid @RequestBody CustomerDto customer) throws Exception {
        return ResponseEntity.ok(customerService.updateCustomer(id,customer));
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> delete(@PathVariable Long id) throws Exception {
        customerService.deleteCustomer(id);
        return ResponseEntity.ok(ApiResponse.builder()
                .message("Customer deleted successfully")
                .build());
    }

    @GetMapping
    public ResponseEntity<List<CustomerDto>> getAll() throws Exception
    {
        return ResponseEntity.ok(customerService.getAllCustomers());
    }

    @GetMapping("/search")
    public ResponseEntity<List<CustomerDto>> search(@RequestParam String q)
            throws  Exception
    {
        return ResponseEntity.ok(customerService.searchCustomers(q));
    }
}
