package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class LogisticPopulationGrowthModelTest {
    private final LogisticPopulationGrowthModel model = new LogisticPopulationGrowthModel();

    @Test
    void logisticTrajectoryMatchesItsAnalyticalSolution() {
        LogisticPopulationGrowthModel.Output output = model.simulate(new LogisticPopulationGrowthModel.Parameters(
                100.0, 1000.0, 0.2, 10.0, 0.5));

        double expected = 1000.0 / (1.0 + 9.0 * Math.exp(-2.0));
        assertEquals(expected, output.finalPopulation(), 1e-10);
        assertEquals(expected, output.samples().get(output.samples().size() - 1).population(), 1e-10);
        assertEquals(21, output.samples().size());
        assertEquals(10.0, output.samples().get(output.samples().size() - 1).timeDays(), 0.0);
    }

    @Test
    void zeroGrowthRateKeepsPopulationConstant() {
        LogisticPopulationGrowthModel.Output output = model.simulate(new LogisticPopulationGrowthModel.Parameters(
                250.0, 1000.0, 0.0, 20.0, 1.0));

        assertEquals(250.0, output.finalPopulation(), 0.0);
        assertEquals(0.0, output.percentChange(), 0.0);
        assertTrue(output.samples().stream().allMatch(sample ->
                sample.population() == 250.0 && sample.growthRateIndividualsPerDay() == 0.0));
    }

    @Test
    void carryingCapacityMustExceedTheInitialPopulation() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(new LogisticPopulationGrowthModel.Parameters(
                        100.0, 100.0, 0.2, 10.0, 1.0)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void excessiveStepCountsAreRejectedBeforeSimulation() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(new LogisticPopulationGrowthModel.Parameters(
                        100.0, 1000.0, 0.2, 3650.0, 0.1)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
