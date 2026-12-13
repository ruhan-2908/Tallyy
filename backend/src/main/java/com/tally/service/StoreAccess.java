package com.tally.service;

import com.tally.domain.UserRole;
import com.tally.domain.StoreStatus;
import com.tally.model.Branch;
import com.tally.model.Store;
import com.tally.model.User;

import java.util.Objects;

public final class StoreAccess {

    private StoreAccess() {
    }

    public static boolean canAccessStore(User user, Store store) {
        if (user == null || store == null) return false;
        if (user.getRole() == UserRole.ROLE_ADMIN) return false;
        if (!isOperational(store)) return false;
        return belongsToStore(user, store);
    }

    public static boolean belongsToStore(User user, Store store) {
        if (user == null || store == null) return false;
        if (user.getRole() == UserRole.ROLE_ADMIN) return true;
        if (user.getRole() == UserRole.ROLE_STORE_ADMIN
                && store.getStoreAdmin() != null
                && Objects.equals(user.getId(), store.getStoreAdmin().getId())) return true;
        Store userStore = getStore(user);
        return userStore != null && Objects.equals(userStore.getId(), store.getId());
    }

    public static boolean canManageStore(User user, Store store) {
        if (user == null || store == null) return false;
        if (user.getRole() == UserRole.ROLE_ADMIN) return false;
        if (!isOperational(store)) return false;
        boolean sameStoreAdmin = user.getRole() == UserRole.ROLE_STORE_ADMIN
                && store.getStoreAdmin() != null
                && Objects.equals(user.getId(), store.getStoreAdmin().getId());
        boolean sameStoreManager = user.getRole() == UserRole.ROLE_STORE_MANAGER
                && getStore(user) != null
                && Objects.equals(getStore(user).getId(), store.getId());
        return sameStoreAdmin || sameStoreManager;
    }

    public static boolean canAccessBranch(User user, Branch branch) {
        if (user == null || branch == null) return false;
        if (user.getRole() == UserRole.ROLE_ADMIN) return false;
        if (!isOperational(branch.getStore())) return false;
        if (user.getRole() == UserRole.ROLE_BRANCH_CASHIER
                || user.getRole() == UserRole.ROLE_BRANCH_MANAGER) {
            return user.getBranch() != null
                    && Objects.equals(user.getBranch().getId(), branch.getId());
        }
        return canAccessStore(user, branch.getStore());
    }

    public static boolean canManageBranch(User user, Branch branch) {
        if (user == null || branch == null) return false;
        if (user.getRole() == UserRole.ROLE_ADMIN) return false;
        if (!isOperational(branch.getStore())) return false;
        if (user.getRole() == UserRole.ROLE_BRANCH_MANAGER) {
            return user.getBranch() != null
                    && Objects.equals(user.getBranch().getId(), branch.getId());
        }
        return canManageStore(user, branch.getStore());
    }

    private static Store getStore(User user) {
        if (user.getStore() != null) return user.getStore();
        return user.getBranch() == null ? null : user.getBranch().getStore();
    }

    public static boolean isOperational(Store store) {
        return store != null && (store.getStatus() == null || store.getStatus() == StoreStatus.ACTIVE);
    }
}
