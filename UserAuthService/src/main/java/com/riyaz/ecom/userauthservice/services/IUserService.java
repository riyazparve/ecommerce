package com.riyaz.ecom.userauthservice.services;

import com.riyaz.ecom.userauthservice.models.User;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface IUserService {
    List<User> getAllUsers();
    User getUserById(Long id);
    User createUser(User user);
    User updateUser(Long userId, User user);
    User replaceUser(Long userId, User user);
    void deleteUser(Long id);
};