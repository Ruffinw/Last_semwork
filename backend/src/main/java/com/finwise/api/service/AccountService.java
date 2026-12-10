package com.finwise.api.service;

import com.finwise.api.domain.Account;
import com.finwise.api.repository.AccountRepository;
import com.finwise.api.web.ApiDtos.*;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final AccountRepository repository;
    private final SpaceAccessService accessService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<AccountView> list(UUID spaceId) {
        accessService.requireRead(spaceId);
        return repository.findBySpaceIdAndArchivedFalseOrderByCreatedAtAsc(spaceId).stream().map(this::view).toList();
    }

    @Transactional
    public AccountView create(UUID spaceId, AccountRequest request) {
        var membership = accessService.requireWrite(spaceId);
        Account account = new Account();
        account.setSpace(membership.getSpace());
        account.setName(request.name().trim());
        account.setType(request.type());
        account.setCurrency(request.currency());
        account.setInitialBalance(request.initialBalance());
        account.setBalance(request.initialBalance());
        repository.save(account);
        auditService.record(currentUserService.current(), membership.getSpace(), "ACCOUNT_CREATED",
                "Создан счёт «" + account.getName() + "»");
        return view(account);
    }

    @Transactional
    public AccountView archive(UUID spaceId, UUID accountId) {
        accessService.requireWrite(spaceId);
        Account account = requireInSpace(accountId, spaceId);
        account.setArchived(true);
        return view(repository.save(account));
    }

    public Account requireInSpace(UUID accountId, UUID spaceId) {
        Account account = repository.findById(accountId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Счёт не найден"));
        if (!account.getSpace().getId().equals(spaceId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Счёт не найден");
        }
        if (account.isArchived()) {
            throw new ApiException(HttpStatus.CONFLICT, "Счёт находится в архиве");
        }
        return account;
    }

    public AccountView view(Account account) {
        return new AccountView(account.getId(), account.getName(), account.getType(), account.getCurrency(),
                account.getBalance(), account.getInitialBalance(), account.isArchived(), account.getCreatedAt());
    }
}

