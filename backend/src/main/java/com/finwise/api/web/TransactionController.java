package com.finwise.api.web;

import com.finwise.api.domain.DomainEnums.TransactionType;
import com.finwise.api.service.TransactionService;
import com.finwise.api.web.ApiDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/spaces/{spaceId}/transactions")
@RequiredArgsConstructor
public class TransactionController {
    private final TransactionService service;

    @GetMapping
    List<TransactionView> list(@PathVariable UUID spaceId,
                               @RequestParam(required = false) String search,
                               @RequestParam(required = false) TransactionType type,
                               @RequestParam(required = false) UUID categoryId,
                               @RequestParam(required = false) LocalDate from,
                               @RequestParam(required = false) LocalDate to,
                               @RequestParam(defaultValue = "desc") String direction) {
        return service.list(spaceId, search, type, categoryId, from, to, direction);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TransactionView create(@PathVariable UUID spaceId, @Valid @RequestBody TransactionRequest request) {
        return service.create(spaceId, request);
    }

    @PostMapping("/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    TransactionView transfer(@PathVariable UUID spaceId, @Valid @RequestBody TransferRequest request) {
        return service.transfer(spaceId, request);
    }

    @DeleteMapping("/{transactionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID spaceId, @PathVariable UUID transactionId) {
        service.delete(spaceId, transactionId);
    }
}

