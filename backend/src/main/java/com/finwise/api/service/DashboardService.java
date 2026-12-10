package com.finwise.api.service;

import com.finwise.api.domain.DomainEnums.TransactionType;
import com.finwise.api.repository.AccountRepository;
import com.finwise.api.repository.TransactionRepository;
import com.finwise.api.web.ApiDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DashboardService {
    private final SpaceAccessService accessService;
    private final CurrentUserService currentUserService;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final PlanningService planningService;
    private final AnalyticsService analyticsService;
    private final NotificationService notificationService;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    @Transactional(readOnly = true)
    public DashboardView dashboard(UUID spaceId) {
        accessService.requireRead(spaceId);
        LocalDate month = LocalDate.now().withDayOfMonth(1);
        OffsetDateTime from = month.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime to = month.plusMonths(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        BigDecimal income = transactionRepository.sumByType(spaceId, TransactionType.INCOME, from, to);
        BigDecimal expense = transactionRepository.sumByType(spaceId, TransactionType.EXPENSE, from, to);
        BigDecimal net = income.subtract(expense);
        double savingsRate = income.signum() == 0 ? 0 : net.divide(income, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).doubleValue();
        var analytics = analyticsService.overview(spaceId, 6);
        return new DashboardView(accountRepository.totalBalance(spaceId), income, expense, net, savingsRate,
                accountService.list(spaceId),
                transactionService.list(spaceId, null, null, null, LocalDate.now().minusDays(45), null, "desc").stream().limit(7).toList(),
                planningService.budgets(spaceId, LocalDate.now()), planningService.goals(spaceId),
                notificationService.unread(currentUserService.current().getEmail()), analytics.insights());
    }
}

