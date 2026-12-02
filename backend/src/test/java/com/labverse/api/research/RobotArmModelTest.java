package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class RobotArmModelTest {
    private final RobotArmModel model = new RobotArmModel();

    @Test
    void simulatesReachablePickAndPlacePathWithInverseKinematics() {
        RobotArmModel.Output output = model.simulate(
                design(),
                new RobotArmModel.SimulationRequest(
                        new RobotArmModel.Point(350.0, 150.0),
                        new RobotArmModel.Point(450.0, 100.0),
                        0.2,
                        4.0,
                        21));

        assertEquals(21, output.samples().size());
        assertEquals(0.0, output.samples().get(0).timeSeconds(), 0.0);
        assertEquals(4.0, output.samples().get(20).timeSeconds(), 0.0);
        assertEquals(350.0, output.samples().get(0).endEffectorXmm(), 1e-8);
        assertEquals(150.0, output.samples().get(0).endEffectorZmm(), 1e-8);
        assertTrue(output.peakShoulderTorqueNm() > 0.0);
        assertTrue(output.peakElbowTorqueNm() > 0.0);
    }

    @Test
    void rejectsUnreachableTargets() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(
                        design(),
                        new RobotArmModel.SimulationRequest(
                                new RobotArmModel.Point(350.0, 150.0),
                                new RobotArmModel.Point(900.0, 0.0),
                                0.2,
                                4.0,
                                11)));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatusCode());
        assertTrue(exception.getReason().contains("reachable workspace"));
    }

    @Test
    void rejectsTargetsOutsideJointLimits() {
        RobotArmModel.DesignParameters restricted = new RobotArmModel.DesignParameters(
                400.0, 300.0, 1.2, 0.8, 0.2, 0.5, 80.0, 18.0, 12.0,
                0.0, 90.0, 0.0, 150.0, "Aluminum");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(
                        restricted,
                        new RobotArmModel.SimulationRequest(
                                new RobotArmModel.Point(350.0, 150.0),
                                new RobotArmModel.Point(-350.0, 150.0),
                                0.2,
                                4.0,
                                11)));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatusCode());
        assertTrue(exception.getReason().contains("joint angle"));
    }

    @Test
    void computesConservativeFullExtensionFeasibilityWithSafetyFactor() {
        RobotArmModel.Feasibility result = model.assess(design());

        assertEquals(2.0, result.safetyFactor(), 0.0);
        assertTrue(result.shoulderRequiredTorqueNm() > result.elbowRequiredTorqueNm());
        assertTrue(result.withinRating());

        RobotArmModel.DesignParameters weakActuators = new RobotArmModel.DesignParameters(
                400.0, 300.0, 1.2, 0.8, 0.2, 0.5, 80.0, 1.0, 1.0,
                -120.0, 120.0, 0.0, 150.0, "Aluminum");
        assertFalse(model.assess(weakActuators).withinRating());
    }

    @Test
    void includesGripperMassInStaticTorqueEstimate() {
        RobotArmModel.Feasibility lightGripper = model.assess(design());
        RobotArmModel.Feasibility heavyGripper = model.assess(
                new RobotArmModel.DesignParameters(
                        400.0, 300.0, 1.2, 0.8, 2.0, 0.5, 80.0, 25.0, 12.0,
                        -120.0, 120.0, 0.0, 150.0, "Aluminum"));

        assertTrue(heavyGripper.shoulderRequiredTorqueNm() > lightGripper.shoulderRequiredTorqueNm());
        assertTrue(heavyGripper.elbowRequiredTorqueNm() > lightGripper.elbowRequiredTorqueNm());
    }

    @Test
    void rejectsInvalidDesignAndOversizedTrajectory() {
        ResponseStatusException invalidDesign = assertThrows(
                ResponseStatusException.class,
                () -> model.assess(new RobotArmModel.DesignParameters(
                        Double.NaN, 300.0, 1.2, 0.8, 0.2, 0.5, 80.0, 18.0, 12.0,
                        -120.0, 120.0, 0.0, 150.0, "Aluminum")));
        assertEquals(HttpStatus.BAD_REQUEST, invalidDesign.getStatusCode());

        ResponseStatusException oversized = assertThrows(
                ResponseStatusException.class,
                () -> model.simulate(
                        design(),
                        new RobotArmModel.SimulationRequest(
                                new RobotArmModel.Point(350.0, 150.0),
                                new RobotArmModel.Point(450.0, 100.0),
                                0.2,
                                4.0,
                                RobotArmModel.MAX_SAMPLES + 1)));
        assertEquals(HttpStatus.BAD_REQUEST, oversized.getStatusCode());
    }

    @Test
    void outputDoesNotExposeMutableSampleLists() {
        RobotArmModel.Output output = model.simulate(
                design(),
                new RobotArmModel.SimulationRequest(
                        new RobotArmModel.Point(350.0, 150.0),
                        new RobotArmModel.Point(450.0, 100.0),
                        0.2,
                        1.0,
                        2));
        assertThrows(UnsupportedOperationException.class, () -> output.samples().add(output.samples().get(0)));
        assertEquals(List.of(), output.warnings());
    }

    private RobotArmModel.DesignParameters design() {
        return new RobotArmModel.DesignParameters(
                400.0, 300.0, 1.2, 0.8, 0.2, 0.5, 80.0, 25.0, 12.0,
                -120.0, 120.0, 0.0, 150.0, "Aluminum");
    }
}
