package com.expencetracker.App.Service;

import org.springframework.stereotype.Service;

import com.expencetracker.model.User;

@Service
public interface UserService {
    void saveNewUser(User user);
    User findByEmail(String email);
    void updateUserProfile(User user, String name, String pfpUrl);
}
