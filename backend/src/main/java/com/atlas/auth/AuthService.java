package com.atlas.auth;

import static com.atlas.auth.AuthDtos.*;
import com.atlas.organization.Organization;
import com.atlas.organization.OrganizationRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserAccountRepository users;
    private final OrganizationRepository organizations;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final String organizationName;

    public AuthService(UserAccountRepository users, OrganizationRepository organizations,
            PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            @Value("${atlas.organization-name}") String organizationName) {
        this.users = users;
        this.organizations = organizations;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.organizationName = organizationName;
    }

    public UserView login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        try {
            var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizeEmail(request.email()), request.password()));
            return establishSession(authentication, httpRequest, httpResponse);
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
    }

    @Transactional
    public UserView register(RegisterRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        Organization organization = organizations.findByName(organizationName)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Workspace is not ready yet. Start the app with ATLAS_ORGANIZATION_NAME configured."));
        users.saveAndFlush(new UserAccount(organization, email, request.displayName().trim(),
            passwordEncoder.encode(request.password()), UserRole.MEMBER));
        var authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(email, request.password()));
        return establishSession(authentication, httpRequest, httpResponse);
    }

    private UserView establishSession(org.springframework.security.core.Authentication authentication,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        return UserView.from((AtlasUserPrincipal) authentication.getPrincipal());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
