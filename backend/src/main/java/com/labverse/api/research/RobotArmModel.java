package com.labverse.api.research;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public final class RobotArmModel {
    public static final String KEY = "planar-two-link-arm";
    public static final String VERSION = "1.0.0";
    public static final int MAX_SAMPLES = 200;
    private static final double GRAVITY_METERS_PER_SECOND_SQUARED = 9.80665;
    private static final double STATIC_SAFETY_FACTOR = 2.0;

    public Output simulate(DesignParameters design, SimulationRequest request) {
        validateDesign(design);
        validateRequest(request, design);

        List<Sample> samples = new ArrayList<>(request.sampleCount());
        double peakShoulderTorque = 0.0;
        double peakElbowTorque = 0.0;
        for (int index = 0; index < request.sampleCount(); index++) {
            double fraction = (double) index / (request.sampleCount() - 1);
            double x = interpolate(request.start().xMm(), request.end().xMm(), fraction);
            double z = interpolate(request.start().zMm(), request.end().zMm(), fraction);
            JointAngles angles = inverseKinematics(design, x, z);
            Point forwardPosition = forwardKinematics(design, angles);
            if (Math.hypot(forwardPosition.xMm() - x, forwardPosition.zMm() - z) > 1e-6) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "A target could not be reproduced within the arm's numeric tolerance.");
            }
            double shoulderTorque = shoulderTorque(design, angles, request.payloadKg());
            double elbowTorque = elbowTorque(design, angles, request.payloadKg());
            peakShoulderTorque = Math.max(peakShoulderTorque, shoulderTorque);
            peakElbowTorque = Math.max(peakElbowTorque, elbowTorque);
            samples.add(new Sample(
                    request.durationSeconds() * fraction,
                    angles.shoulderDegrees(),
                    angles.elbowDegrees(),
                    forwardPosition.xMm(),
                    forwardPosition.zMm(),
                    shoulderTorque,
                    elbowTorque));
        }

        boolean withinRating = peakShoulderTorque * STATIC_SAFETY_FACTOR <= design.shoulderRatedTorqueNm()
                && peakElbowTorque * STATIC_SAFETY_FACTOR <= design.elbowRatedTorqueNm();
        List<String> warnings = withinRating
                ? List.of()
                : List.of("Peak static gravity torque exceeds one half of at least one actuator's rated torque.");
        return new Output(
                request.durationSeconds(),
                List.copyOf(samples),
                peakShoulderTorque,
                peakElbowTorque,
                STATIC_SAFETY_FACTOR,
                withinRating,
                warnings);
    }

    public Feasibility assess(DesignParameters design) {
        validateDesign(design);
        double upperLengthMeters = design.upperArmLengthMm() / 1_000.0;
        double forearmLengthMeters = design.forearmLengthMm() / 1_000.0;
        double shoulderRequired = GRAVITY_METERS_PER_SECOND_SQUARED
                * (design.upperArmMassKg() * upperLengthMeters / 2.0
                        + design.forearmMassKg() * (upperLengthMeters + forearmLengthMeters / 2.0)
                        + (design.gripperMassKg() + design.maxPayloadKg())
                                * (upperLengthMeters + forearmLengthMeters));
        double elbowRequired = GRAVITY_METERS_PER_SECOND_SQUARED
                * (design.forearmMassKg() * forearmLengthMeters / 2.0
                        + (design.gripperMassKg() + design.maxPayloadKg()) * forearmLengthMeters);
        boolean withinRating = shoulderRequired * STATIC_SAFETY_FACTOR <= design.shoulderRatedTorqueNm()
                && elbowRequired * STATIC_SAFETY_FACTOR <= design.elbowRatedTorqueNm();
        List<String> warnings = withinRating
                ? List.of()
                : List.of("The rated actuator torque does not meet the 2× static-load safety factor "
                        + "at full horizontal extension.");
        return new Feasibility(
                shoulderRequired,
                elbowRequired,
                design.shoulderRatedTorqueNm(),
                design.elbowRatedTorqueNm(),
                STATIC_SAFETY_FACTOR,
                withinRating,
                warnings);
    }

    private JointAngles inverseKinematics(DesignParameters design, double xMm, double zMm) {
        double upper = design.upperArmLengthMm();
        double forearm = design.forearmLengthMm();
        double radiusSquared = xMm * xMm + zMm * zMm;
        double cosineElbow = (radiusSquared - upper * upper - forearm * forearm) / (2.0 * upper * forearm);
        if (!Double.isFinite(cosineElbow) || cosineElbow < -1.0 - 1e-10 || cosineElbow > 1.0 + 1e-10) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "A target is outside the two-link arm's reachable workspace.");
        }
        double elbowRadians = Math.acos(Math.max(-1.0, Math.min(1.0, cosineElbow)));
        double shoulderRadians = Math.atan2(zMm, xMm)
                - Math.atan2(forearm * Math.sin(elbowRadians), upper + forearm * Math.cos(elbowRadians));
        double shoulderDegrees = Math.toDegrees(shoulderRadians);
        double elbowDegrees = Math.toDegrees(elbowRadians);
        if (shoulderDegrees < design.shoulderMinDegrees() - 1e-9
                || shoulderDegrees > design.shoulderMaxDegrees() + 1e-9
                || elbowDegrees < design.elbowMinDegrees() - 1e-9
                || elbowDegrees > design.elbowMaxDegrees() + 1e-9) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "A target requires a joint angle outside the design's configured limits.");
        }
        return new JointAngles(shoulderRadians, elbowRadians, shoulderDegrees, elbowDegrees);
    }

    private double shoulderTorque(DesignParameters design, JointAngles angles, double payloadKg) {
        double upperLengthMeters = design.upperArmLengthMm() / 1_000.0;
        double forearmLengthMeters = design.forearmLengthMm() / 1_000.0;
        double forearmAngle = angles.shoulderRadians() + angles.elbowRadians();
        double upperCenterX = upperLengthMeters * 0.5 * Math.cos(angles.shoulderRadians());
        double forearmCenterX = upperLengthMeters * Math.cos(angles.shoulderRadians())
                + forearmLengthMeters * 0.5 * Math.cos(forearmAngle);
        double endEffectorX = upperLengthMeters * Math.cos(angles.shoulderRadians())
                + forearmLengthMeters * Math.cos(forearmAngle);
        return Math.abs(GRAVITY_METERS_PER_SECOND_SQUARED
                * (design.upperArmMassKg() * upperCenterX
                        + design.forearmMassKg() * forearmCenterX
                        + (design.gripperMassKg() + payloadKg) * endEffectorX));
    }

    private Point forwardKinematics(DesignParameters design, JointAngles angles) {
        double elbowAngle = angles.shoulderRadians() + angles.elbowRadians();
        return new Point(
                design.upperArmLengthMm() * Math.cos(angles.shoulderRadians())
                        + design.forearmLengthMm() * Math.cos(elbowAngle),
                design.upperArmLengthMm() * Math.sin(angles.shoulderRadians())
                        + design.forearmLengthMm() * Math.sin(elbowAngle));
    }

    private double elbowTorque(DesignParameters design, JointAngles angles, double payloadKg) {
        double forearmLengthMeters = design.forearmLengthMm() / 1_000.0;
        double forearmAngle = angles.shoulderRadians() + angles.elbowRadians();
        double forearmCenterX = forearmLengthMeters * 0.5 * Math.cos(forearmAngle);
        double endEffectorX = forearmLengthMeters * Math.cos(forearmAngle);
        return Math.abs(GRAVITY_METERS_PER_SECOND_SQUARED
                * (design.forearmMassKg() * forearmCenterX
                        + (design.gripperMassKg() + payloadKg) * endEffectorX));
    }

    private void validateDesign(DesignParameters design) {
        if (design == null
                || !finiteAndWithin(design.upperArmLengthMm(), 50.0, 1_000.0)
                || !finiteAndWithin(design.forearmLengthMm(), 50.0, 1_000.0)
                || !finiteAndWithin(design.upperArmMassKg(), 0.1, 20.0)
                || !finiteAndWithin(design.forearmMassKg(), 0.1, 20.0)
                || !finiteAndWithin(design.gripperMassKg(), 0.1, 10.0)
                || !finiteAndWithin(design.maxPayloadKg(), 0.0, 20.0)
                || !finiteAndWithin(design.gripperOpeningMm(), 0.0, 200.0)
                || !finiteAndWithin(design.shoulderRatedTorqueNm(), 0.1, 500.0)
                || !finiteAndWithin(design.elbowRatedTorqueNm(), 0.1, 500.0)
                || !finiteAndWithin(design.shoulderMinDegrees(), -180.0, 0.0)
                || !finiteAndWithin(design.shoulderMaxDegrees(), 0.0, 180.0)
                || !finiteAndWithin(design.elbowMinDegrees(), 0.0, 180.0)
                || !finiteAndWithin(design.elbowMaxDegrees(), 0.0, 180.0)
                || design.shoulderMinDegrees() >= design.shoulderMaxDegrees()
                || design.elbowMinDegrees() > design.elbowMaxDegrees()
                || design.linkMaterial() == null
                || design.linkMaterial().isBlank()
                || design.linkMaterial().length() > 64) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "One or more robot arm design parameters are invalid.");
        }
    }

    private void validateRequest(SimulationRequest request, DesignParameters design) {
        if (request == null
                || request.start() == null
                || request.end() == null
                || request.payloadKg() == null
                || request.durationSeconds() == null
                || request.sampleCount() == null
                || !finiteAndWithin(request.start().xMm(), -2_000.0, 2_000.0)
                || !finiteAndWithin(request.start().zMm(), -2_000.0, 2_000.0)
                || !finiteAndWithin(request.end().xMm(), -2_000.0, 2_000.0)
                || !finiteAndWithin(request.end().zMm(), -2_000.0, 2_000.0)
                || !finiteAndWithin(request.payloadKg(), 0.0, design.maxPayloadKg())
                || !finiteAndWithin(request.durationSeconds(), 0.1, 60.0)
                || request.sampleCount() < 2
                || request.sampleCount() > MAX_SAMPLES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Robot arm simulation inputs are invalid.");
        }
    }

    private boolean finiteAndWithin(Double value, double minimum, double maximum) {
        return value != null && Double.isFinite(value) && value >= minimum && value <= maximum;
    }

    private double interpolate(double start, double end, double fraction) {
        return start + (end - start) * fraction;
    }

    public record DesignParameters(
            @NotNull @DecimalMin("50") @DecimalMax("1000") Double upperArmLengthMm,
            @NotNull @DecimalMin("50") @DecimalMax("1000") Double forearmLengthMm,
            @NotNull @DecimalMin("0.1") @DecimalMax("20") Double upperArmMassKg,
            @NotNull @DecimalMin("0.1") @DecimalMax("20") Double forearmMassKg,
            @NotNull @DecimalMin("0.1") @DecimalMax("10") Double gripperMassKg,
            @NotNull @DecimalMin("0") @DecimalMax("20") Double maxPayloadKg,
            @NotNull @DecimalMin("0") @DecimalMax("200") Double gripperOpeningMm,
            @NotNull @DecimalMin("0.1") @DecimalMax("500") Double shoulderRatedTorqueNm,
            @NotNull @DecimalMin("0.1") @DecimalMax("500") Double elbowRatedTorqueNm,
            @NotNull @DecimalMin("-180") @DecimalMax("0") Double shoulderMinDegrees,
            @NotNull @DecimalMin("0") @DecimalMax("180") Double shoulderMaxDegrees,
            @NotNull @DecimalMin("0") @DecimalMax("180") Double elbowMinDegrees,
            @NotNull @DecimalMin("0") @DecimalMax("180") Double elbowMaxDegrees,
            @NotNull @Size(min = 1, max = 64) String linkMaterial) {
    }

    public record Point(
            @NotNull @DecimalMin("-2000") @DecimalMax("2000") Double xMm,
            @NotNull @DecimalMin("-2000") @DecimalMax("2000") Double zMm) {
    }

    public record SimulationRequest(
            @NotNull @Valid Point start,
            @NotNull @Valid Point end,
            @NotNull @DecimalMin("0") @DecimalMax("20") Double payloadKg,
            @NotNull @DecimalMin("0.1") @DecimalMax("60") Double durationSeconds,
            @NotNull @Min(2) @Max(MAX_SAMPLES) Integer sampleCount) {
    }

    public record Sample(
            double timeSeconds,
            double shoulderAngleDegrees,
            double elbowAngleDegrees,
            double endEffectorXmm,
            double endEffectorZmm,
            double requiredShoulderTorqueNm,
            double requiredElbowTorqueNm) {
    }

    public record Output(
            double durationSeconds,
            List<Sample> samples,
            double peakShoulderTorqueNm,
            double peakElbowTorqueNm,
            double safetyFactor,
            boolean torqueWithinRating,
            List<String> warnings) {
    }

    public record Feasibility(
            double shoulderRequiredTorqueNm,
            double elbowRequiredTorqueNm,
            double shoulderRatedTorqueNm,
            double elbowRatedTorqueNm,
            double safetyFactor,
            boolean withinRating,
            List<String> warnings) {
    }

    private record JointAngles(
            double shoulderRadians,
            double elbowRadians,
            double shoulderDegrees,
            double elbowDegrees) {
    }
}
