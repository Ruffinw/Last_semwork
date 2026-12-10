package com.finwise.api.service;

import com.finwise.api.domain.*;
import com.finwise.api.domain.DomainEnums.*;
import com.finwise.api.repository.*;
import com.finwise.api.web.ApiDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final RecurringRuleRepository recurringRepository;
    private final ForecastSnapshotRepository forecastRepository;
    private final SpaceAccessService accessService;
    private final PlanningService planningService;
    private final CashFlowForecastModel forecastModel;

    @Transactional(readOnly = true)
    public AnalyticsView overview(UUID spaceId, int months) {
        FinanceSpace space = accessService.requireRead(spaceId).getSpace();
        int safeMonths = Math.max(1, Math.min(months, 12));
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
        OffsetDateTime from = currentMonth.minusMonths(safeMonths - 1L).atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime to = currentMonth.plusMonths(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        BigDecimal expenses = transactionRepository.sumByType(spaceId, TransactionType.EXPENSE, from, to);
        List<CategorySpendView> categories = categorySpending(spaceId, from, to, expenses);
        List<MonthlyPointView> flow = monthlyFlow(spaceId, safeMonths);
        List<AnomalyView> anomalies = anomalies(spaceId);
        List<InsightView> insights = insights(spaceId, categories, flow, space.getCurrency());
        return new AnalyticsView(categories, flow, anomalies, insights);
    }

    @Transactional
    public ForecastView forecast(UUID spaceId, int horizonDays) {
        FinanceSpace space = accessService.requireRead(spaceId).getSpace();
        int horizon = Math.max(14, Math.min(horizonDays, 180));
        BigDecimal starting = accountRepository.totalBalance(spaceId);
        LocalDate today = LocalDate.now();
        LocalDate historyStart = today.minusDays(119);
        List<RecurringRule> recurring = recurringRepository.findBySpaceIdOrderByNextRunDateAsc(spaceId).stream()
                .filter(RecurringRule::isActive).toList();
        List<Transaction> history = transactionRepository
                .analyticalHistory(spaceId, historyStart.atStartOfDay().atOffset(ZoneOffset.UTC)).stream()
                .filter(value -> !value.getOccurredAt().isAfter(OffsetDateTime.now()))
                .toList();

        Map<LocalDate, BigDecimal> dailyNets = new LinkedHashMap<>();
        for (int day = 0; day < 120; day++) dailyNets.put(historyStart.plusDays(day), BigDecimal.ZERO);
        for (Transaction transaction : history) {
            if (coveredByRecurringSchedule(transaction, recurring)) continue;
            BigDecimal signed = transaction.getType() == TransactionType.INCOME
                    ? transaction.getAmount() : transaction.getAmount().negate();
            dailyNets.merge(transaction.getOccurredAt().toLocalDate(), signed, BigDecimal::add);
        }
        CashFlowForecastModel.Result model = forecastModel.fit(new ArrayList<>(dailyNets.values()), historyStart, horizon);
        List<ForecastPointView> points = new ArrayList<>();
        for (int day = 0; day <= horizon; day++) {
            points.add(pointFor(today, day, starting, model.dailyForecast(), model.residualDeviation(), recurring));
        }
        ForecastPointView last = points.getLast();
        BigDecimal change = last.balance().subtract(starting);
        BigDecimal trendPercent = starting.abs().compareTo(BigDecimal.ONE) < 0 ? BigDecimal.ZERO
                : change.divide(starting.abs(), 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100));
        boolean balanceTurnsNegative = points.stream().anyMatch(point -> point.balance().signum() < 0);
        boolean cautiousScenarioTurnsNegative = points.stream().anyMatch(point -> point.lowerBound().signum() < 0);
        RiskLevel risk = balanceTurnsNegative ? RiskLevel.HIGH
                : cautiousScenarioTurnsNegative || trendPercent.compareTo(new BigDecimal("-20")) < 0
                ? RiskLevel.MEDIUM : RiskLevel.LOW;
        OffsetDateTime analysisFrom = today.minusDays(90).atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime analysisTo = today.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        BigDecimal recentExpense = transactionRepository.sumByType(spaceId, TransactionType.EXPENSE,
                analysisFrom, analysisTo);
        CategorySpendView leadingCategory = categorySpending(spaceId, analysisFrom, analysisTo, recentExpense)
                .stream().findFirst().orElse(null);
        List<InsightView> explanations = forecastExplanations(points, starting, change, recurring, risk,
                horizon, space.getCurrency(), leadingCategory);

        ForecastSnapshot snapshot = new ForecastSnapshot();
        snapshot.setSpace(space);
        snapshot.setHorizonDays(horizon);
        snapshot.setStartingBalance(starting);
        snapshot.setProjectedBalance(last.balance());
        snapshot.setTrendPercent(trendPercent);
        snapshot.setRiskLevel(risk);
        snapshot.setPointsJson(points.stream()
                .map(point -> "{\"date\":\"" + point.date() + "\",\"balance\":" + point.balance() + "}")
                .collect(Collectors.joining(",", "[", "]")));
        forecastRepository.save(snapshot);
        return new ForecastView(snapshot.getId(), horizon, starting, last.balance(), change, trendPercent,
                risk, points, explanations, snapshot.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public MonthlyReportView monthlyReport(UUID spaceId, LocalDate month) {
        accessService.requireRead(spaceId);
        LocalDate startDate = (month == null ? LocalDate.now() : month).withDayOfMonth(1);
        OffsetDateTime from = startDate.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime to = startDate.plusMonths(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        BigDecimal income = transactionRepository.sumByType(spaceId, TransactionType.INCOME, from, to);
        BigDecimal expense = transactionRepository.sumByType(spaceId, TransactionType.EXPENSE, from, to);
        BigDecimal net = income.subtract(expense);
        double savingsRate = income.signum() == 0 ? 0 : net.divide(income, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).doubleValue();
        List<CategorySpendView> categories = categorySpending(spaceId, from, to, expense);
        List<String> conclusions = new ArrayList<>();
        conclusions.add(net.signum() >= 0 ? "Месяц завершён с положительным денежным потоком."
                : "Расходы превысили доходы; рекомендуется пересмотреть переменные категории.");
        if (!categories.isEmpty()) {
            conclusions.add("Наибольшая категория расходов — «" + categories.getFirst().name() + "» (" +
                    Math.round(categories.getFirst().share()) + "% расходов).");
        }
        conclusions.add("Коэффициент сбережений: " + Math.round(savingsRate) + "%.");
        return new MonthlyReportView(startDate.format(DateTimeFormatter.ofPattern("LLLL yyyy", new Locale("ru"))),
                income, expense, net, savingsRate, categories.stream().limit(5).toList(), conclusions);
    }

    private List<CategorySpendView> categorySpending(UUID spaceId, OffsetDateTime from, OffsetDateTime to, BigDecimal total) {
        return transactionRepository.totalsByCategory(spaceId, TransactionType.EXPENSE, from, to).stream()
                .map(row -> {
                    BigDecimal amount = (BigDecimal) row[2];
                    double share = total.signum() == 0 ? 0 : amount.divide(total, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100)).doubleValue();
                    return new CategorySpendView((String) row[0], (String) row[1], amount, share);
                }).toList();
    }

    private List<MonthlyPointView> monthlyFlow(UUID spaceId, int months) {
        List<MonthlyPointView> result = new ArrayList<>();
        LocalDate first = LocalDate.now().withDayOfMonth(1).minusMonths(months - 1L);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("LLL", new Locale("ru"));
        for (int i = 0; i < months; i++) {
            LocalDate month = first.plusMonths(i);
            OffsetDateTime from = month.atStartOfDay().atOffset(ZoneOffset.UTC);
            OffsetDateTime to = month.plusMonths(1).atStartOfDay().atOffset(ZoneOffset.UTC);
            BigDecimal income = transactionRepository.sumByType(spaceId, TransactionType.INCOME, from, to);
            BigDecimal expense = transactionRepository.sumByType(spaceId, TransactionType.EXPENSE, from, to);
            result.add(new MonthlyPointView(formatter.format(month), income, expense, income.subtract(expense)));
        }
        return result;
    }

    private List<AnomalyView> anomalies(UUID spaceId) {
        List<Transaction> expenses = transactionRepository.analyticalHistory(spaceId, OffsetDateTime.now().minusDays(120))
                .stream().filter(value -> value.getType() == TransactionType.EXPENSE && value.getCategory() != null).toList();
        Map<UUID, List<Transaction>> byCategory = expenses.stream().collect(Collectors.groupingBy(value -> value.getCategory().getId()));
        List<AnomalyView> result = new ArrayList<>();
        for (List<Transaction> categoryTransactions : byCategory.values()) {
            if (categoryTransactions.size() < 5) continue;
            List<Double> amounts = categoryTransactions.stream().map(value -> value.getAmount().doubleValue()).sorted().toList();
            double median = median(amounts);
            if (median <= 0) continue;
            List<Double> absoluteDeviations = amounts.stream().map(value -> Math.abs(value - median)).sorted().toList();
            double mad = median(absoluteDeviations);
            double robustScale = mad > 0.001 ? mad : Math.max(1, median * 0.10);
            for (Transaction transaction : categoryTransactions) {
                double amount = transaction.getAmount().doubleValue();
                double deviation = 0.6745 * (amount - median) / robustScale;
                if (deviation >= 3.5 && amount >= median * 1.25) {
                    result.add(new AnomalyView(transaction.getId(), transaction.getDescription(), transaction.getAmount(),
                            transaction.getCategory().getName(), transaction.getOccurredAt(),
                            BigDecimal.valueOf(median).setScale(2, RoundingMode.HALF_UP), amount / median));
                }
            }
        }
        return result.stream().sorted(Comparator.comparingDouble(AnomalyView::timesHigher).reversed()).limit(5).toList();
    }

    private List<InsightView> insights(UUID spaceId, List<CategorySpendView> categories,
                                       List<MonthlyPointView> flow, String currency) {
        List<InsightView> result = new ArrayList<>();
        MonthlyPointView current = flow.isEmpty() ? null : flow.getLast();
        if (current != null) {
            double savingsRate = current.income().signum() == 0 ? 0
                    : current.net().divide(current.income(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)).doubleValue();
            if (current.net().signum() < 0) {
                result.add(new InsightView("warning", "Месяц уходит в минус",
                        "Расходы выше доходов на " + amount(current.net().abs(), currency)
                                + ". Сначала сократите необязательные категории и проверьте крупные покупки.",
                        "Проверить расходы"));
            } else {
                result.add(new InsightView(savingsRate >= 20 ? "positive" : "attention",
                        savingsRate >= 20 ? "Накопления идут устойчиво" : "Запас растёт медленно",
                        "После текущих расходов остаётся " + amount(current.net(), currency)
                                + " — это " + Math.round(savingsRate) + "% дохода месяца.",
                        "Открыть цели"));
            }

            List<MonthlyPointView> previous = flow.size() <= 1 ? List.of()
                    : flow.subList(Math.max(0, flow.size() - 4), flow.size() - 1);
            if (!previous.isEmpty()) {
                double averageExpense = previous.stream().mapToDouble(value -> value.expense().doubleValue()).average().orElse(0);
                double monthShare = (double) LocalDate.now().getDayOfMonth() / LocalDate.now().lengthOfMonth();
                double projectedExpense = current.expense().doubleValue() / Math.max(0.20, monthShare);
                if (averageExpense > 0) {
                    double difference = (projectedExpense - averageExpense) / averageExpense * 100;
                    String level = difference > 15 ? "warning" : difference < -10 ? "positive" : "neutral";
                    String title = difference > 15 ? "Темп расходов выше обычного"
                            : difference < -10 ? "Расходы замедлились" : "Темп расходов привычный";
                    result.add(new InsightView(level, title,
                            "При текущем темпе месяц завершится примерно на " + amount(BigDecimal.valueOf(projectedExpense), currency)
                                    + ", это " + Math.round(Math.abs(difference)) + "% "
                                    + (difference >= 0 ? "выше" : "ниже") + " среднего за предыдущие месяцы.",
                            "Сравнить категории"));
                }

                long negativeMonths = previous.stream().filter(value -> value.net().signum() < 0).count();
                double averageNet = previous.stream().mapToDouble(value -> value.net().doubleValue()).average().orElse(0);
                double deviation = Math.sqrt(previous.stream()
                        .mapToDouble(value -> Math.pow(value.net().doubleValue() - averageNet, 2)).average().orElse(0));
                if (negativeMonths > 0 || deviation > Math.max(500, Math.abs(averageNet))) {
                    result.add(new InsightView("attention", "Денежный поток нестабилен",
                            negativeMonths + " из " + previous.size() + " последних завершённых месяцев были убыточными или сильно отличались от среднего. Держите резерв хотя бы на один месяц расходов.",
                            "Оценить резерв"));
                }
            }
        }
        if (!categories.isEmpty() && categories.getFirst().share() > 35) {
            CategorySpendView largest = categories.getFirst();
            result.add(new InsightView("attention", "Расходы зависят от одной категории",
                    "«" + largest.name() + "» занимает " + Math.round(largest.share()) + "% всех расходов ("
                            + amount(largest.amount(), currency) + "). Именно здесь изменение сильнее всего повлияет на итог месяца.",
                    "Посмотреть операции"));
        }
        List<BudgetView> budgets = planningService.budgets(spaceId, LocalDate.now());
        double elapsed = (double) LocalDate.now().getDayOfMonth() / LocalDate.now().lengthOfMonth();
        budgets.stream().filter(value -> value.progress() >= 100 || value.progress() > elapsed * 100 + 15)
                .max(Comparator.comparingDouble(BudgetView::progress)).ifPresent(value -> {
                    double projected = value.progress() / Math.max(0.20, elapsed);
                    String text = value.progress() >= 100
                            ? "Лимит «" + value.categoryName() + "» уже превышен на "
                            + amount(value.spent().subtract(value.monthlyLimit()), currency) + "."
                            : "Лимит «" + value.categoryName() + "» расходуется быстрее календаря; к концу месяца возможно около "
                            + Math.round(projected) + "% лимита.";
                    result.add(new InsightView(value.progress() >= 100 ? "warning" : "attention",
                            value.progress() >= 100 ? "Лимит превышен" : "Есть риск превысить лимит", text,
                            "Изменить лимит"));
                });
        return result;
    }

    private String amount(BigDecimal value, String currency) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString() + " " + currency;
    }

    private ForecastPointView pointFor(LocalDate today, int day, BigDecimal starting,
                                       List<BigDecimal> dailyForecast, BigDecimal residualDeviation,
                                       List<RecurringRule> recurring) {
        LocalDate date = today.plusDays(day);
        BigDecimal modeled = dailyForecast.stream().limit(day).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal scheduled = BigDecimal.ZERO;
        if (day > 0) {
            for (RecurringRule rule : recurring) {
                LocalDate occurrence = rule.getNextRunDate();
                while (!occurrence.isAfter(date)) {
                    if (!occurrence.isBefore(today)) {
                        scheduled = scheduled.add(rule.getType() == TransactionType.INCOME ? rule.getAmount() : rule.getAmount().negate());
                    }
                    occurrence = rule.getFrequency() == Frequency.WEEKLY ? occurrence.plusWeeks(1) : occurrence.plusMonths(1);
                }
            }
        }
        BigDecimal balance = starting.add(modeled).add(scheduled).setScale(2, RoundingMode.HALF_UP);
        BigDecimal uncertainty = day == 0 ? BigDecimal.ZERO : residualDeviation
                .multiply(BigDecimal.valueOf(Math.sqrt(day))).multiply(new BigDecimal("1.645"))
                .setScale(2, RoundingMode.HALF_UP);
        return new ForecastPointView(date, balance, balance.subtract(uncertainty), balance.add(uncertainty));
    }

    private boolean coveredByRecurringSchedule(Transaction transaction, List<RecurringRule> recurring) {
        if (transaction.getRecurringRule() != null) return true;
        return recurring.stream().anyMatch(rule -> rule.getType() == transaction.getType()
                && rule.getAccount().getId().equals(transaction.getAccount().getId())
                && rule.getDescription().equalsIgnoreCase(transaction.getDescription())
                && Objects.equals(rule.getCategory() == null ? null : rule.getCategory().getId(),
                transaction.getCategory() == null ? null : transaction.getCategory().getId()));
    }

    private double median(List<Double> sorted) {
        int middle = sorted.size() / 2;
        return sorted.size() % 2 == 0 ? (sorted.get(middle - 1) + sorted.get(middle)) / 2 : sorted.get(middle);
    }

    private List<InsightView> forecastExplanations(List<ForecastPointView> points, BigDecimal starting,
                                                   BigDecimal change, List<RecurringRule> recurring,
                                                   RiskLevel risk, int horizon, String currency,
                                                   CategorySpendView leadingCategory) {
        List<InsightView> result = new ArrayList<>();
        ForecastPointView last = points.getLast();
        ForecastPointView minimum = points.stream().min(Comparator.comparing(ForecastPointView::balance)).orElse(last);
        if (risk == RiskLevel.LOW) {
            result.add(new InsightView(change.signum() >= 0 ? "positive" : "neutral",
                    change.signum() >= 0 ? "Баланс, вероятно, вырастет" : "Снижение остаётся безопасным",
                    "Через " + horizon + " дней ожидается " + amount(last.balance(), currency) + " — "
                            + (change.signum() >= 0 ? "на " + amount(change, currency) + " больше" : "на " + amount(change.abs(), currency) + " меньше")
                            + " текущего остатка.", ""));
        } else {
            result.add(new InsightView("warning", "Нужен дополнительный резерв",
                    "Осторожная оценка допускает снижение остатка до " + amount(last.lowerBound(), currency)
                            + ". До крупных покупок лучше сохранить запас и пересмотреть необязательные расходы.", ""));
        }
        result.add(new InsightView(minimum.balance().compareTo(starting.multiply(new BigDecimal("0.25"))) < 0 ? "attention" : "positive",
                "Самая напряжённая точка",
                "Минимальный ожидаемый остаток — " + amount(minimum.balance(), currency) + " около "
                        + minimum.date().format(DateTimeFormatter.ofPattern("d MMMM", new Locale("ru"))) + ".", ""));

        BigDecimal scheduledNet = BigDecimal.ZERO;
        int scheduledOccurrences = 0;
        LocalDate today = LocalDate.now();
        LocalDate horizonEnd = today.plusDays(horizon);
        for (RecurringRule rule : recurring) {
            LocalDate occurrence = rule.getNextRunDate();
            while (!occurrence.isAfter(horizonEnd)) {
                if (!occurrence.isBefore(today)) {
                    scheduledOccurrences++;
                    scheduledNet = scheduledNet.add(rule.getType() == TransactionType.INCOME
                            ? rule.getAmount() : rule.getAmount().negate());
                }
                occurrence = rule.getFrequency() == Frequency.WEEKLY
                        ? occurrence.plusWeeks(1) : occurrence.plusMonths(1);
            }
        }
        if (scheduledOccurrences > 0) {
            result.add(new InsightView(scheduledNet.signum() < 0 ? "attention" : "neutral",
                    scheduledNet.signum() < 0 ? "Расписание снизит остаток" : "Расписание поддержит баланс",
                    "До конца периода ожидается " + scheduledOccurrences + " платежей по расписанию. Их общий эффект: "
                            + (scheduledNet.signum() >= 0 ? "+" : "−") + amount(scheduledNet.abs(), currency) + ".", ""));
        } else {
            result.add(new InsightView("neutral", "Будущих платежей по расписанию нет",
                    "Прогноз основан на индивидуальном ритме операций; добавленные позже обязательные платежи изменят результат.", ""));
        }

        BigDecimal range = last.upperBound().subtract(last.lowerBound()).abs();
        double rangeShare = starting.abs().compareTo(BigDecimal.ONE) < 0 ? 1
                : range.divide(starting.abs(), 4, RoundingMode.HALF_UP).doubleValue();
        if (risk != RiskLevel.LOW) {
            BigDecimal reserve = last.lowerBound().signum() < 0 ? last.lowerBound().abs()
                    : range.divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
            result.add(new InsightView("warning", "Создайте дополнительный резерв",
                    "Для защиты осторожного сценария стоит предусмотреть не менее " + amount(reserve, currency)
                            + " и не планировать эту сумму на покупки.", ""));
        } else if (change.signum() < 0) {
            BigDecimal dailyReduction = change.abs().divide(BigDecimal.valueOf(horizon), 2, RoundingMode.HALF_UP);
            String category = leadingCategory == null ? "переменных расходах"
                    : "категории «" + leadingCategory.name() + "»";
            result.add(new InsightView("attention", "Как сохранить текущий баланс",
                    "Снизьте средний расход примерно на " + amount(dailyReduction, currency)
                            + " в день. Наибольший эффект даст пересмотр трат в " + category + ".", ""));
        } else if (change.signum() > 0) {
            BigDecimal goalShare = change.multiply(new BigDecimal("0.30")).setScale(2, RoundingMode.HALF_UP);
            result.add(new InsightView(rangeShare > 0.30 ? "attention" : "positive", "Возможность для накоплений",
                    "Если фактический поток сохранится, можно рассмотреть перевод до " + amount(goalShare, currency)
                            + " ожидаемого прироста в цель, оставив остальное как запас.", ""));
        } else {
            result.add(new InsightView("neutral", "Баланс близок к стабильному",
                    "Ожидаемое изменение невелико. Новые крупные покупки или платежи по расписанию будут важнее исторического тренда.", ""));
        }
        return result;
    }
}

