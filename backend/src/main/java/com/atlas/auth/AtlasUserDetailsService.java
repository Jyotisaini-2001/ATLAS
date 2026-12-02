package com.atlas.auth;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AtlasUserDetailsService implements UserDetailsService {
    private final UserAccountRepository users;

    public AtlasUserDetailsService(UserAccountRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        return users.findByEmailIgnoreCase(username.trim())
            .map(AtlasUserPrincipal::new)
            .orElseThrow(() -> new UsernameNotFoundException("Invalid email or password."));
    }
}
