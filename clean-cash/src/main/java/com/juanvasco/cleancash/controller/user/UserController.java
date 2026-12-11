package com.juanvasco.cleancash.controller.user;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.user.ProfileResponse;
import com.juanvasco.cleancash.dto.user.RegisterRequest;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.UserAccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Sign-up and profile. Documentation in {@link UserApi}. */
@RestController
@RequestMapping("/api/users")
public class UserController implements UserApi {

    private final UserAccountService accounts;

    public UserController(UserAccountService accounts) {
        this.accounts = accounts;
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse register(@Valid @RequestBody RegisterRequest request) {
        accounts.register(request);
        return SuccessResponse.OK;
    }

    @Override
    @GetMapping
    public ProfileResponse profile(@CurrentUser UUID userId) {
        return accounts.profile(userId);
    }
}
