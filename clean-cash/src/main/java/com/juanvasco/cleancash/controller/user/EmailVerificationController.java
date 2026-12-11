package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.user.EmailCodeRequest;
import com.juanvasco.cleancash.dto.user.ValidResponse;
import com.juanvasco.cleancash.dto.user.ValidUntilResponse;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.EmailVerificationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Email verification. Documentation in {@link EmailVerificationApi}. */
@RestController
@RequestMapping("/api/users/email/verify")
public class EmailVerificationController implements EmailVerificationApi {

    private final EmailVerificationService verification;

    public EmailVerificationController(EmailVerificationService verification) {
        this.verification = verification;
    }

    @Override
    @PostMapping
    public ValidUntilResponse send(@CurrentUser UUID userId) {
        return new ValidUntilResponse(verification.send(userId));
    }

    @Override
    @PostMapping("/validate")
    public ValidResponse validate(@CurrentUser UUID userId, @Valid @RequestBody EmailCodeRequest request) {
        return new ValidResponse(verification.validate(userId, request.value()));
    }
}
