package com.riyaz.ecom.userauthservice.controllers;

import com.riyaz.ecom.userauthservice.dtos.UserDto;
import com.riyaz.ecom.userauthservice.dtos.SignupRequestDto;
import com.riyaz.ecom.userauthservice.models.User;
import com.riyaz.ecom.userauthservice.models.UserDtoMapper;
import com.riyaz.ecom.userauthservice.services.AuthService;
import com.riyaz.ecom.userauthservice.services.IUserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/users")
public class UserController {
    private final IUserService userService;
    private final UserDtoMapper userDtoMapper;
    private final AuthService authService;

    public UserController(IUserService userService, UserDtoMapper userDtoMapper, AuthService authService) {
        this.userService = userService;
        this.userDtoMapper = userDtoMapper;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<UserDto>> getAllUsers() {
        List<User> users = userService.getAllUsers();
        return ResponseEntity.ok(users.stream().map(userDtoMapper::toDto).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDto> getUserById(@PathVariable Long id) {
        try {
            User user = userService.getUserById(id);
            UserDto userDto = userDtoMapper.toDto(user);
            return ResponseEntity.ok(userDto);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping
    public ResponseEntity<UserDto> createUser(@RequestBody SignupRequestDto signupRequestDto) {
        User user = authService.signup(signupRequestDto.getName(), signupRequestDto.getEmail(),
                signupRequestDto.getPhoneNumber(), signupRequestDto.getPassword());
        return ResponseEntity.status(HttpStatus.CREATED).body(userDtoMapper.toDto(user));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<UserDto> replaceUser(@PathVariable Long userId, @RequestBody UserDto userDto) {
        User existingUser = userService.getUserById(userId);
        User user = userDtoMapper.toEntity(userDto);
        user.setId(userId);
        user.setPassword(existingUser.getPassword());
        user.setPhoneNumber(existingUser.getPhoneNumber());
        user.setStatus(existingUser.getStatus());
//        user.setCreationDate(existingUser.getCreationDate());
        user.setModificationDate(new Date());
        user = userService.replaceUser(userId, user);
        return ResponseEntity.ok(userDtoMapper.toDto(user));
    }

    @PatchMapping("/{userId}")
    public ResponseEntity<UserDto> updateUser(@PathVariable Long userId, @RequestBody UserDto userDto) {
        User user = userService.getUserById(userId);
        if (userDto.getName() != null) {
            user.setName(userDto.getName());
        }
        if (userDto.getEmail() != null) {
            user.setEmail(userDto.getEmail());
        }
        if (userDto.getPhoneNumber() != null) {
            user.setPhoneNumber(userDto.getPhoneNumber());
        }
        if (userDto.getRole() != null) {
            user.setRole(userDtoMapper.toEntity(userDto).getRole());
        }
        user = userService.updateUser(userId, user);
        return ResponseEntity.ok(userDtoMapper.toDto(user));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long userId) {
        userService.deleteUser(userId);
        return ResponseEntity.noContent().build();
    }

}
