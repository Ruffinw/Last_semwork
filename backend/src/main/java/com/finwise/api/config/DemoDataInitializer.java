package com.finwise.api.config;

import com.finwise.api.domain.*;
import com.finwise.api.domain.DomainEnums.*;
import com.finwise.api.repository.*;
import com.finwise.api.service.SpaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.LinkedHashSet;
import java.util.List;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true", matchIfMissing = true)
public class DemoDataInitializer implements ApplicationRunner {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final GoalRepository goalRepository;
    private final RecurringRuleRepository recurringRepository;
    private final NotificationRepository notificationRepository;
    private final SpaceService spaceService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedAdmin();
        if (userRepository.existsByEmailIgnoreCase("demo@finwise.local")) return;

        User demo = user("demo@finwise.local", "Владислав", "Demo123!", "ROLE_OWNER");
        FinanceSpace space = spaceService.createOwned(demo, "Мой финансовый контур", "BYN");
        Account everyday = account(space, "Основной счёт", AccountType.BANK, "4860.40");
        Account savings = account(space, "Резерв", AccountType.SAVINGS, "8200.00");
        Account cash = account(space, "Наличные", AccountType.CASH, "230.00");

        Category salary = category(space, "Зарплата", TransactionType.INCOME);
        Category extra = category(space, "Дополнительный доход", TransactionType.INCOME);
        Category groceries = category(space, "Продукты", TransactionType.EXPENSE);
        Category home = category(space, "Дом", TransactionType.EXPENSE);
        Category transport = category(space, "Транспорт", TransactionType.EXPENSE);
        Category education = category(space, "Образование", TransactionType.EXPENSE);
        Category leisure = category(space, "Отдых", TransactionType.EXPENSE);
        Category health = category(space, "Здоровье", TransactionType.EXPENSE);

        LocalDate today = LocalDate.now();
        LocalDate currentMonth = today.withDayOfMonth(1);
        for (int offset = 5; offset >= 0; offset--) {
            LocalDate month = currentMonth.minusMonths(offset);
            tx(space, everyday, salary, demo, TransactionType.INCOME, "4500.00", "Заработная плата", seedDate(month, 4, currentMonth, today));
            if (offset % 2 == 0) tx(space, everyday, extra, demo, TransactionType.INCOME, "620.00", "Проектная работа", seedDate(month, 11, currentMonth, today));
            tx(space, everyday, home, demo, TransactionType.EXPENSE, "1150.00", "Аренда и коммунальные", seedDate(month, 6, currentMonth, today));
            tx(space, everyday, groceries, demo, TransactionType.EXPENSE, "318.40", "Продукты на неделю", seedDate(month, 8, currentMonth, today));
            tx(space, everyday, groceries, demo, TransactionType.EXPENSE, offset == 0 ? "972.00" : "286.70", offset == 0 ? "Большая закупка для праздника" : "Супермаркет", seedDate(month, 17, currentMonth, today));
            tx(space, cash, transport, demo, TransactionType.EXPENSE, "146.00", "Проезд и такси", seedDate(month, 19, currentMonth, today));
            tx(space, everyday, leisure, demo, TransactionType.EXPENSE, "210.00", "Выходные", seedDate(month, 22, currentMonth, today));
        }
        tx(space, everyday, education, demo, TransactionType.EXPENSE, "380.00", "Профессиональный курс", LocalDate.now().minusDays(9));
        tx(space, everyday, health, demo, TransactionType.EXPENSE, "126.50", "Аптека", LocalDate.now().minusDays(3));

        budget(space, groceries, "900.00", currentMonth);
        budget(space, home, "1300.00", currentMonth);
        budget(space, transport, "350.00", currentMonth);
        budget(space, leisure, "500.00", currentMonth);

        Goal goal = new Goal();
        goal.setSpace(space);
        goal.setName("Поездка в Исландию");
        goal.setTargetAmount(new BigDecimal("12000.00"));
        goal.setCurrentAmount(new BigDecimal("4800.00"));
        goal.setTargetDate(LocalDate.now().plusMonths(8));
        goalRepository.save(goal);

        recurring(space, everyday, salary, TransactionType.INCOME, "4500.00", "Заработная плата", Frequency.MONTHLY, currentMonth.plusMonths(1).plusDays(4));
        recurring(space, everyday, home, TransactionType.EXPENSE, "1150.00", "Аренда и коммунальные", Frequency.MONTHLY, currentMonth.plusMonths(1).plusDays(6));

        Notification notification = new Notification();
        notification.setUser(demo);
        notification.setType("WELCOME");
        notification.setTitle("Финансовый контур готов");
        notification.setBody("Добавьте свежие операции или запустите прогноз на 60 дней.");
        notificationRepository.save(notification);
    }

    private void seedAdmin() {
        if (!userRepository.existsByEmailIgnoreCase("admin@finwise.local")) {
            user("admin@finwise.local", "Администратор", "Admin123!", "ROLE_ADMIN");
        }
    }

    private User user(String email, String name, String password, String roleCode) {
        User user = new User();
        user.setEmail(email);
        user.setDisplayName(name);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRoles(new LinkedHashSet<>());
        user.getRoles().add(roleRepository.findByCode(roleCode).orElseThrow());
        return userRepository.save(user);
    }

    private Account account(FinanceSpace space, String name, AccountType type, String balance) {
        Account account = new Account();
        account.setSpace(space);
        account.setName(name);
        account.setType(type);
        account.setCurrency(space.getCurrency());
        account.setInitialBalance(new BigDecimal(balance));
        account.setBalance(new BigDecimal(balance));
        return accountRepository.save(account);
    }

    private Category category(FinanceSpace space, String name, TransactionType type) {
        return categoryRepository.findBySpaceIdAndNameIgnoreCaseAndType(space.getId(), name, type).orElseThrow();
    }

    private void tx(FinanceSpace space, Account account, Category category, User user, TransactionType type,
                    String amount, String description, LocalDate date) {
        Transaction transaction = new Transaction();
        transaction.setSpace(space);
        transaction.setAccount(account);
        transaction.setCategory(category);
        transaction.setCreatedBy(user);
        transaction.setType(type);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDescription(description);
        transaction.setOccurredAt(date.atTime(12, 0).atOffset(ZoneOffset.UTC));
        transactionRepository.save(transaction);
    }

    private LocalDate seedDate(LocalDate month, int dayOffset, LocalDate currentMonth, LocalDate today) {
        if (!month.equals(currentMonth)) return month.plusDays(dayOffset);
        int latestCompletedOffset = Math.max(0, today.getDayOfMonth() - 1);
        return currentMonth.plusDays(Math.min(dayOffset, latestCompletedOffset));
    }

    private void budget(FinanceSpace space, Category category, String limit, LocalDate month) {
        Budget budget = new Budget();
        budget.setSpace(space);
        budget.setCategory(category);
        budget.setMonthStart(month.withDayOfMonth(1));
        budget.setMonthlyLimit(new BigDecimal(limit));
        budgetRepository.save(budget);
    }

    private void recurring(FinanceSpace space, Account account, Category category, TransactionType type,
                           String amount, String description, Frequency frequency, LocalDate nextDate) {
        RecurringRule rule = new RecurringRule();
        rule.setSpace(space);
        rule.setAccount(account);
        rule.setCategory(category);
        rule.setType(type);
        rule.setAmount(new BigDecimal(amount));
        rule.setDescription(description);
        rule.setFrequency(frequency);
        rule.setNextRunDate(nextDate);
        recurringRepository.save(rule);
    }
}

