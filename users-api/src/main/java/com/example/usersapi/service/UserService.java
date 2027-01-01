package com.example.usersapi.service;

import com.example.usersapi.model.CreateUserRequest;
import com.example.usersapi.model.UpdateUserRequest;
import com.example.usersapi.model.User;

public interface UserService {

    User createUser(CreateUserRequest request);

    User getUserById(String userId);

    User updateUser(String userId, UpdateUserRequest request);

    void deleteUser(String userId);
}
