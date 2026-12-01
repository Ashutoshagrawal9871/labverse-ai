package com.labverse.api.research;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public final class LogisticPopulationGrowthModel {
    public static final String KEY = "logistic-population-growth";
    public static final String VERSION = "1.0.0";
    public static final int MAX_STEPS = 5_000;

    public Output simulate(Parameters parameters) {
        requireFinite(parameters);

        double initialPopulation = parameters.initialPopulation();
        double carryingCapacity = parameters.carryingCapacity();
        if (carryingCapacity <= initialPopulation) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Carrying capacity must be greater than the initial population.");
        }

        int steps = (int) Math.ceil(parameters.durationDays() / parameters.timeStepDays());
        if (steps > MAX_STEPS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This run exceeds the 5,000-step limit. Shorten the duration or increase the timestep.");
        }

        List<Sample> samples = new ArrayList<>(steps + 1);
        for (int index = 0; index <= steps; index++) {
            double timeDays = index == steps
                    ? parameters.durationDays()
                    : Math.min(index * parameters.timeStepDays(), parameters.durationDays());
            double population = populationAt(
                    initialPopulation,
                    carryingCapacity,
                    parameters.intrinsicGrowthRatePerDay(),
                    timeDays);
            double growthRate = parameters.intrinsicGrowthRatePerDay()
                    * population
                    * (1.0 - population / carryingCapacity);
            samples.add(new Sample(timeDays, population, growthRate));
        }

        Sample last = samples.get(samples.size() - 1);
        double percentChange = (last.population() - initialPopulation) / initialPopulation * 100.0;
        return new Output(
                parameters.durationDays(),
                initialPopulation,
                last.population(),
                percentChange,
                last.growthRateIndividualsPerDay(),
                List.copyOf(samples));
    }

    private double populationAt(double initial, double capacity, double growthRate, double timeDays) {
        double growthFactor = (capacity / initial - 1.0) * Math.exp(-growthRate * timeDays);
        return capacity / (1.0 + growthFactor);
    }

    private void requireFinite(Parameters parameters) {
        if (parameters == null
                || !Double.isFinite(parameters.initialPopulation())
                || !Double.isFinite(parameters.carryingCapacity())
                || !Double.isFinite(parameters.intrinsicGrowthRatePerDay())
                || !Double.isFinite(parameters.durationDays())
                || !Double.isFinite(parameters.timeStepDays())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All population-growth parameters must be finite.");
        }
    }

    public record Parameters(
            @NotNull @DecimalMin("1") @DecimalMax("1000000000") Double initialPopulation,
            @NotNull @DecimalMin("1") @DecimalMax("1000000000000") Double carryingCapacity,
            @NotNull @DecimalMin("0") @DecimalMax("2") Double intrinsicGrowthRatePerDay,
            @NotNull @DecimalMin("0.1") @DecimalMax("3650") Double durationDays,
            @NotNull @DecimalMin("0.1") @DecimalMax("30") Double timeStepDays) {
    }

    public record Sample(
            double timeDays,
            double population,
            double growthRateIndividualsPerDay) {
    }

    public record Output(
            double durationDays,
            double initialPopulation,
            double finalPopulation,
            double percentChange,
            double finalGrowthRateIndividualsPerDay,
            List<Sample> samples) {
    }
}
