package com.expencetracker.App.Service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.expencetracker.model.User;
import com.expencetracker.repository.UserRepository;

@Service
public class UserServiceImpl implements UserService {
    @Autowired
    private UserRepository repo;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public void saveNewUser(User user) {
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        if (user.getCreatedAt() == null) {
            user.setCreatedAt(new java.sql.Date(System.currentTimeMillis()));
        }
        repo.save(user);
    }

    @Override
    public User findByEmail(String email) {
        return repo.findByEmail(email);
    }

    @Override
    public void updateUserProfile(User user, String name, String pfpUrl) {
        if (name != null && !name.isBlank()) {
            user.setName(name.trim());
        }
        if (pfpUrl != null) {
            user.setPfpUrl(pfpUrl.isBlank() ? null : pfpUrl.trim());
        }
        repo.save(user);
    }
}
