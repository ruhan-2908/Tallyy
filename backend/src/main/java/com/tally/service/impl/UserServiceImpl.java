package com.tally.service.impl;

import com.tally.configuration.JWTProvider;
import com.tally.domain.UserRole;
import com.tally.exceptions.UserException;
import com.tally.model.User;
import com.tally.payload.dto.PasswordChangeDto;
import com.tally.payload.dto.ProfileUpdateDto;
import com.tally.repository.UserRepository;
import com.tally.service.StoreAccess;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;


@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    @Autowired
    private final UserRepository userRepository;
    private final JWTProvider jwtProvider;
    private final PasswordEncoder passwordEncoder;

    @Override
    public User getUserFromJwtToken(String token) throws UserException {
        String email = jwtProvider.getEmailFromToken(token);
        User user = userRepository.findByEmail(email);
        if(user == null)
        {
            throw new UserException("User not found!");
        }
        return user;
    }

    @Override
    public User getCurrentUser() throws UserException {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email);
        if(user == null)
        {
            throw new UserException("User not found!");
        }
        return user;
    }

    @Override
    public User getUserByEmail(String email) throws UserException {
        User user = userRepository.findByEmail(email);
        if(user == null)
        {
            throw new UserException("User not found!");
        }
        return user;
    }

    @Override
    public User getUserById(Long id) throws UserException{
        User user = userRepository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")
        );
        User actor = getCurrentUser();
        boolean canManageStore = StoreAccess.canManageStore(actor, getUserStore(user));
        boolean canManageBranch = user.getBranch() != null
                && StoreAccess.canManageBranch(actor, user.getBranch());
        if (!java.util.Objects.equals(actor.getId(), user.getId())
                && actor.getRole() != UserRole.ROLE_ADMIN
                && !canManageStore
                && !canManageBranch) {
            throw new AccessDeniedException("You do not have access to this user's details.");
        }
        return user;
    }

    private com.tally.model.Store getUserStore(User user) {
        if (user.getStore() != null) return user.getStore();
        return user.getBranch() == null ? null : user.getBranch().getStore();
    }

    @Override
    @Transactional
    public User updateCurrentUserProfile(ProfileUpdateDto profile) throws UserException {
        User user = getCurrentUser();
        if (profile.getFullName() == null || profile.getFullName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name is required.");
        }
        user.setFullName(profile.getFullName().trim());
        user.setPhone(profile.getPhone() == null || profile.getPhone().isBlank()
                ? null
                : profile.getPhone().trim());
        user.setUpdatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    @Override
    @Transactional
    public void changeCurrentUserPassword(PasswordChangeDto passwordChange) throws UserException {
        User user = getCurrentUser();
        if (!passwordEncoder.matches(passwordChange.getCurrentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (passwordEncoder.matches(passwordChange.getNewPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a password different from the current one.");
        }
        user.setPassword(passwordEncoder.encode(passwordChange.getNewPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    @Override
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }
}
