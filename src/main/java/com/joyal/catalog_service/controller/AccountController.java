package com.joyal.catalog_service.controller;

import com.joyal.catalog_service.dao.UserDao;
import com.joyal.catalog_service.model.User;
import com.joyal.catalog_service.service.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/users")
public class AccountController {

    private final AccountService accountService;
    private final UserDao users;
    private final PasswordEncoder encoder;

    public AccountController(AccountService accountService, UserDao users, PasswordEncoder encoder) {
        this.accountService = accountService;
        this.users = users;
        this.encoder = encoder;
    }

    public record UserResponse(UUID customerId, String customerName) {}

    @GetMapping
    public List<UserResponse> getAllUsers() {
        return accountService.getAllUsers().stream()
                .map((User u) -> new UserResponse(u.getCustomerId(), u.getCustomerName()))
                .toList();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public void register(@Valid @RequestBody RegisterRequest r) {
        String encodedPassword = encoder.encode(r.password());
        users.save(new User(r.name(), r.email(), encodedPassword));
    }
}
