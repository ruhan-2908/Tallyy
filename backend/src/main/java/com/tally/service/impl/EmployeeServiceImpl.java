package com.tally.service.impl;

import com.tally.domain.UserRole;
import com.tally.exceptions.UserException;
import com.tally.mapper.UserMapper;
import com.tally.model.Branch;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.payload.dto.UserDto;
import com.tally.repository.BranchRepository;
import com.tally.repository.StoreRepository;
import com.tally.repository.UserRepository;
import com.tally.service.EmployeeService;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl implements EmployeeService {

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final BranchRepository branchRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserDto createStoreEmployee(UserDto employee, Long storeId) throws Exception {
        Store store = getStore(storeId);
        requireStoreManager(store);
        requireNewEmployee(employee);
        if (employee.getRole() != UserRole.ROLE_STORE_MANAGER
                && employee.getRole() != UserRole.ROLE_BRANCH_MANAGER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a store manager or branch manager role.");
        }

        User user = createUser(employee);
        user.setStore(store);
        if (employee.getRole() == UserRole.ROLE_BRANCH_MANAGER) {
            Branch branch = getBranch(employee.getBranchId());
            requireBranchInStore(branch, store);
            user.setBranch(branch);
            branch.setManager(user);
        }
        return UserMapper.toDTO(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDto createBranchEmployee(UserDto employee, Long branchId) throws Exception {
        Branch branch = getBranch(branchId);
        requireStoreManager(branch.getStore());
        requireNewEmployee(employee);
        if (employee.getRole() != UserRole.ROLE_BRANCH_CASHIER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only branch cashiers can be created through this endpoint.");
        }

        User user = createUser(employee);
        user.setStore(branch.getStore());
        user.setBranch(branch);
        return UserMapper.toDTO(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDto updateEmployee(Long employeeId, UserDto employeeDetails) throws Exception {
        User actor = userService.getCurrentUser();
        User existing = userRepository.findById(employeeId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found.")
        );
        Store employeeStore = getUserStore(existing);
        requireStoreManager(actor, employeeStore);

        if (employeeDetails.getFullName() != null && !employeeDetails.getFullName().isBlank()) {
            existing.setFullName(employeeDetails.getFullName().trim());
        }
        if (employeeDetails.getEmail() != null && !employeeDetails.getEmail().isBlank()) {
            String email = normalizeEmail(employeeDetails.getEmail());
            User sameEmail = userRepository.findByEmail(email);
            if (sameEmail != null && !Objects.equals(sameEmail.getId(), existing.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That email is already in use.");
            }
            existing.setEmail(email);
        }
        if (employeeDetails.getPhone() != null) {
            existing.setPhone(employeeDetails.getPhone().trim());
        }
        if (employeeDetails.getPassword() != null && !employeeDetails.getPassword().isBlank()) {
            existing.setPassword(passwordEncoder.encode(employeeDetails.getPassword()));
        }
        if (employeeDetails.getBranchId() != null) {
            Branch branch = getBranch(employeeDetails.getBranchId());
            requireBranchInStore(branch, employeeStore);
            existing.setBranch(branch);
        }
        return UserMapper.toDTO(userRepository.save(existing));
    }

    @Override
    @Transactional
    public void deleteEmployee(Long employeeId) throws Exception {
        User actor = userService.getCurrentUser();
        User employee = userRepository.findById(employeeId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found.")
        );
        if (Objects.equals(actor.getId(), employee.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete your own account.");
        }
        requireStoreManager(actor, getUserStore(employee));
        userRepository.delete(employee);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDto> findStoreEmployees(Long storeId, UserRole role) throws Exception {
        Store store = getStore(storeId);
        requireStoreAccess(store);
        return userRepository.findByStore(store).stream()
                .filter(user -> role == null || user.getRole() == role)
                .map(UserMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDto> findBranchEmployees(Long branchId, UserRole role) throws Exception {
        Branch branch = getBranch(branchId);
        requireBranchAccess(branch);
        return userRepository.findByBranchId(branchId).stream()
                .filter(user -> role == null || user.getRole() == role)
                .map(UserMapper::toDTO)
                .toList();
    }

    private User createUser(UserDto employee) {
        User user = UserMapper.toEntity(employee);
        user.setEmail(normalizeEmail(employee.getEmail()));
        user.setPassword(passwordEncoder.encode(employee.getPassword()));
        return user;
    }

    private void requireNewEmployee(UserDto employee) {
        if (employee.getRole() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An employee role is required.");
        }
        if (employee.getEmail() == null || employee.getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An employee email is required.");
        }
        if (employee.getPassword() == null || employee.getPassword().length() < 8
                || employee.getPassword().length() > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employee passwords must be 8 to 72 characters.");
        }
        if (employee.getFullName() == null || employee.getFullName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An employee name is required.");
        }
        if (userRepository.findByEmail(normalizeEmail(employee.getEmail())) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That email is already in use.");
        }
    }

    private Store getStore(Long storeId) {
        return storeRepository.findById(storeId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Store not found.")
        );
    }

    private Branch getBranch(Long branchId) {
        if (branchId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A branch ID is required.");
        }
        return branchRepository.findById(branchId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
    }

    private Store getUserStore(User user) {
        if (user.getStore() != null) return user.getStore();
        if (user.getBranch() != null) return user.getBranch().getStore();
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee is not assigned to a store.");
    }

    private void requireStoreAccess(Store store) throws UserException {
        requireStoreAccess(userService.getCurrentUser(), store);
    }

    private void requireStoreAccess(User actor, Store store) {
        if (!StoreAccess.canAccessStore(actor, store)) {
            throw new org.springframework.security.access.AccessDeniedException("You do not have access to this store.");
        }
    }

    private void requireStoreManager(Store store) throws UserException {
        requireStoreManager(userService.getCurrentUser(), store);
    }

    private void requireStoreManager(User actor, Store store) {
        if (!StoreAccess.canManageStore(actor, store)) {
            throw new org.springframework.security.access.AccessDeniedException("Only a store administrator or store manager can manage employees.");
        }
    }

    private void requireBranchAccess(Branch branch) throws UserException {
        User actor = userService.getCurrentUser();
        if (!StoreAccess.canAccessBranch(actor, branch)) {
            throw new org.springframework.security.access.AccessDeniedException("You do not have access to this branch.");
        }
    }

    private void requireBranchInStore(Branch branch, Store store) {
        if (branch.getStore() == null || !Objects.equals(branch.getStore().getId(), store.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected branch does not belong to this store.");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
