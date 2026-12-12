package com.tally.service.impl;

import com.tally.exceptions.UserException;
import com.tally.mapper.BranchMapper;
import com.tally.model.Branch;
import com.tally.model.Store;
import com.tally.model.User;
import com.tally.payload.dto.BranchDto;
import com.tally.repository.BranchRepository;
import com.tally.repository.StoreRepository;
import com.tally.service.BranchService;
import com.tally.service.StoreAccess;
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
        if (store == null || !StoreAccess.canManageStore(actor, store)) {
            throw new AccessDeniedException("Only a store administrator or store manager can create a branch.");
        }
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
        if (!StoreAccess.canAccessStore(userService.getCurrentUser(), store)) {
            throw new AccessDeniedException("You do not have access to this store.");
        }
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
        Branch branch = getAccessibleBranch(branchId, true);
        branchRepository.delete(branch);
    }

    private Branch getAccessibleBranch(Long id, boolean management) throws Exception {
        Branch branch = branchRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found.")
        );
        User actor = userService.getCurrentUser();
        boolean allowed = management
                ? StoreAccess.canManageStore(actor, branch.getStore())
                : StoreAccess.canAccessBranch(actor, branch);
        if (!allowed) {
            throw new AccessDeniedException("You do not have access to this branch.");
        }
        return branch;
    }
}
