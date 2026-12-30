package com.hugocorrales.apachas.user;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** Lo mínimo del usuario que se guarda en la sesión. */
public record CurrentUser(Long id, String email, String displayName, String passwordHash) implements UserDetails {

    static CurrentUser from(AppUser user) {
        return new CurrentUser(user.getId(), user.getEmail(), user.getDisplayName(), user.getPasswordHash());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String toString() {
        return "CurrentUser[id=" + id + "]";
    }
}
