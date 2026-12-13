package com.tally.service.impl;

import com.tally.mapper.CustomerMapper;
import com.tally.domain.UserRole;
import com.tally.model.Customer;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.payload.dto.CustomerDto;
import com.tally.repository.CustomerRepository;
import com.tally.repository.OrderRepository;
import com.tally.repository.StoreRepository;
import com.tally.service.CustomerService;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final StoreRepository storeRepository;
    private final UserService userService;

    @Override
    @Transactional
    public CustomerDto createCustomer(CustomerDto customerDto) throws Exception {
        Store store = getCurrentStore();
        if (customerDto.getFullName() == null || customerDto.getFullName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A customer name is required.");
        }
        Customer customer = Customer.builder()
                .fullName(customerDto.getFullName().trim())
                .email(normalizeOptional(customerDto.getEmail()))
                .phone(normalizeOptional(customerDto.getPhone()))
                .store(store)
                .build();
        return CustomerMapper.toDTO(customerRepository.save(customer));
    }

    @Override
    @Transactional
    public CustomerDto updateCustomer(Long id, CustomerDto customerDto) throws Exception {
        Customer customer = getCustomerEntity(id);
        Store store = getCurrentStore();
        requireSameStore(customer, store);
        if (customerDto.getFullName() == null || customerDto.getFullName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A customer name is required.");
        }
        customer.setFullName(customerDto.getFullName().trim());
        customer.setEmail(normalizeOptional(customerDto.getEmail()));
        customer.setPhone(normalizeOptional(customerDto.getPhone()));
        return CustomerMapper.toDTO(customerRepository.save(customer));
    }

    @Override
    @Transactional
    public void deleteCustomer(Long id) throws Exception {
        if (userService.getCurrentUser().getRole() == UserRole.ROLE_BRANCH_CASHIER) {
            throw new AccessDeniedException("Cashiers cannot delete customers.");
        }
        Customer customer = getCustomerEntity(id);
        requireSameStore(customer, getCurrentStore());
        if (orderRepository.existsByCustomerId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This customer has order history and cannot be deleted."
            );
        }
        customerRepository.delete(customer);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerDto getCustomer(Long id) throws Exception {
        Customer customer = getCustomerEntity(id);
        requireSameStore(customer, getCurrentStore());
        return CustomerMapper.toDTO(customer);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerDto> getAllCustomers() throws Exception {
        Store store = getCurrentStore();
        return customerRepository.findByStoreId(store.getId()).stream()
                .map(CustomerMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerDto> searchCustomers(String keyword) throws Exception {
        if (keyword == null || keyword.isBlank()) return List.of();
        Store store = getCurrentStore();
        return customerRepository.searchByStoreAndKeyword(store.getId(), keyword.trim()).stream()
                .map(CustomerMapper::toDTO)
                .toList();
    }

    private Customer getCustomerEntity(Long id) {
        return customerRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found.")
        );
    }

    private Store getCurrentStore() throws Exception {
        User actor = userService.getCurrentUser();
        Store store = actor.getStore();
        if (store == null && actor.getBranch() != null) {
            store = actor.getBranch().getStore();
        }
        if (store == null) {
            store = storeRepository.findByStoreAdminId(actor.getId());
        }
        if (store == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No store is assigned to this account.");
        }
        if (!StoreAccess.canAccessStore(actor, store)) {
            throw new AccessDeniedException("You do not have access to this store.");
        }
        return store;
    }

    private void requireSameStore(Customer customer, Store store) {
        if (customer.getStore() == null || !Objects.equals(customer.getStore().getId(), store.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found.");
        }
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
