package com.finwise.api.service;

import com.finwise.api.domain.*;
import com.finwise.api.domain.DomainEnums.TransactionType;
import com.finwise.api.repository.*;
import com.finwise.api.web.ApiDtos.*;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransactionService {
    private final TransactionRepository repository;
    private final CategoryRepository categoryRepository;
    private final BudgetRepository budgetRepository;
    private final AccountService accountService;
    private final SpaceAccessService accessService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<TransactionView> list(UUID spaceId, String search, TransactionType type, UUID categoryId,
                                      LocalDate from, LocalDate to, String direction) {
        accessService.requireRead(spaceId);
        OffsetDateTime start = (from == null ? LocalDate.now().minusYears(5) : from).atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime end = (to == null ? LocalDate.now().plusDays(1) : to.plusDays(1)).atStartOfDay().atOffset(ZoneOffset.UTC);
        Sort sort = Sort.by("occurredAt");
        sort = "asc".equalsIgnoreCase(direction) ? sort.ascending() : sort.descending();
        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return repository.findBySpaceIdAndOccurredAtBetween(spaceId, start, end, sort).stream()
                .filter(value -> type == null || value.getType() == type)
                .filter(value -> categoryId == null || value.getCategory() != null && value.getCategory().getId().equals(categoryId))
                .filter(value -> needle.isBlank() || value.getDescription().toLowerCase(Locale.ROOT).contains(needle)
                        || value.getAccount().getName().toLowerCase(Locale.ROOT).contains(needle)
                        || value.getCategory() != null && value.getCategory().getName().toLowerCase(Locale.ROOT).contains(needle))
                .limit(300)
                .map(this::view).toList();
    }

    @Transactional
    public TransactionView create(UUID spaceId, TransactionRequest request) {
        var membership = accessService.requireWrite(spaceId);
        if (request.type() == TransactionType.TRANSFER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Для перевода используйте специальную операцию перевода");
        }
        Account account = accountService.requireInSpace(request.accountId(), spaceId);
        Category category = requireCategory(request.categoryId(), spaceId, request.type());
        User user = currentUserService.current();
        Transaction transaction = applyTransaction(membership.getSpace(), account, category, user, request.type(),
                request.amount(), request.description(), request.occurredAt(), null);
        checkBudget(spaceId, category, transaction.getOccurredAt(), user);
        auditService.record(user, membership.getSpace(), "TRANSACTION_CREATED",
                request.type() + " " + request.amount() + " " + account.getCurrency());
        return view(transaction);
    }

    @Transactional
    public TransactionView transfer(UUID spaceId, TransferRequest request) {
        var membership = accessService.requireWrite(spaceId);
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Счета отправителя и получателя должны отличаться");
        }
        Account source = accountService.requireInSpace(request.fromAccountId(), spaceId);
        Account target = accountService.requireInSpace(request.toAccountId(), spaceId);
        if (!source.getCurrency().equals(target.getCurrency())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Для прямого перевода валюты счетов должны совпадать");
        }
        requireFunds(source, request.amount());
        source.setBalance(source.getBalance().subtract(request.amount()));
        target.setBalance(target.getBalance().add(request.amount()));

        Transaction transaction = new Transaction();
        transaction.setSpace(membership.getSpace());
        transaction.setAccount(source);
        transaction.setTransferAccount(target);
        transaction.setCreatedBy(currentUserService.current());
        transaction.setType(TransactionType.TRANSFER);
        transaction.setAmount(request.amount());
        transaction.setDescription(request.description().trim());
        transaction.setOccurredAt(request.occurredAt());
        repository.save(transaction);
        auditService.record(currentUserService.current(), membership.getSpace(), "TRANSFER_CREATED",
                source.getName() + " → " + target.getName() + ": " + request.amount());
        return view(transaction);
    }

    @Transactional
    public void delete(UUID spaceId, UUID transactionId) {
        var membership = accessService.requireWrite(spaceId);
        Transaction transaction = repository.findById(transactionId)
                .filter(value -> value.getSpace().getId().equals(spaceId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Операция не найдена"));
        Account account = transaction.getAccount();
        if (transaction.getType() == TransactionType.INCOME) {
            requireFunds(account, transaction.getAmount());
            account.setBalance(account.getBalance().subtract(transaction.getAmount()));
        } else if (transaction.getType() == TransactionType.EXPENSE) {
            account.setBalance(account.getBalance().add(transaction.getAmount()));
        } else {
            account.setBalance(account.getBalance().add(transaction.getAmount()));
            Account target = transaction.getTransferAccount();
            requireFunds(target, transaction.getAmount());
            target.setBalance(target.getBalance().subtract(transaction.getAmount()));
        }
        repository.delete(transaction);
        auditService.record(currentUserService.current(), membership.getSpace(), "TRANSACTION_DELETED",
                "Удалена операция " + transactionId);
    }

    Transaction applyTransaction(FinanceSpace space, Account account, Category category, User user,
                                 TransactionType type, BigDecimal amount, String description,
                                 OffsetDateTime occurredAt, RecurringRule rule) {
        if (type == TransactionType.EXPENSE) {
            requireFunds(account, amount);
            account.setBalance(account.getBalance().subtract(amount));
        } else {
            account.setBalance(account.getBalance().add(amount));
        }
        Transaction transaction = new Transaction();
        transaction.setSpace(space);
        transaction.setAccount(account);
        transaction.setCategory(category);
        transaction.setCreatedBy(user);
        transaction.setRecurringRule(rule);
        transaction.setType(type);
        transaction.setAmount(amount);
        transaction.setDescription(description.trim());
        transaction.setOccurredAt(occurredAt);
        return repository.save(transaction);
    }

    public TransactionView view(Transaction value) {
        return new TransactionView(value.getId(), value.getType(), value.getAmount(), value.getDescription(),
                value.getOccurredAt(), value.getAccount().getId(), value.getAccount().getName(),
                value.getTransferAccount() == null ? null : value.getTransferAccount().getId(),
                value.getTransferAccount() == null ? null : value.getTransferAccount().getName(),
                value.getCategory() == null ? null : value.getCategory().getId(),
                value.getCategory() == null ? null : value.getCategory().getName(),
                value.getCategory() == null ? null : value.getCategory().getColor(), value.getCreatedBy().getDisplayName());
    }

    private Category requireCategory(UUID categoryId, UUID spaceId, TransactionType type) {
        if (categoryId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Выберите категорию операции");
        }
        Category category = categoryRepository.findById(categoryId)
                .filter(value -> value.getSpace().getId().equals(spaceId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Категория не найдена"));
        if (category.getType() != type) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Категория не соответствует типу операции");
        }
        return category;
    }

    private void requireFunds(Account account, BigDecimal amount) {
        if (account.getBalance().compareTo(amount) < 0) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "На счёте «" + account.getName() + "» недостаточно средств");
        }
    }

    private void checkBudget(UUID spaceId, Category category, OffsetDateTime occurredAt, User user) {
        LocalDate month = occurredAt.toLocalDate().withDayOfMonth(1);
        budgetRepository.findBySpaceIdAndCategoryIdAndMonthStart(spaceId, category.getId(), month).ifPresent(budget -> {
            BigDecimal spent = repository.categoryTotal(spaceId, category.getId(), TransactionType.EXPENSE,
                    month.atStartOfDay().atOffset(ZoneOffset.UTC), month.plusMonths(1).atStartOfDay().atOffset(ZoneOffset.UTC));
            BigDecimal ratio = spent.divide(budget.getMonthlyLimit(), 4, java.math.RoundingMode.HALF_UP);
            if (ratio.compareTo(new BigDecimal("0.8")) >= 0) {
                String level = ratio.compareTo(BigDecimal.ONE) >= 0 ? "BUDGET_EXCEEDED" : "BUDGET_WARNING";
                notificationService.create(user, level,
                        ratio.compareTo(BigDecimal.ONE) >= 0 ? "Лимит превышен" : "Лимит почти исчерпан",
                        "Категория «" + category.getName() + "»: использовано " + ratio.multiply(new BigDecimal("100")).setScale(0) + "% бюджета");
            }
        });
    }
}

