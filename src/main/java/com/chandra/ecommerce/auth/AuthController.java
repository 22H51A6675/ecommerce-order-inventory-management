package com.chandra.ecommerce.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record Credentials(@NotBlank @Email @Size(max=254) String email,
                              @NotBlank @Size(min=8,max=72) String password) {
        String normalized() { return email.toLowerCase(Locale.ROOT); }
        @AssertTrue
        public boolean isPasswordLengthValid() {
            return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
        }
    }

    private final Accounts accounts;
    private final BCryptPasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final String dummy;

    public AuthController(Accounts accounts, BCryptPasswordEncoder passwords, JwtEncoder encoder) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.encoder = encoder;
        this.dummy = passwords.encode(UUID.randomUUID().toString());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> register(@Valid @RequestBody Credentials input) {
        Account account = accounts.saveAndFlush(new Account(input.normalized(), passwords.encode(input.password())));
        return Map.of("email",account.email);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody Credentials input) {
        Account user = accounts.findByEmail(input.normalized()).orElse(null);
        if (!passwords.matches(input.password(), user == null ? dummy : user.passwordHash) || user == null)
            return ResponseEntity.status(401).body(Map.of("message","Invalid credentials"));
        Instant now = Instant.now();
        String scope = user.admin ? "admin" : "customer";
        var claims = JwtClaimsSet.builder().issuer("ecommerce").subject(user.id.toString())
            .issuedAt(now).expiresAt(now.plusSeconds(1800)).claim("scope",scope).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header,claims)).getTokenValue();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(Map.of("token",token,"role",scope,"expiresIn",1800));
    }
}
