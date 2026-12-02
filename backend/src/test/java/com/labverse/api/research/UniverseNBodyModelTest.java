package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class UniverseNBodyModelTest {
    private final UniverseNBodyModel model = new UniverseNBodyModel();

    @Test
    void velocityVerletReproducesAnApproximateOneYearOrbit() {
        UniverseNBodyModel.Output output = model.simulate(new UniverseNBodyModel.Parameters(
                List.of(
                        body("Star", 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
                        body("Planet", 0.000003, 1.0, 0.0, 0.0, 0.0, 2.0 * Math.PI, 0.0)),
                1.0,
                0.001));

        UniverseNBodyModel.Sample initial = output.samples().get(0);
        UniverseNBodyModel.Sample last = output.samples().get(output.samples().size() - 1);
        double relativeX = last.positions().get(1).xAu() - last.positions().get(0).xAu();
        double relativeY = last.positions().get(1).yAu() - last.positions().get(0).yAu();

        assertEquals(1_001, output.samples().size());
        assertEquals(1.0, last.timeYears(), 0.0);
        assertEquals(1.0, Math.hypot(relativeX, relativeY), 0.02);
        assertTrue(Math.abs(last.totalEnergy() - initial.totalEnergy()) / Math.abs(initial.totalEnergy()) < 0.02);
    }

    @Test
    void excessiveObjectCountsAreRejected() {
        List<UniverseNBodyModel.Body> bodies = new ArrayList<>();
        for (int index = 0; index <= UniverseNBodyModel.MAX_BODIES; index++) {
            bodies.add(body("Object " + index, 0.001, index, 0.0, 0.0, 0.0, 0.0, 0.0));
        }

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(new UniverseNBodyModel.Parameters(bodies, 1.0, 0.01)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void timestepMustResolveTheClosestGravitationalInteraction() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(new UniverseNBodyModel.Parameters(
                        List.of(
                                body("Star", 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
                                body("Close object", 0.001, 0.01, 0.0, 0.0, 0.0, 0.0, 0.0)),
                        0.1,
                        0.001)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void duplicateObjectNamesAreRejected() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(new UniverseNBodyModel.Parameters(
                        List.of(
                                body("Object", 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
                                body("object", 0.001, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0)),
                        0.1,
                        0.001)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    private UniverseNBodyModel.Body body(
            String name,
            double mass,
            double x,
            double y,
            double z,
            double velocityX,
            double velocityY,
            double velocityZ) {
        return new UniverseNBodyModel.Body(name, mass, x, y, z, velocityX, velocityY, velocityZ);
    }
}
