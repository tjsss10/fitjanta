package com.fitjanta.controller;

import com.fitjanta.model.PasswordResetCode;
import com.fitjanta.model.User;
import com.fitjanta.repository.PasswordResetCodeRepository;
import com.fitjanta.repository.UserRepository;
import com.fitjanta.service.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Forgot-password flow:
 *  1. POST /api/auth/forgot {email}            -> emails a 6-digit code (valid 15 min)
 *  2. POST /api/auth/reset  {email, code, newPassword}
 *
 * The response never reveals whether an email is registered.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final int CODE_MINUTES = 15;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_CODES_PER_HOUR = 5;

    private final UserRepository userRepository;
    private final PasswordResetCodeRepository codeRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mail;
    private final boolean showCodeForLocalTesting;
    private final SecureRandom random = new SecureRandom();

    public AuthController(UserRepository userRepository, PasswordResetCodeRepository codeRepository,
                          PasswordEncoder passwordEncoder, MailService mail,
                          @Value("${app.reset.show-code:false}") boolean showCodeForLocalTesting) {
        this.userRepository = userRepository;
        this.codeRepository = codeRepository;
        this.passwordEncoder = passwordEncoder;
        this.mail = mail;
        this.showCodeForLocalTesting = showCodeForLocalTesting;
    }

    public record ForgotRequest(String email) {
    }

    public record ResetRequest(String email, String code, String newPassword) {
    }

    @PostMapping("/forgot")
    public ResponseEntity<?> forgot(@RequestBody ForgotRequest req) {
        if (req == null || req.email() == null || !req.email().trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            return error("Enter a valid email address.");
        }
        if (!mail.isConfigured() && !showCodeForLocalTesting) {
            return ResponseEntity.status(503).body(Map.of("message",
                    "Password reset by email isn't set up on this server yet. Please contact the FitJanta team."));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("message", "If an account exists for this email, a 6-digit code has been sent. Check your inbox and spam folder.");

        Optional<User> found = userRepository.findByEmailIgnoreCase(req.email().trim());
        if (found.isPresent()) {
            User user = found.get();
            long recent = codeRepository.countByUserIdAndCreatedAtAfter(user.getId(), LocalDateTime.now().minusHours(1));
            if (recent >= MAX_CODES_PER_HOUR) {
                return ResponseEntity.status(429).body(Map.of("message", "Too many requests. Please try again in an hour."));
            }

            String code = String.format("%06d", random.nextInt(1_000_000));
            PasswordResetCode reset = new PasswordResetCode();
            reset.setUserId(user.getId());
            reset.setCodeHash(passwordEncoder.encode(code));
            reset.setExpiresAt(LocalDateTime.now().plusMinutes(CODE_MINUTES));
            codeRepository.save(reset);

            boolean sent = mail.send(user.getEmail(), user.getName(), "Your FitJanta reset code: " + code,
                    mail.resetCodeEmail(user.getName(), code));
            if (!sent && showCodeForLocalTesting) {
                // Local development only (config/application.properties): show the code on screen
                result.put("devCode", code);
                System.out.println("FitJanta (local test): reset code for " + user.getEmail() + " is " + code);
            } else if (!sent) {
                // Don't tell the user "sent" when the email service failed
                codeRepository.delete(reset);
                return ResponseEntity.status(502).body(Map.of("message",
                        "We couldn't send the email right now. Please try again in a minute."));
            }
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/reset")
    public ResponseEntity<?> reset(@RequestBody ResetRequest req) {
        if (req == null || req.email() == null || req.code() == null || req.newPassword() == null) {
            return error("Fill in your email, the code and a new password.");
        }
        if (req.newPassword().length() < 6) {
            return error("New password must be at least 6 characters.");
        }

        Optional<User> found = userRepository.findByEmailIgnoreCase(req.email().trim());
        if (found.isEmpty()) return error("That code is invalid or has expired.");
        User user = found.get();

        Optional<PasswordResetCode> latest = codeRepository.findFirstByUserIdAndUsedFalseOrderByIdDesc(user.getId());
        if (latest.isEmpty() || latest.get().getExpiresAt().isBefore(LocalDateTime.now())) {
            return error("That code is invalid or has expired. Request a new one.");
        }
        PasswordResetCode reset = latest.get();
        if (reset.getAttempts() >= MAX_ATTEMPTS) {
            return error("Too many wrong attempts. Request a new code.");
        }
        if (!passwordEncoder.matches(req.code().trim(), reset.getCodeHash())) {
            reset.setAttempts(reset.getAttempts() + 1);
            codeRepository.save(reset);
            return error("Incorrect code. " + (MAX_ATTEMPTS - reset.getAttempts()) + " attempt(s) left.");
        }

        reset.setUsed(true);
        codeRepository.save(reset);
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "Password changed. You can log in now."));
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("emailReset", mail.isConfigured() || showCodeForLocalTesting);
    }

    private static ResponseEntity<Map<String, String>> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
