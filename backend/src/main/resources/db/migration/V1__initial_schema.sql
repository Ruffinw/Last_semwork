CREATE TABLE roles (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    title VARCHAR(100) NOT NULL
);

CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'LOCKED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE RESTRICT,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE finance_spaces (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    currency CHAR(3) NOT NULL,
    owner_id UUID NOT NULL REFERENCES app_users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE space_members (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    permission VARCHAR(20) NOT NULL CHECK (permission IN ('OWNER', 'EDITOR', 'VIEWER')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (space_id, user_id)
);

CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL CHECK (type IN ('CASH', 'BANK', 'CARD', 'SAVINGS')),
    currency CHAR(3) NOT NULL,
    balance NUMERIC(19,2) NOT NULL DEFAULT 0,
    initial_balance NUMERIC(19,2) NOT NULL DEFAULT 0,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (space_id, name)
);

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    type VARCHAR(20) NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    color CHAR(7) NOT NULL,
    icon VARCHAR(40) NOT NULL,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (space_id, name, type)
);

CREATE TABLE recurring_rules (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    category_id UUID REFERENCES categories(id) ON DELETE SET NULL,
    type VARCHAR(20) NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    amount NUMERIC(19,2) NOT NULL CHECK (amount > 0),
    description VARCHAR(240) NOT NULL,
    frequency VARCHAR(20) NOT NULL CHECK (frequency IN ('WEEKLY', 'MONTHLY')),
    next_run_date DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE RESTRICT,
    transfer_account_id UUID REFERENCES accounts(id) ON DELETE RESTRICT,
    category_id UUID REFERENCES categories(id) ON DELETE SET NULL,
    created_by UUID NOT NULL REFERENCES app_users(id) ON DELETE RESTRICT,
    recurring_rule_id UUID REFERENCES recurring_rules(id) ON DELETE SET NULL,
    type VARCHAR(20) NOT NULL CHECK (type IN ('INCOME', 'EXPENSE', 'TRANSFER')),
    amount NUMERIC(19,2) NOT NULL CHECK (amount > 0),
    description VARCHAR(240) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK ((type = 'TRANSFER' AND transfer_account_id IS NOT NULL AND category_id IS NULL)
        OR (type <> 'TRANSFER' AND transfer_account_id IS NULL))
);

CREATE TABLE budgets (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    month_start DATE NOT NULL,
    monthly_limit NUMERIC(19,2) NOT NULL CHECK (monthly_limit > 0),
    UNIQUE (space_id, category_id, month_start)
);

CREATE TABLE goals (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    target_amount NUMERIC(19,2) NOT NULL CHECK (target_amount > 0),
    current_amount NUMERIC(19,2) NOT NULL DEFAULT 0 CHECK (current_amount >= 0),
    target_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'ACHIEVED', 'PAUSED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    title VARCHAR(120) NOT NULL,
    body VARCHAR(500) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE forecast_snapshots (
    id UUID PRIMARY KEY,
    space_id UUID NOT NULL REFERENCES finance_spaces(id) ON DELETE CASCADE,
    horizon_days INTEGER NOT NULL CHECK (horizon_days BETWEEN 7 AND 365),
    starting_balance NUMERIC(19,2) NOT NULL,
    projected_balance NUMERIC(19,2) NOT NULL,
    trend_percent NUMERIC(9,2) NOT NULL,
    risk_level VARCHAR(20) NOT NULL CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH')),
    points_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES app_users(id) ON DELETE SET NULL,
    space_id UUID REFERENCES finance_spaces(id) ON DELETE SET NULL,
    action VARCHAR(80) NOT NULL,
    details VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE exchange_rates (
    id BIGSERIAL PRIMARY KEY,
    base_currency CHAR(3) NOT NULL,
    quote_currency CHAR(3) NOT NULL,
    rate NUMERIC(19,8) NOT NULL CHECK (rate > 0),
    rate_date DATE NOT NULL,
    source VARCHAR(80) NOT NULL,
    UNIQUE (base_currency, quote_currency, rate_date)
);

CREATE INDEX idx_space_members_user ON space_members(user_id, space_id);
CREATE INDEX idx_accounts_space ON accounts(space_id, archived);
CREATE INDEX idx_transactions_space_date ON transactions(space_id, occurred_at DESC);
CREATE INDEX idx_transactions_category_date ON transactions(category_id, occurred_at DESC);
CREATE INDEX idx_budgets_space_month ON budgets(space_id, month_start);
CREATE INDEX idx_notifications_user_read ON notifications(user_id, is_read, created_at DESC);
CREATE INDEX idx_audit_space_date ON audit_events(space_id, created_at DESC);

INSERT INTO roles (code, title) VALUES
    ('ROLE_OWNER', 'Владелец финансового пространства'),
    ('ROLE_MEMBER', 'Участник совместного бюджета'),
    ('ROLE_ADMIN', 'Администратор системы');

