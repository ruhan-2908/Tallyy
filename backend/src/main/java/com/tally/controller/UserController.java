package com.tally.controller;


import com.tally.exceptions.UserException;
import com.tally.mapper.UserMapper;
import com.tally.model.User;
import com.tally.payload.dto.UserDto;
import com.tally.payload.dto.PasswordChangeDto;
import com.tally.payload.dto.ProfileUpdateDto;
import com.tally.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;


    @GetMapping("/profile")
    public ResponseEntity<UserDto> getUserFromJwtToken(
            @RequestHeader("Authorization") String jwt
    ) throws UserException {
        User user = userService.getUserFromJwtToken(jwt);
        return ResponseEntity.ok(UserMapper.toDTO(user));
    }

    @PatchMapping("/profile")
    public ResponseEntity<UserDto> updateProfile(@Valid @RequestBody ProfileUpdateDto profile)
            throws UserException {
        return ResponseEntity.ok(UserMapper.toDTO(userService.updateCurrentUserProfile(profile)));
    }

    @PatchMapping("/profile/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeDto passwordChange)
            throws UserException {
        userService.changeCurrentUserPassword(passwordChange);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDto> getUserById(
            @RequestHeader("Authorization") String jwt,
            @PathVariable Long id
    ) throws UserException {
        User user = userService.getUserById(id);
        return ResponseEntity.ok(UserMapper.toDTO(user));
    }
}
