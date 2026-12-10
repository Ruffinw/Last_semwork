package com.finwise.api.domain;

public final class DomainEnums {
    private DomainEnums() {}

    public enum UserStatus { ACTIVE, LOCKED }
    public enum SpacePermission { OWNER, EDITOR, VIEWER }
    public enum AccountType { CASH, BANK, CARD, SAVINGS }
    public enum TransactionType { INCOME, EXPENSE, TRANSFER }
    public enum GoalStatus { ACTIVE, ACHIEVED, PAUSED }
    public enum Frequency { WEEKLY, MONTHLY }
    public enum RiskLevel { LOW, MEDIUM, HIGH }
}

