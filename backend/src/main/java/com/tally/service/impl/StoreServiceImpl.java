package com.tally.service.impl;

import com.tally.domain.StoreStatus;
import com.tally.domain.UserRole;
import com.tally.exceptions.UserException;
import com.tally.mapper.StoreMapper;
import com.tally.model.Store;
import com.tally.model.StoreContact;
import com.tally.model.User;
import com.tally.payload.dto.StoreDto;
import com.tally.repository.BranchRepository;
import com.tally.repository.CategoryRepository;
import com.tally.repository.CustomerRepository;
import com.tally.repository.ProductRepository;
import com.tally.repository.StoreRepository;
import com.tally.repository.UserRepository;
import com.tally.service.StoreAccess;
import com.tally.service.StoreService;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StoreServiceImpl implements StoreService {

    private final StoreRepository storeRepository;
    private final BranchRepository branchRepository;
    private final CategoryRepository categoryRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    @Override
    @Transactional
    public StoreDto createStore(StoreDto storeDto, User user) {
        if (user.getRole() != UserRole.ROLE_STORE_ADMIN) {
            throw new AccessDeniedException("Only a store administrator can create a store.");
        }
        if (storeRepository.findByStoreAdminId(user.getId()) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This account already has a store.");
        }
        if (storeDto.getBrand() == null || storeDto.getBrand().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A store name is required.");
        }
        Store store = new Store();
        store.setBrand(storeDto.getBrand().trim());
        store.setStoreAdmin(user);
        store.setDescription(storeDto.getDescription());
        store.setStoreType(storeDto.getStoreType());
        store.setContact(storeDto.getContact() == null ? new StoreContact() : storeDto.getContact());
        return StoreMapper.toDTO(storeRepository.save(store));
    }

    @Override
    @Transactional(readOnly = true)
    public StoreDto getStoreById(Long id) throws UserException {
        Store store = getStore(id);
        if (!StoreAccess.belongsToStore(userService.getCurrentUser(), store)) {
            throw new AccessDeniedException("You do not have access to this store.");
        }
        return StoreMapper.toDTO(store);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreDto> getAllStores() throws UserException {
        if (userService.getCurrentUser().getRole() != UserRole.ROLE_ADMIN) {
            throw new AccessDeniedException("Only an administrator can list all stores.");
        }
        return storeRepository.findAll().stream().map(StoreMapper::toDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StoreDto getStoreByAdmin() throws UserException {
        User currentUser = userService.getCurrentUser();
        if (currentUser.getRole() != UserRole.ROLE_STORE_ADMIN
                && currentUser.getRole() != UserRole.ROLE_ADMIN) {
            throw new AccessDeniedException("This account is not a store administrator.");
        }
        return StoreMapper.toDTO(storeRepository.findByStoreAdminId(currentUser.getId()));
    }

    @Override
    @Transactional
    public StoreDto updateStore(Long id, StoreDto storeDto) throws UserException {
        User currentUser = userService.getCurrentUser();
        Store store = getStore(id);
        if (currentUser.getRole() != UserRole.ROLE_STORE_ADMIN
                || store.getStoreAdmin() == null
                || !java.util.Objects.equals(currentUser.getId(), store.getStoreAdmin().getId())) {
            throw new AccessDeniedException("Only the store owner can update store details.");
        }
        if (!StoreAccess.isOperational(store)) {
            throw new AccessDeniedException("This store is not active and cannot be changed.");
        }
        if (storeDto.getBrand() != null && !storeDto.getBrand().isBlank()) {
            store.setBrand(storeDto.getBrand().trim());
        }
        if (storeDto.getDescription() != null) store.setDescription(storeDto.getDescription());
        if (storeDto.getStoreType() != null) store.setStoreType(storeDto.getStoreType());
        if (storeDto.getContact() != null) {
            store.setContact(StoreContact.builder()
                    .address(storeDto.getContact().getAddress())
                    .phone(storeDto.getContact().getPhone())
                    .email(storeDto.getContact().getEmail())
                    .build());
        }
        return StoreMapper.toDTO(storeRepository.save(store));
    }

    @Override
    @Transactional
    public void deleteStore(Long id) throws UserException {
        Store store = getStore(id);
        User currentUser = userService.getCurrentUser();
        boolean isOwner = currentUser.getRole() == UserRole.ROLE_STORE_ADMIN
                && store.getStoreAdmin() != null
                && java.util.Objects.equals(currentUser.getId(), store.getStoreAdmin().getId());
        if (!isOwner) {
            throw new AccessDeniedException("You cannot delete this store.");
        }
        if (!branchRepository.findByStoreId(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Delete or move the store's branches before deleting the store.");
        }
        if (!productRepository.findByStoreId(id).isEmpty()
                || !categoryRepository.findByStoreId(id).isEmpty()
                || !customerRepository.findByStoreId(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Delete the store's products, categories, and customers before deleting the store.");
        }
        List<User> assignedUsers = userRepository.findByStore(store);
        for (User assignedUser : assignedUsers) {
            boolean assignedUserIsOwner = store.getStoreAdmin() != null
                    && java.util.Objects.equals(assignedUser.getId(), store.getStoreAdmin().getId());
            assignedUser.setStore(null);
            assignedUser.setBranch(null);
            if (!assignedUserIsOwner) {
                assignedUser.setActive(false);
            }
        }
        userRepository.saveAll(assignedUsers);
        storeRepository.delete(store);
    }

    @Override
    @Transactional(readOnly = true)
    public StoreDto getStoreByEmployee() throws UserException {
        User currentUser = userService.getCurrentUser();
        Store store = currentUser.getStore();
        if (store == null && currentUser.getBranch() != null) {
            store = currentUser.getBranch().getStore();
        }
        if (store == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No store is assigned to this account.");
        }
        if (!StoreAccess.belongsToStore(currentUser, store)) {
            throw new AccessDeniedException("You do not have access to this store.");
        }
        return StoreMapper.toDTO(store);
    }

    @Override
    @Transactional
    public StoreDto moderateStore(Long id, StoreStatus storeStatus) throws UserException {
        if (userService.getCurrentUser().getRole() != UserRole.ROLE_ADMIN) {
            throw new AccessDeniedException("Only an administrator can moderate stores.");
        }
        Store store = getStore(id);
        if (storeStatus == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store status is required.");
        }
        store.setStatus(storeStatus);
        return StoreMapper.toDTO(storeRepository.save(store));
    }

    private Store getStore(Long id) {
        return storeRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Store not found.")
        );
    }
}
