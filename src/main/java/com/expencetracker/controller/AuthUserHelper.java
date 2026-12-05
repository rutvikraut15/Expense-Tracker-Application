package com.expencetracker.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

import com.expencetracker.App.Service.UserService;
import com.expencetracker.model.User;

@Component
public class AuthUserHelper {

    private final UserService userService;

    public AuthUserHelper(UserService userService) {
        this.userService = userService;
    }

    public String getLoggedInEmail(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof OidcUser oidcUser) {
            return oidcUser.getEmail();
        }
        if (principal instanceof OAuth2User oauthUser) {
            return oauthUser.getAttribute("email");
        }
        return authentication.getName();
    }

    public User getLoggedInUser(Authentication authentication) {
        String email = getLoggedInEmail(authentication);
        if (email == null || email.isBlank()) {
            return null;
        }
        return userService.findByEmail(email);
    }
}
