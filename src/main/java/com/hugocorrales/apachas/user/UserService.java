package com.hugocorrales.apachas.user;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.hugocorrales.apachas.common.ApiException;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements UserDetailsService {

    /** BCrypt solo tiene en cuenta los primeros 72 bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AppUser register(String email, String password, String displayName) {
        String normalized = normalize(email);
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw ApiException.badRequest("La contraseña es demasiado larga.");
        }
        if (users.existsByEmail(normalized)) {
            throw ApiException.conflict("Ya hay una cuenta con ese correo.");
        }
        return users.save(new AppUser(normalized, passwordEncoder.encode(password), displayName.strip()));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(normalize(email))
                .map(CurrentUser::from)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
