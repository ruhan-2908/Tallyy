package com.tally.service.impl;

import com.tally.exceptions.UserException;
import com.tally.mapper.BranchMapper;
import com.tally.model.Branch;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.payload.dto.BranchDto;
import com.tally.repository.BranchRepository;
import com.tally.repository.InventoryRepository;
import com.tally.repository.OrderRepository;
import com.tally.repository.StoreRepository;
import com.tally.repository.UserRepository;
import com.tally.service.AccessGuard;
import com.tally.service.BranchService;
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
public class BranchServiceImpl implements BranchService {

    private final UserService userService;
    private final StoreRepository storeRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final InventoryRepository inventoryRepository;
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public BranchDto createBranch(BranchDto branchDto, User ignoredUser) throws UserException {
        User actor = userService.getCurrentUser();
        Store store = actor.getStore();
        if (actor.getRole() == com.tally.domain.UserRole.ROLE_STORE_ADMIN) {
            store = storeRepository.findByStoreAdminId(actor.getId());
        } else if (actor.getBranch() != null) {
            store = actor.getBranch().getStore();
        }
        if (store == null) {
            throw new AccessDeniedException("Only a store administrator or store manager can create a branch.");
        }
        accessGuard.requireStoreManagement(actor, store);
        if (branchDto.getName() == null || branchDto.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A branch name is required.");
        }
        return BranchMapper.toDTO(branchRepository.save(BranchMapper.toEntity(branchDto, store)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchDto> getAllBranchesByStoreId(Long storeId) throws Exception {
        Store store = storeRepository.findById(storeId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Store not found.")
        );
        accessGuard.requireStoreAccess(userService.getCurrentUser(), store);
        return branchRepository.findByStoreId(storeId).stream().map(BranchMapper::toDTO).toList();
    }

    @Override
    @Transactional
    public BranchDto updateBranch(Long branchId, BranchDto branchDto, User ignoredUser) throws Exception {
        Branch existing = getAccessibleBranch(branchId, true);
        if (branchDto.getName() != null && !branchDto.getName().isBlank()) {
            existing.setName(branchDto.getName().trim());
        }
        if (branchDto.getWorkingDays() != null) existing.setWorkingDays(branchDto.getWorkingDays());
        if (branchDto.getEmail() != null) existing.setEmail(branchDto.getEmail());
        if (branchDto.getPhone() != null) existing.setPhone(branchDto.getPhone());
        if (branchDto.getAddress() != null) existing.setAddress(branchDto.getAddress());
        if (branchDto.getOpenTime() != null) existing.setOpenTime(branchDto.getOpenTime());
        if (branchDto.getCloseTime() != null) existing.setCloseTime(branchDto.getCloseTime());
        return BranchMapper.toDTO(branchRepository.save(existing));
    }

    @Override
    @Transactional(readOnly = true)
    public BranchDto getBranchById(Long branchId) throws Exception {
        return BranchMapper.toDTO(getAccessibleBranch(branchId, false));
    }

    @Override
    @Transactional
    public void deleteBranch(Long branchId) throws Exception {
        Branch branch = getAccessibleBranch(branchId, false);
        User actor = userService.getCurrentUser();
        if (actor.getRole() != com.tally.domain.UserRole.ROLE_STORE_ADMIN
                || branch.getStore().getStoreAdmin() == null
                || !java.util.Objects.equals(actor.getId(), branch.getStore().getStoreAdmin().getId())) {
            throw new AccessDeniedException("Only the store owner can delete a branch.");
        }
        List<User> branchUsers = userRepository.findByBranchId(branchId);
        long activeEmployees = branchUsers.stream()
                .filter(user -> user.getActive() == null || user.getActive())
                .count();
        long orders = orderRepository.findByBranchId(branchId).size();
        long inventoryRecords = inventoryRepository.findByBranchId(branchId).size();
        if (activeEmployees > 0 || orders > 0 || inventoryRecords > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot delete branch: " + activeEmployees + " active employee(s), "
                            + orders + " order(s), and " + inventoryRecords + " inventory record(s) must be cleared first.");
        }
        branch.setManager(null);
        branchRepository.save(branch);
        branchUsers.forEach(user -> user.setBranch(null));
        userRepository.saveAll(branchUsers);
        branchRepository.delete(branch);
    }

    private Branch getAccessibleBranch(Long id, boolean management) throws Exception {
        Branch branch = branchRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
        User actor = userService.getCurrentUser();
        if (management) accessGuard.requireStoreManagement(actor, branch.getStore());
        else accessGuard.requireBranchAccess(actor, branch);
        return branch;
    }
}
