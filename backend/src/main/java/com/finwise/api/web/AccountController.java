package com.finwise.api.web;

import com.finwise.api.service.AccountService;
import com.finwise.api.web.ApiDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/spaces/{spaceId}/accounts")
@RequiredArgsConstructor
public class AccountController {
    private final AccountService service;

    @GetMapping
    List<AccountView> list(@PathVariable UUID spaceId) { return service.list(spaceId); }

    @PostMapping
    AccountView create(@PathVariable UUID spaceId, @Valid @RequestBody AccountRequest request) {
        return service.create(spaceId, request);
    }

    @PatchMapping("/{accountId}/archive")
    AccountView archive(@PathVariable UUID spaceId, @PathVariable UUID accountId) {
        return service.archive(spaceId, accountId);
    }
}

