package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.user.PasswordChangedResponse;
import com.juanvasco.cleancash.dto.user.PasswordResetConfirmRequest;
import com.juanvasco.cleancash.dto.user.PasswordResetRequest;
import com.juanvasco.cleancash.dto.user.UpdatePasswordRequest;
import com.juanvasco.cleancash.dto.user.ValidUntilResponse;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.PasswordService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Password recovery and change. Documentation in {@link PasswordApi}. */
@RestController
@RequestMapping("/api/users/password")
public class PasswordController implements PasswordApi {

    private static final PasswordChangedResponse CHANGED = new PasswordChangedResponse(true);

    private final PasswordService passwords;

    public PasswordController(PasswordService passwords) {
        this.passwords = passwords;
    }

    @Override
    @PostMapping("/reset")
    public ValidUntilResponse requestReset(@Valid @RequestBody PasswordResetRequest request) {
        return new ValidUntilResponse(passwords.requestReset(request.email()));
    }

    @Override
    @PutMapping("/reset/confirm")
    public PasswordChangedResponse confirmReset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        passwords.confirmReset(request);
        return CHANGED;
    }

    @Override
    @PutMapping
    public PasswordChangedResponse update(@CurrentUser UUID userId, @Valid @RequestBody UpdatePasswordRequest request) {
        passwords.update(userId, request);
        return CHANGED;
    }
}
