package com.finwise.api.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Local cash-flow model. It compares three statistical candidates on a held-out
 * tail of the user's history and refits the best candidate on the full series.
 */
@Component
public class CashFlowForecastModel {
    private static final double HOLT_ALPHA = 0.35;
    private static final double HOLT_BETA = 0.10;
    private static final double DAMPING = 0.92;

    public Result fit(List<BigDecimal> dailySeries, LocalDate seriesStart, int horizonDays) {
        if (dailySeries.isEmpty()) {
            return new Result(zeroForecast(horizonDays), "Адаптивный ансамбль", BigDecimal.ZERO,
                    0, BigDecimal.ZERO);
        }

        List<Double> cleaned = winsorize(dailySeries.stream().map(BigDecimal::doubleValue).toList());
        int validationDays = Math.min(28, Math.max(7, cleaned.size() / 4));
        int trainingSize = Math.max(1, cleaned.size() - validationDays);
        List<Double> training = cleaned.subList(0, trainingSize);
        List<Double> actual = cleaned.subList(trainingSize, cleaned.size());
        LocalDate validationStart = seriesStart.plusDays(trainingSize);

        List<Evaluation> evaluations = new ArrayList<>();
        for (ModelKind kind : List.of(ModelKind.ENSEMBLE, ModelKind.HOLT_DAMPED, ModelKind.WEEKDAY_SEASONAL)) {
            List<Double> predicted = predict(kind, training, seriesStart, validationStart, validationDays);
            evaluations.add(evaluate(kind, predicted, actual));
        }
        Evaluation best = evaluations.stream().min(Comparator.comparingDouble(Evaluation::mae)).orElseThrow();
        List<Double> future = predict(best.kind(), cleaned, seriesStart,
                seriesStart.plusDays(cleaned.size()), horizonDays);

        return new Result(future.stream().map(this::decimal).toList(), best.kind().title,
                decimal(best.mae()).setScale(2, RoundingMode.HALF_UP), validationDays,
                decimal(best.rmse()));
    }

    private Evaluation evaluate(ModelKind kind, List<Double> predicted, List<Double> actual) {
        double absolute = 0;
        double squared = 0;
        for (int index = 0; index < actual.size(); index++) {
            double error = actual.get(index) - predicted.get(index);
            absolute += Math.abs(error);
            squared += error * error;
        }
        int count = Math.max(1, actual.size());
        return new Evaluation(kind, absolute / count, Math.sqrt(squared / count));
    }

    private List<Double> predict(ModelKind kind, List<Double> training, LocalDate trainingStart,
                                 LocalDate futureStart, int horizon) {
        List<Double> holt = holt(training, horizon);
        List<Double> weekday = weekdaySeasonal(training, trainingStart, futureStart, horizon);
        double cap = predictionCap(training);
        List<Double> result = new ArrayList<>(horizon);
        for (int index = 0; index < horizon; index++) {
            double value = switch (kind) {
                case HOLT_DAMPED -> holt.get(index);
                case WEEKDAY_SEASONAL -> weekday.get(index);
                case ENSEMBLE -> holt.get(index) * 0.55 + weekday.get(index) * 0.45;
            };
            result.add(Math.max(-cap, Math.min(cap, value)));
        }
        return result;
    }

    private List<Double> holt(List<Double> values, int horizon) {
        if (values.isEmpty()) return java.util.Collections.nCopies(horizon, 0d);
        double level = values.getFirst();
        double longRunMean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0d);
        int window = Math.min(7, Math.max(1, values.size() / 2));
        double firstMean = values.subList(0, window).stream().mapToDouble(Double::doubleValue).average().orElse(level);
        double secondMean = values.size() >= window * 2
                ? values.subList(window, window * 2).stream().mapToDouble(Double::doubleValue).average().orElse(firstMean)
                : firstMean;
        double trend = (secondMean - firstMean) / window;

        for (int index = 1; index < values.size(); index++) {
            double previousLevel = level;
            level = HOLT_ALPHA * values.get(index) + (1 - HOLT_ALPHA) * (level + trend);
            trend = HOLT_BETA * (level - previousLevel) + (1 - HOLT_BETA) * trend;
        }

        List<Double> result = new ArrayList<>(horizon);
        for (int step = 1; step <= horizon; step++) {
            double dampedTrend = trend * DAMPING * (1 - Math.pow(DAMPING, step)) / (1 - DAMPING);
            double shortTermForecast = level + dampedTrend;
            double shortTermWeight = Math.pow(0.90, step);
            result.add(shortTermForecast * shortTermWeight + longRunMean * (1 - shortTermWeight));
        }
        return result;
    }

    private List<Double> weekdaySeasonal(List<Double> values, LocalDate start, LocalDate futureStart, int horizon) {
        double[] sums = new double[7];
        int[] counts = new int[7];
        for (int index = 0; index < values.size(); index++) {
            int weekday = start.plusDays(index).getDayOfWeek().getValue() - 1;
            sums[weekday] += values.get(index);
            counts[weekday]++;
        }
        double global = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        List<Double> result = new ArrayList<>(horizon);
        for (int step = 0; step < horizon; step++) {
            int weekday = futureStart.plusDays(step).getDayOfWeek().getValue() - 1;
            double seasonal = counts[weekday] == 0 ? global : sums[weekday] / counts[weekday];
            double reliability = counts[weekday] / (counts[weekday] + 3.0);
            result.add(seasonal * reliability + global * (1 - reliability));
        }
        return result;
    }

    private List<Double> winsorize(List<Double> values) {
        List<Double> sorted = values.stream().sorted().toList();
        double lower = percentile(sorted, 0.01);
        double upper = percentile(sorted, 0.99);
        if (Double.compare(lower, upper) == 0) return new ArrayList<>(values);
        return values.stream().map(value -> Math.max(lower, Math.min(upper, value))).toList();
    }

    private double predictionCap(List<Double> values) {
        List<Double> absolute = values.stream().map(Math::abs).sorted().toList();
        return Math.max(25, percentile(absolute, 0.98) * 1.5);
    }

    private double percentile(List<Double> sorted, double percentile) {
        if (sorted.isEmpty()) return 0;
        double position = percentile * (sorted.size() - 1);
        int lower = (int) Math.floor(position);
        int upper = (int) Math.ceil(position);
        if (lower == upper) return sorted.get(lower);
        double fraction = position - lower;
        return sorted.get(lower) + (sorted.get(upper) - sorted.get(lower)) * fraction;
    }

    private List<BigDecimal> zeroForecast(int horizon) {
        return java.util.Collections.nCopies(horizon, BigDecimal.ZERO);
    }

    private BigDecimal decimal(double value) {
        if (!Double.isFinite(value)) return BigDecimal.ZERO;
        return BigDecimal.valueOf(value).setScale(8, RoundingMode.HALF_UP);
    }

    private enum ModelKind {
        ENSEMBLE("Ансамбль Holt + недельная сезонность"),
        HOLT_DAMPED("Holt с затухающим трендом"),
        WEEKDAY_SEASONAL("Недельная сезонная модель");

        private final String title;

        ModelKind(String title) {
            this.title = title;
        }
    }

    private record Evaluation(ModelKind kind, double mae, double rmse) {}

    public record Result(List<BigDecimal> dailyForecast, String modelName, BigDecimal validationMae,
                         int validationDays, BigDecimal residualDeviation) {}
}
