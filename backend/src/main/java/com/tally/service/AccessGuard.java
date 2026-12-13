package com.tally.service;

import com.tally.exceptions.UserException;
import com.tally.model.Branch;
import com.tally.model.Store;
import com.tally.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccessGuard {

    private final UserService userService;

    public void requireStoreAccess(Store store) {
        requireStoreAccess(currentUser(), store);
    }

    public void requireStoreAccess(User user, Store store) {
        if (!StoreAccess.canAccessStore(user, store)) {
            throw new AccessDeniedException("You do not have access to this store.");
        }
    }

    public void requireStoreManagement(User user, Store store) {
        if (!StoreAccess.canManageStore(user, store)) {
            throw new AccessDeniedException("You do not have permission to manage this store.");
        }
    }

    public void requireBranchAccess(Branch branch) {
        requireBranchAccess(currentUser(), branch);
    }

    public void requireBranchAccess(User user, Branch branch) {
        if (!StoreAccess.canAccessBranch(user, branch)) {
            throw new AccessDeniedException("You do not have access to this branch.");
        }
    }

    public void requireBranchManagement(Branch branch) {
        requireBranchManagement(currentUser(), branch);
    }

    public void requireBranchManagement(User user, Branch branch) {
        if (!StoreAccess.canManageBranch(user, branch)) {
            throw new AccessDeniedException("You do not have permission to manage this branch.");
        }
    }

    private User currentUser() {
        try {
            return userService.getCurrentUser();
        } catch (UserException exception) {
            throw new AccessDeniedException("Could not verify the current user's access.", exception);
        }
    }
}
