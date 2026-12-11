package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.dto.user.ProfileResponse;
import com.juanvasco.cleancash.dto.user.RegisterRequest;
import com.juanvasco.cleancash.entity.user.User;
import com.juanvasco.cleancash.entity.user.UserEmail;
import com.juanvasco.cleancash.exception.EmailExistsException;
import com.juanvasco.cleancash.exception.RecaptchaException;
import com.juanvasco.cleancash.exception.UserNotFoundException;
import com.juanvasco.cleancash.exception.UsernameAlreadyExistsException;
import com.juanvasco.cleancash.integration.recaptcha.RecaptchaVerifier;
import com.juanvasco.cleancash.repository.UserEmailRepository;
import com.juanvasco.cleancash.repository.UserRepository;
import com.juanvasco.cleancash.security.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Sign-up and profile. */
@Service
public class UserAccountService {

    private static final Logger log = LoggerFactory.getLogger(UserAccountService.class);

    private final UserRepository users;
    private final UserEmailRepository emails;
    private final PasswordHasher passwordHasher;
    private final RecaptchaVerifier recaptcha;
    private final EmailVerificationService emailVerification;
    private final TimeProvider time;

    public UserAccountService(UserRepository users, UserEmailRepository emails, PasswordHasher passwordHasher,
                              RecaptchaVerifier recaptcha, EmailVerificationService emailVerification,
                              TimeProvider time) {
        this.users = users;
        this.emails = emails;
        this.passwordHasher = passwordHasher;
        this.recaptcha = recaptcha;
        this.emailVerification = emailVerification;
        this.time = time;
    }

    /** Creates the account with its primary email and sends the verification code. */
    @Transactional
    public void register(RegisterRequest request) {
        InputRules.requireValidName(request.name(), "name");
        InputRules.requireValidName(request.lastName(), "name");
        InputRules.requireValidUsername(request.username());
        InputRules.requireNewPassword(request.password(), request.rePassword());

        if (recaptcha.isEnabled() && !recaptcha.verify(request.recaptchaToken())) {
            log.warn("Invalid reCAPTCHA token on sign-up");
            throw new RecaptchaException();
        }
        String email = UserEmail.normalize(request.email());
        if (emails.existsByValue(email)) {
            throw new EmailExistsException(request.email());
        }
        if (users.existsByUsername(request.username().trim())) {
            throw new UsernameAlreadyExistsException(request.username());
        }

        Instant now = time.now();
        User user = new User(request.name(), request.lastName(), request.username(),
                passwordHasher.hash(request.password()), request.birthdate(), request.genre(), now);
        users.save(user);
        emails.save(new UserEmail(user.getId(), email, true, now));
        log.info("User {} registered", user.getId());

        emailVerification.send(user.getId());
    }

    @Transactional(readOnly = true)
    public ProfileResponse profile(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId.toString()));
        boolean verified = emails.findFirstByUserIdAndPrimaryTrue(userId).map(UserEmail::isVerified).orElse(false);
        return new ProfileResponse(user.getName(), user.getLastName(), user.getUsername(), verified);
    }
}
