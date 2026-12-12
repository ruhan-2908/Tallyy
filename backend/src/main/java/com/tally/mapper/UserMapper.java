package com.tally.mapper;

import com.tally.model.User;
import com.tally.payload.dto.UserDto;

public class UserMapper {
    public static UserDto toDTO(User savedUser) {
        if (savedUser == null) return null;
        UserDto userDto = new UserDto();
        userDto.setId(savedUser.getId());
        userDto.setFullName(savedUser.getFullName());
        userDto.setEmail(savedUser.getEmail());
        userDto.setPhone(savedUser.getPhone());
        userDto.setRole(savedUser.getRole());
        userDto.setActive(savedUser.getActive() == null || savedUser.getActive());
        userDto.setCreatedAt(savedUser.getCreatedAt());
        userDto.setUpdatedAt(savedUser.getUpdatedAt());
        userDto.setLastLogin(savedUser.getLastLogin());
        userDto.setBranchId(savedUser.getBranch()!=null ? savedUser.getBranch().getId():null);
        userDto.setStoreId(savedUser.getStore()!=null ? savedUser.getStore().getId():null);
        return userDto;
    }
    public static User toEntity(UserDto userDto)
    {
        User createdUser = new User();
        createdUser.setEmail(userDto.getEmail());
        createdUser.setRole(userDto.getRole());
        createdUser.setFullName(userDto.getFullName());
        createdUser.setCreatedAt(userDto.getCreatedAt());
        createdUser.setUpdatedAt(userDto.getUpdatedAt());
        createdUser.setLastLogin(userDto.getLastLogin());
        createdUser.setPassword(userDto.getPassword());
        createdUser.setPhone(userDto.getPhone());
        return createdUser;
    }
}
