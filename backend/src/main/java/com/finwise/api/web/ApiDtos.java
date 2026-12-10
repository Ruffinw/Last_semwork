package com.finwise.api.web;

import com.finwise.api.domain.DomainEnums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ApiDtos {
    private ApiDtos() {}

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 120) String displayName,
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 72) String password) {}
    public record AuthResponse(String accessToken, UserView user, UUID defaultSpaceId) {}
    public record UserView(UUID id, String email, String displayName, String avatarData,
                           UserStatus status, Set<String> roles, OffsetDateTime createdAt) {}
    public record ProfileUpdateRequest(@NotBlank @Size(min = 2, max = 120) String displayName) {}
    public record PasswordChangeRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 72) String newPassword) {}
    public record AvatarUpdateRequest(@Size(max = 1_000_000) String avatarData) {}

    public record SpaceCreateRequest(@NotBlank @Size(max = 120) String name, @Pattern(regexp = "[A-Z]{3}") String currency) {}
    public record SpaceView(UUID id, String name, String currency, UUID ownerId, String ownerName,
                            SpacePermission permission, long memberCount, boolean administrativeAccess,
                            OffsetDateTime createdAt) {}
    public record MemberInviteRequest(@Email @NotBlank String email, @NotNull SpacePermission permission) {}
    public record MemberPermissionRequest(@NotNull SpacePermission permission) {}
    public record MemberView(UUID userId, String email, String displayName, SpacePermission permission, OffsetDateTime joinedAt) {}

    public record AccountRequest(@NotBlank @Size(max = 100) String name, @NotNull AccountType type,
                                 @Pattern(regexp = "[A-Z]{3}") String currency,
                                 @NotNull @DecimalMin("0.00") BigDecimal initialBalance) {}
    public record AccountView(UUID id, String name, AccountType type, String currency, BigDecimal balance,
                              BigDecimal initialBalance, boolean archived, OffsetDateTime createdAt) {}
    public record CategoryView(UUID id, String name, TransactionType type, String color, String icon, boolean system) {}
    public record CategoryRequest(@NotBlank @Size(max = 80) String name,
                                  @NotNull TransactionType type,
                                  @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String color) {}

    public record TransactionRequest(
            @NotNull UUID accountId,
            UUID categoryId,
            @NotNull TransactionType type,
            @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
            @NotBlank @Size(max = 240) String description,
            @NotNull OffsetDateTime occurredAt) {}
    public record TransferRequest(@NotNull UUID fromAccountId, @NotNull UUID toAccountId,
                                  @NotNull @DecimalMin("0.01") BigDecimal amount,
                                  @NotBlank @Size(max = 240) String description,
                                  @NotNull OffsetDateTime occurredAt) {}
    public record TransactionView(UUID id, TransactionType type, BigDecimal amount, String description,
                                  OffsetDateTime occurredAt, UUID accountId, String accountName,
                                  UUID transferAccountId, String transferAccountName,
                                  UUID categoryId, String categoryName, String categoryColor,
                                  String createdByName) {}

    public record BudgetRequest(@NotNull UUID categoryId, @NotNull @DecimalMin("0.01") BigDecimal monthlyLimit,
                                @NotNull LocalDate monthStart) {}
    public record BudgetView(UUID id, UUID categoryId, String categoryName, String color,
                             BigDecimal monthlyLimit, BigDecimal spent, double progress, LocalDate monthStart) {}

    public record GoalRequest(@NotBlank @Size(max = 120) String name,
                              @NotNull @DecimalMin("0.01") BigDecimal targetAmount,
                              @NotNull @Future LocalDate targetDate) {}
    public record GoalContributionRequest(@NotNull UUID accountId,
                                          @NotNull @DecimalMin("0.01") BigDecimal amount) {}
    public record GoalView(UUID id, String name, BigDecimal targetAmount, BigDecimal currentAmount,
                           double progress, LocalDate targetDate, GoalStatus status) {}

    public record RecurringRequest(@NotNull UUID accountId, UUID categoryId, @NotNull TransactionType type,
                                   @NotNull @DecimalMin("0.01") BigDecimal amount,
                                   @NotBlank @Size(max = 240) String description,
                                   @NotNull Frequency frequency, @NotNull LocalDate nextRunDate) {}
    public record RecurringView(UUID id, UUID accountId, String accountName, UUID categoryId, String categoryName,
                                TransactionType type, BigDecimal amount, String description, Frequency frequency,
                                LocalDate nextRunDate, boolean active) {}
    public record RunRecurringResponse(int createdTransactions, LocalDate processedThrough) {}

    public record DashboardView(BigDecimal totalBalance, BigDecimal monthIncome, BigDecimal monthExpense,
                                BigDecimal monthNet, double savingsRate, List<AccountView> accounts,
                                List<TransactionView> recentTransactions, List<BudgetView> budgets,
                                List<GoalView> goals, long unreadNotifications, List<InsightView> insights) {}
    public record CategorySpendView(String name, String color, BigDecimal amount, double share) {}
    public record MonthlyPointView(String month, BigDecimal income, BigDecimal expense, BigDecimal net) {}
    public record InsightView(String level, String title, String text, String action) {}
    public record AnomalyView(UUID transactionId, String description, BigDecimal amount, String category,
                              OffsetDateTime occurredAt, BigDecimal typicalAmount, double timesHigher) {}
    public record AnalyticsView(List<CategorySpendView> categories, List<MonthlyPointView> monthlyFlow,
                                List<AnomalyView> anomalies, List<InsightView> insights) {}
    public record ForecastPointView(LocalDate date, BigDecimal balance, BigDecimal lowerBound, BigDecimal upperBound) {}
    public record ForecastView(UUID id, int horizonDays, BigDecimal startingBalance, BigDecimal projectedBalance,
                               BigDecimal projectedChange, BigDecimal trendPercent, RiskLevel riskLevel,
                               List<ForecastPointView> points, List<InsightView> explanations, OffsetDateTime createdAt) {}

    public record NotificationView(UUID id, String type, String title, String body, boolean read, OffsetDateTime createdAt) {}
    public record MonthlyReportView(String period, BigDecimal income, BigDecimal expense, BigDecimal net,
                                    double savingsRate, List<CategorySpendView> topCategories,
                                    List<String> conclusions) {}

    public record AdminStatsView(long users, long spaces, long transactions, long lockedUsers,
                                 List<RoleCountView> usersByRole, List<AuditView> recentEvents) {}
    public record RoleCountView(String role, long count) {}
    public record AuditView(UUID id, String actor, String action, String details, OffsetDateTime createdAt) {}
    public record LockRequest(boolean locked) {}
    public record AdminUserUpdateRequest(
            @NotBlank @Size(min = 2, max = 120) String displayName,
            @Email @NotBlank String email,
            boolean administrator,
            @Size(min = 8, max = 72) String newPassword) {}
    public record AdminSpaceView(UUID id, String name, String currency, UUID ownerId, String ownerName,
                                 String ownerEmail, long memberCount, long accountCount, long transactionCount,
                                 BigDecimal totalBalance, OffsetDateTime createdAt) {}
}

