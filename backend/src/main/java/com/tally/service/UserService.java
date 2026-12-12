package com.tally.service;

import com.tally.exceptions.UserException;
import com.tally.model.User;
import com.tally.payload.dto.PasswordChangeDto;
import com.tally.payload.dto.ProfileUpdateDto;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public interface UserService {

    User getUserFromJwtToken(String token) throws UserException;
    User getCurrentUser() throws UserException;
    User getUserByEmail(String email) throws UserException;
    User getUserById(Long id) throws UserException;
    User updateCurrentUserProfile(ProfileUpdateDto profile) throws UserException;
    void changeCurrentUserPassword(PasswordChangeDto passwordChange) throws UserException;
    List<User> getAllUsers();
}
