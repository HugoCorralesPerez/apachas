package com.hugocorrales.apachas.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registro y usuario actual. El login y el logout los atiende Spring Security (ver SecurityConfig). */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    public record RegisterRequest(
            @NotBlank(message = "Escribe tu correo.") @Email(message = "El correo no es válido.")
            @Size(max = 254, message = "El correo es demasiado largo.") String email,
            @NotNull(message = "Escribe una contraseña.")
            @Size(min = 8, message = "La contraseña debe tener al menos 8 caracteres.") String password,
            @NotBlank(message = "Escribe tu nombre.")
            @Size(max = 50, message = "El nombre admite 50 caracteres como máximo.") String displayName) {
    }

    public record UserResponse(Long id, String email, String displayName) {
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserResponse register(@Valid @RequestBody RegisterRequest request) {
        AppUser user = userService.register(request.email(), request.password(), request.displayName());
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName());
    }

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal CurrentUser user) {
        return new UserResponse(user.id(), user.email(), user.displayName());
    }

    /** Leer el token obliga a Spring a enviar la cookie XSRF-TOKEN antes de la primera petición POST. */
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) {
        token.getToken();
    }
}
