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
import org.springframework.security.access.AccessDeniedException;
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
        User actor = userService.getCurrentUser();
        requireStoreManager(actor, store);
        requireNewEmployee(employee);
        if (employee.getRole() != UserRole.ROLE_STORE_MANAGER
                && employee.getRole() != UserRole.ROLE_BRANCH_MANAGER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a store manager or branch manager role.");
        }
        if (employee.getRole() == UserRole.ROLE_STORE_MANAGER
                && actor.getRole() != UserRole.ROLE_STORE_ADMIN) {
            throw new AccessDeniedException("Only the store owner can create another store manager.");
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
        User actor = userService.getCurrentUser();
        if (actor.getRole() == UserRole.ROLE_BRANCH_MANAGER) {
            if (!StoreAccess.canManageBranch(actor, branch)) {
                throw new AccessDeniedException("You can only manage employees assigned to your branch.");
            }
        } else {
            requireStoreManager(actor, branch.getStore());
        }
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
        requireEmployeeManagementAccess(actor, existing);
        if (employeeDetails.getRole() != null && employeeDetails.getRole() != existing.getRole()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employee roles cannot be changed after creation.");
        }
        if (employeeDetails.getPassword() != null && !employeeDetails.getPassword().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use the password reset action to change an employee password.");
        }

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
        if (employeeDetails.getBranchId() != null) {
            if (actor.getRole() == UserRole.ROLE_BRANCH_MANAGER
                    && (existing.getBranch() == null
                    || !Objects.equals(existing.getBranch().getId(), employeeDetails.getBranchId()))) {
                throw new AccessDeniedException("You cannot move employees out of your branch.");
            }
            Branch branch = getBranch(employeeDetails.getBranchId());
            requireBranchInStore(branch, employeeStore);
            existing.setBranch(branch);
        }
        return UserMapper.toDTO(userRepository.save(existing));
    }

    @Override
    @Transactional
    public void deleteEmployee(Long employeeId) throws Exception {
        deactivateEmployee(employeeId);
    }

    @Override
    @Transactional
    public void deactivateEmployee(Long employeeId) throws Exception {
        User actor = userService.getCurrentUser();
        User employee = userRepository.findById(employeeId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found.")
        );
        if (Objects.equals(actor.getId(), employee.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot deactivate your own account.");
        }
        requireEmployeeManagementAccess(actor, employee);
        employee.setActive(false);
        userRepository.save(employee);
    }

    @Override
    @Transactional
    public void resetEmployeePassword(Long employeeId, String newPassword) throws Exception {
        if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employee passwords must be 8 to 72 characters.");
        }
        User actor = userService.getCurrentUser();
        User employee = userRepository.findById(employeeId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found.")
        );
        requireEmployeeManagementAccess(actor, employee);
        employee.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(employee);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDto> findStoreEmployees(Long storeId, UserRole role) throws Exception {
        Store store = getStore(storeId);
        requireStoreManager(userService.getCurrentUser(), store);
        return userRepository.findByStore(store).stream()
                .filter(user -> role == null || user.getRole() == role)
                .map(UserMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDto> findBranchEmployees(Long branchId, UserRole role) throws Exception {
        Branch branch = getBranch(branchId);
        requireBranchManagementAccess(userService.getCurrentUser(), branch);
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

    private void requireBranchManagementAccess(User actor, Branch branch) {
        if (!StoreAccess.canManageBranch(actor, branch)) {
            throw new AccessDeniedException("You cannot manage employees for this branch.");
        }
    }

    private void requireEmployeeManagementAccess(User actor, User employee) {
        UserRole employeeRole = employee.getRole();
        if (employeeRole == UserRole.ROLE_ADMIN || employeeRole == UserRole.ROLE_STORE_ADMIN) {
            throw new AccessDeniedException("This account cannot be managed as an employee.");
        }
        if (employeeRole == UserRole.ROLE_STORE_MANAGER
                && actor.getRole() != UserRole.ROLE_STORE_ADMIN) {
            throw new AccessDeniedException("Only the store owner can manage a store manager.");
        }
        if (actor.getRole() == UserRole.ROLE_BRANCH_MANAGER) {
            if (employeeRole != UserRole.ROLE_BRANCH_CASHIER
                    || employee.getBranch() == null
                    || !StoreAccess.canManageBranch(actor, employee.getBranch())) {
                throw new AccessDeniedException("You can only manage cashiers assigned to your branch.");
            }
            return;
        }
        Store employeeStore = getUserStore(employee);
        requireStoreManager(actor, employeeStore);
        if (actor.getRole() == UserRole.ROLE_STORE_MANAGER
                && employeeRole == UserRole.ROLE_STORE_MANAGER) {
            throw new AccessDeniedException("A store manager cannot manage another store manager.");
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
