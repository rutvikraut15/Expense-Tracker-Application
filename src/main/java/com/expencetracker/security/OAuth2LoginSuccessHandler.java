
package com.expencetracker.security;

import com.expencetracker.model.User;
import com.expencetracker.repository.UserRepository;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.sql.Date;
import java.util.Map;

@Component
public class OAuth2LoginSuccessHandler
        implements AuthenticationSuccessHandler {

    private final UserRepository userRepository;

    public OAuth2LoginSuccessHandler(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

        OAuth2User oauthUser =
                (OAuth2User) authentication.getPrincipal();

        String email;
        String name;
        String picture = null;

        if (oauthUser instanceof OidcUser oidcUser) {
            email = oidcUser.getEmail();
            name = oidcUser.getFullName();
            picture = oidcUser.getPicture();
        } else {
            Map<String, Object> attributes = oauthUser.getAttributes();

            email = (String) attributes.get("email");
            name = (String) attributes.get("name");
            picture = (String) attributes.get("picture");
        }

        if (email == null || email.isBlank()) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Email was not provided by the identity provider."
            );
            return;
        }

        User user = userRepository.findByEmail(email);

        if (user == null) {
            user = User.builder()
                    .name(name != null ? name : email)
                    .email(email)
                    .password(null)
                    .pfpUrl(picture)
                    .createdAt(new Date(System.currentTimeMillis()))
                    .build();

            userRepository.save(user);
        } else if (picture != null && !picture.isBlank()) {
            user.setPfpUrl(picture);
            userRepository.save(user);
        }

        response.sendRedirect("/home");
    }
}
