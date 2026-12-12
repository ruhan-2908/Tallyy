package com.tally.configuration;

import com.tally.domain.StoreStatus;
import com.tally.domain.UserRole;
import com.tally.model.Branch;
import com.tally.model.Store;
import com.tally.model.StoreContact;
import com.tally.model.User;
import com.tally.repository.BranchRepository;
import com.tally.repository.StoreRepository;
import com.tally.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Component
@Profile("dev")
public class DemoDataSeeder implements ApplicationRunner {
    private static final String DEMO_OWNER_EMAIL = "owner@example.test";
    private static final String DEMO_STORE_NAME = "Tallyy Demo Store";

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;

    public DemoDataSeeder(UserRepository userRepository,
                          StoreRepository storeRepository,
                          BranchRepository branchRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${DEMO_PASSWORD:}") String demoPassword) {
        this.userRepository = userRepository;
        this.storeRepository = storeRepository;
        this.branchRepository = branchRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seed();
    }

    public void seed() {
        if (demoPassword == null || demoPassword.length() < 8 || demoPassword.length() > 72) {
            throw new IllegalStateException("Set DEMO_PASSWORD to a value between 8 and 72 characters for the dev profile.");
        }

        ensureUser("Platform Admin", "platform-admin@example.test", UserRole.ROLE_ADMIN, null, null);
        User owner = userRepository.findByEmail(DEMO_OWNER_EMAIL);
        boolean newOwner = owner == null;
        if (newOwner) {
            owner = createUser("Demo Owner", DEMO_OWNER_EMAIL, UserRole.ROLE_STORE_ADMIN);
        } else if (owner.getRole() != UserRole.ROLE_STORE_ADMIN) {
            log.error("Demo seeding skipped: {} exists with role {}, expected ROLE_STORE_ADMIN.",
                    DEMO_OWNER_EMAIL, owner.getRole());
            return;
        }

        Store store = storeRepository.findByStoreAdminId(owner.getId());
        if (store == null && !newOwner) {
            log.error("Demo seeding skipped: {} exists but has no store; existing accounts are not modified.",
                    DEMO_OWNER_EMAIL);
            return;
        }
        if (store == null) {
            store = new Store();
            store.setBrand(DEMO_STORE_NAME);
            store.setDescription("Local development demo workspace.");
            store.setStoreType("Retail");
            store.setStatus(StoreStatus.ACTIVE);
            store.setStoreAdmin(owner);
            store.setContact(StoreContact.builder()
                    .address("1 Demo Street")
                    .phone("555-0100")
                    .email(DEMO_OWNER_EMAIL)
                    .build());
            store = storeRepository.save(store);
        }

        List<Branch> branches = branchRepository.findByStoreId(store.getId());
        Branch branch;
        if (branches.isEmpty() && newOwner) {
            branch = branchRepository.save(Branch.builder()
                    .name("Main Demo Branch")
                    .address("1 Demo Street")
                    .email("branch@example.test")
                    .phone("555-0101")
                    .workingDays(List.of("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"))
                    .openTime(LocalTime.of(9, 0))
                    .closeTime(LocalTime.of(18, 0))
                    .store(store)
                    .build());
        } else if (branches.isEmpty()) {
            log.error("Demo seeding skipped for store-linked accounts: existing store {} has no branch.",
                    store.getId());
            return;
        } else {
            branch = branches.get(0);
            if (newOwner && !Objects.equals(store.getBrand(), DEMO_STORE_NAME)) {
                log.error("Demo seeding skipped: the demo owner is not associated with the expected demo store.");
                return;
            }
        }

        ensureUser("Demo Store Manager", "manager@example.test", UserRole.ROLE_STORE_MANAGER, store, null);
        ensureUser("Demo Branch Manager", "branchmanager@example.test", UserRole.ROLE_BRANCH_MANAGER, store, branch);
        ensureUser("Demo Cashier", "cashier@example.test", UserRole.ROLE_BRANCH_CASHIER, store, branch);
        log.info("Demo accounts are ready for store {} and branch {}.", store.getId(), branch.getId());
    }

    private User createUser(String fullName, String email, UserRole role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setRole(role);
        user.setPassword(passwordEncoder.encode(demoPassword));
        user.setActive(true);
        return userRepository.save(user);
    }

    private void ensureUser(String fullName, String email, UserRole role, Store store, Branch branch) {
        User existing = userRepository.findByEmail(email);
        if (existing == null) {
            User user = createUser(fullName, email, role);
            user.setStore(store);
            user.setBranch(branch);
            userRepository.save(user);
            return;
        }

        boolean sameStore = store == null
                ? existing.getStore() == null && existing.getBranch() == null
                : existing.getStore() != null
                    && Objects.equals(existing.getStore().getId(), store.getId());
        boolean sameBranch = branch == null
                ? existing.getBranch() == null
                : existing.getBranch() != null
                    && Objects.equals(existing.getBranch().getId(), branch.getId());
        if (existing.getRole() != role || !sameStore || !sameBranch) {
            log.error("Demo account {} was not changed: expected role/store/branch {}/{}/{}, found {}/{}/{}.",
                    email, role, id(store), id(branch), existing.getRole(),
                    id(existing.getStore()), id(existing.getBranch()));
            return;
        }
        log.info("Demo account {} already exists with the expected role and assignment; left unchanged.", email);
    }

    private Long id(Store store) {
        return store == null ? null : store.getId();
    }

    private Long id(Branch branch) {
        return branch == null ? null : branch.getId();
    }
}
