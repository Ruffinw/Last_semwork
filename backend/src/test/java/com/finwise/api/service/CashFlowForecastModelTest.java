package com.finwise.api.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CashFlowForecastModelTest {
    private final CashFlowForecastModel model = new CashFlowForecastModel();

    @Test
    void selectsWeeklyModelWhenHistoryHasStrongWeekdaySeasonality() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        List<BigDecimal> history = new ArrayList<>();
        for (int day = 0; day < 120; day++) {
            boolean saturday = start.plusDays(day).getDayOfWeek().getValue() == 6;
            history.add(BigDecimal.valueOf(saturday ? -100 : 0));
        }

        var result = model.fit(history, start, 30);

        assertThat(result.modelName()).isEqualTo("Недельная сезонная модель");
        assertThat(result.dailyForecast()).hasSize(30);
        assertThat(result.validationDays()).isEqualTo(28);
        assertThat(result.validationMae()).isNotNegative();
        assertThat(result.dailyForecast()).anyMatch(value -> value.signum() < 0);
    }

    @Test
    void returnsSafeZeroForecastWithoutHistory() {
        var result = model.fit(List.of(), LocalDate.of(2026, 1, 1), 14);

        assertThat(result.dailyForecast()).containsOnly(BigDecimal.ZERO).hasSize(14);
        assertThat(result.validationMae()).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
