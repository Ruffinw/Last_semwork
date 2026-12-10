package com.finwise.api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static com.finwise.api.domain.DomainEnums.RiskLevel;

@Entity
@Table(name = "forecast_snapshots")
@Getter @Setter @NoArgsConstructor
public class ForecastSnapshot {
    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "space_id", nullable = false)
    private FinanceSpace space;

    @Column(name = "horizon_days", nullable = false)
    private int horizonDays;

    @Column(name = "starting_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal startingBalance;

    @Column(name = "projected_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal projectedBalance;

    @Column(name = "trend_percent", nullable = false, precision = 9, scale = 2)
    private BigDecimal trendPercent;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private RiskLevel riskLevel;

    @Column(name = "points_json", nullable = false, columnDefinition = "TEXT")
    private String pointsJson;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();
}

