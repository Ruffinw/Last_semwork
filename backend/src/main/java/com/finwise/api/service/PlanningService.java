package com.finwise.api.service;

import com.finwise.api.domain.*;
import com.finwise.api.domain.DomainEnums.*;
import com.finwise.api.repository.*;
import com.finwise.api.web.ApiDtos.*;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PlanningService {
    private final CategoryRepository categoryRepository;
    private final BudgetRepository budgetRepository;
    private final GoalRepository goalRepository;
    private final RecurringRuleRepository recurringRepository;
    private final TransactionRepository transactionRepository;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final SpaceAccessService accessService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<CategoryView> categories(UUID spaceId) {
        accessService.requireRead(spaceId);
        return categoryRepository.findBySpaceIdOrderByTypeAscNameAsc(spaceId).stream()
                .map(this::categoryView)
                .toList();
    }

    @Transactional
    public CategoryView createCategory(UUID spaceId, CategoryRequest request) {
        var membership = accessService.requireWrite(spaceId);
        String name = request.name().trim();
        if (categoryRepository.findBySpaceIdAndNameIgnoreCaseAndType(spaceId, name, request.type()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Категория с таким названием уже существует");
        }
        Category category = new Category();
        category.setSpace(membership.getSpace());
        category.setName(name);
        category.setType(request.type());
        category.setColor(request.color().toUpperCase());
        category.setIcon("tag");
        category.setSystem(false);
        categoryRepository.save(category);
        auditService.record(currentUserService.current(), membership.getSpace(), "CATEGORY_CREATED",
                (request.type() == TransactionType.INCOME ? "Доход: " : "Расход: ") + name);
        return categoryView(category);
    }

    @Transactional(readOnly = true)
    public List<BudgetView> budgets(UUID spaceId, LocalDate month) {
        accessService.requireRead(spaceId);
        LocalDate monthStart = (month == null ? LocalDate.now() : month).withDayOfMonth(1);
        OffsetDateTime from = monthStart.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime to = monthStart.plusMonths(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        return budgetRepository.findBySpaceIdAndMonthStartOrderByCategoryNameAsc(spaceId, monthStart).stream()
                .map(value -> budgetView(value, transactionRepository.categoryTotal(spaceId, value.getCategory().getId(), TransactionType.EXPENSE, from, to)))
                .toList();
    }

    @Transactional
    public BudgetView saveBudget(UUID spaceId, BudgetRequest request) {
        var membership = accessService.requireWrite(spaceId);
        Category category = requireCategory(spaceId, request.categoryId(), TransactionType.EXPENSE);
        LocalDate monthStart = request.monthStart().withDayOfMonth(1);
        Budget budget = budgetRepository.findBySpaceIdAndCategoryIdAndMonthStart(spaceId, category.getId(), monthStart)
                .orElseGet(Budget::new);
        budget.setSpace(membership.getSpace());
        budget.setCategory(category);
        budget.setMonthStart(monthStart);
        budget.setMonthlyLimit(request.monthlyLimit());
        budgetRepository.save(budget);
        BigDecimal spent = transactionRepository.categoryTotal(spaceId, category.getId(), TransactionType.EXPENSE,
                monthStart.atStartOfDay().atOffset(ZoneOffset.UTC), monthStart.plusMonths(1).atStartOfDay().atOffset(ZoneOffset.UTC));
        auditService.record(currentUserService.current(), membership.getSpace(), "BUDGET_CONFIGURED",
                category.getName() + ": " + request.monthlyLimit());
        return budgetView(budget, spent);
    }

    @Transactional(readOnly = true)
    public List<GoalView> goals(UUID spaceId) {
        accessService.requireRead(spaceId);
        return goalRepository.findBySpaceIdOrderByTargetDateAsc(spaceId).stream().map(this::goalView).toList();
    }

    @Transactional
    public GoalView createGoal(UUID spaceId, GoalRequest request) {
        var membership = accessService.requireWrite(spaceId);
        Goal goal = new Goal();
        goal.setSpace(membership.getSpace());
        goal.setName(request.name().trim());
        goal.setTargetAmount(request.targetAmount());
        goal.setTargetDate(request.targetDate());
        goalRepository.save(goal);
        auditService.record(currentUserService.current(), membership.getSpace(), "GOAL_CREATED", goal.getName());
        return goalView(goal);
    }

    @Transactional
    public GoalView contribute(UUID spaceId, UUID goalId, GoalContributionRequest request) {
        var membership = accessService.requireWrite(spaceId);
        Goal goal = goalRepository.findById(goalId)
                .filter(value -> value.getSpace().getId().equals(spaceId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Цель не найдена"));
        if (goal.getStatus() != GoalStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Пополнять можно только активную цель");
        }
        Account account = accountService.requireInSpace(request.accountId(), spaceId);
        Category savings = categoryRepository.findBySpaceIdAndNameIgnoreCaseAndType(spaceId, "Накопления", TransactionType.EXPENSE)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "Не найдена системная категория накоплений"));
        transactionService.applyTransaction(membership.getSpace(), account, savings, currentUserService.current(),
                TransactionType.EXPENSE, request.amount(), "Пополнение цели: " + goal.getName(), OffsetDateTime.now(), null);
        goal.setCurrentAmount(goal.getCurrentAmount().add(request.amount()));
        if (goal.getCurrentAmount().compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus(GoalStatus.ACHIEVED);
            notificationService.create(currentUserService.current(), "GOAL_ACHIEVED", "Цель достигнута",
                    "Накопительная цель «" + goal.getName() + "» выполнена");
        }
        goalRepository.save(goal);
        auditService.record(currentUserService.current(), membership.getSpace(), "GOAL_CONTRIBUTION",
                goal.getName() + ": " + request.amount());
        return goalView(goal);
    }

    @Transactional(readOnly = true)
    public List<RecurringView> recurring(UUID spaceId) {
        accessService.requireRead(spaceId);
        return recurringRepository.findBySpaceIdOrderByNextRunDateAsc(spaceId).stream().map(this::recurringView).toList();
    }

    @Transactional
    public RecurringView createRecurring(UUID spaceId, RecurringRequest request) {
        var membership = accessService.requireWrite(spaceId);
        if (request.type() == TransactionType.TRANSFER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Регулярный перевод настраивается отдельным сценарием");
        }
        Account account = accountService.requireInSpace(request.accountId(), spaceId);
        Category category = requireCategory(spaceId, request.categoryId(), request.type());
        RecurringRule rule = new RecurringRule();
        rule.setSpace(membership.getSpace());
        rule.setAccount(account);
        rule.setCategory(category);
        rule.setType(request.type());
        rule.setAmount(request.amount());
        rule.setDescription(request.description().trim());
        rule.setFrequency(request.frequency());
        rule.setNextRunDate(request.nextRunDate());
        recurringRepository.save(rule);
        auditService.record(currentUserService.current(), membership.getSpace(), "RECURRING_CREATED", rule.getDescription());
        return recurringView(rule);
    }

    @Transactional
    public RunRecurringResponse runRecurring(UUID spaceId, LocalDate through) {
        accessService.requireWrite(spaceId);
        LocalDate processThrough = through == null ? LocalDate.now() : through;
        User user = currentUserService.current();
        int created = 0;
        for (RecurringRule rule : recurringRepository.findBySpaceIdOrderByNextRunDateAsc(spaceId)) {
            while (rule.isActive() && !rule.getNextRunDate().isAfter(processThrough)) {
                try {
                    transactionService.applyTransaction(rule.getSpace(), rule.getAccount(), rule.getCategory(), user,
                            rule.getType(), rule.getAmount(), rule.getDescription(),
                            rule.getNextRunDate().atTime(9, 0).atOffset(ZoneOffset.UTC), rule);
                    created++;
                } catch (ApiException exception) {
                    notificationService.create(user, "RECURRING_FAILED", "Регулярная операция не выполнена",
                            rule.getDescription() + ": " + exception.getMessage());
                    break;
                }
                rule.setNextRunDate(nextDate(rule));
            }
            recurringRepository.save(rule);
        }
        return new RunRecurringResponse(created, processThrough);
    }

    private LocalDate nextDate(RecurringRule rule) {
        return rule.getFrequency() == Frequency.WEEKLY
                ? rule.getNextRunDate().plusWeeks(1)
                : rule.getNextRunDate().plusMonths(1);
    }

    private CategoryView categoryView(Category value) {
        return new CategoryView(value.getId(), value.getName(), value.getType(), value.getColor(),
                value.getIcon(), value.isSystem());
    }

    private Category requireCategory(UUID spaceId, UUID categoryId, TransactionType type) {
        if (categoryId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Выберите категорию");
        }
        return categoryRepository.findById(categoryId)
                .filter(value -> value.getSpace().getId().equals(spaceId) && value.getType() == type)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Подходящая категория не найдена"));
    }

    private BudgetView budgetView(Budget value, BigDecimal spent) {
        double progress = spent.divide(value.getMonthlyLimit(), 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100")).doubleValue();
        return new BudgetView(value.getId(), value.getCategory().getId(), value.getCategory().getName(),
                value.getCategory().getColor(), value.getMonthlyLimit(), spent, progress, value.getMonthStart());
    }

    private GoalView goalView(Goal value) {
        double progress = value.getCurrentAmount().divide(value.getTargetAmount(), 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100")).min(new BigDecimal("100")).doubleValue();
        return new GoalView(value.getId(), value.getName(), value.getTargetAmount(), value.getCurrentAmount(),
                progress, value.getTargetDate(), value.getStatus());
    }

    private RecurringView recurringView(RecurringRule value) {
        return new RecurringView(value.getId(), value.getAccount().getId(), value.getAccount().getName(),
                value.getCategory() == null ? null : value.getCategory().getId(),
                value.getCategory() == null ? null : value.getCategory().getName(), value.getType(), value.getAmount(),
                value.getDescription(), value.getFrequency(), value.getNextRunDate(), value.isActive());
    }
}

