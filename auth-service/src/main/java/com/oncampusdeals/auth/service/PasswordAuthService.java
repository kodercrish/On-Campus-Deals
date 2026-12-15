package com.oncampusdeals.auth.service;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oncampusdeals.auth.common.ApiException;
import com.oncampusdeals.auth.dto.SignedIn;
import com.oncampusdeals.auth.dto.UserResponse;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.provider.AuthProviderFactory;
import com.oncampusdeals.auth.provider.PasswordAuthProvider;
import com.oncampusdeals.auth.repository.UserRepository;
import com.oncampusdeals.auth.security.JwtUtil;

/** Creating an account with a password, and signing in with it. Gives back the same JWT as any other sign-in. */
@Service
public class PasswordAuthService {

    public static final int MIN_PASSWORD = 8;
    public static final int MAX_PASSWORD = 72;     // BCrypt ignores anything after 72 bytes
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserRepository users;
    private final JwtUtil jwtUtil;
    private final Clock clock;
    private final boolean enabled;
    private final List<String> allowedDomains;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public PasswordAuthService(UserRepository users, JwtUtil jwtUtil, Clock clock, AuthProviderFactory providers,
            @Value("${auth.password.allowed-domains:}") String allowedDomains) {
        this.users = users;
        this.jwtUtil = jwtUtil;
        this.clock = clock;
        this.enabled = PasswordAuthProvider.NAME.equals(providers.active().name());
        this.allowedDomains = Arrays.stream(allowedDomains.split(","))
                .map(d -> d.trim().toLowerCase(Locale.ROOT))
                .filter(d -> !d.isEmpty())
                .toList();
    }

    @Transactional
    public SignedIn register(String name, String email, String password) {
        requireEnabled();
        String cleanName = name == null ? "" : name.trim();
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (cleanName.isEmpty() || cleanName.length() > 100) {
            throw invalid("NAME_INVALID", "Enter your name (up to 100 characters).");
        }
        if (cleanEmail.length() > 320 || !EMAIL.matcher(cleanEmail).matches()) {
            throw invalid("EMAIL_INVALID", "Enter a valid email address.");
        }
        if (!allowedDomains.isEmpty() && allowedDomains.stream().noneMatch(d -> cleanEmail.endsWith("@" + d))) {
            throw invalid("EMAIL_NOT_ALLOWED", "Use your campus email (" + String.join(", ", allowedDomains) + ").");
        }
        if (password == null || password.length() < MIN_PASSWORD || password.length() > MAX_PASSWORD) {
            throw invalid("PASSWORD_INVALID", "Use a password of " + MIN_PASSWORD + " to " + MAX_PASSWORD + " characters.");
        }
        if (users.findByEmail(cleanEmail).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "There is already an account with this email. Sign in instead.");
        }
        User user = new User(cleanName, cleanEmail, clock.instant());
        user.setPasswordHash(encoder.encode(password));
        users.save(user);
        return new SignedIn(UserResponse.from(user), jwtUtil.issueToken(user));
    }

    @Transactional
    public SignedIn signIn(String email, String password) {
        requireEnabled();
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(cleanEmail).orElse(null);
        // The same answer whether the email or the password was wrong, so nobody can probe for accounts.
        if (user == null || user.getPasswordHash() == null || password == null
                || !encoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Wrong email or password.");
        }
        user.recordLogin(clock.instant());
        return new SignedIn(UserResponse.from(user), jwtUtil.issueToken(user));
    }

    private void requireEnabled() {
        if (!enabled) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_ENABLED", "Password sign-in is not enabled");
        }
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
