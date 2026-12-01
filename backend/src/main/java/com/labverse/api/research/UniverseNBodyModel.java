package com.labverse.api.research;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public final class UniverseNBodyModel {
    public static final String KEY = "newtonian-n-body";
    public static final String VERSION = "1.0.0";
    public static final int MAX_BODIES = 12;
    public static final int MAX_STEPS = 2_000;
    public static final double GRAVITATIONAL_CONSTANT = 4.0 * Math.PI * Math.PI;
    public static final double SOFTENING_AU = 0.01;

    public Output simulate(Parameters parameters) {
        validateModelInputs(parameters);
        List<Body> bodies = List.copyOf(parameters.bodies());
        int steps = (int) Math.ceil(parameters.durationYears() / parameters.timeStepYears());
        if (steps > MAX_STEPS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This run exceeds the 2,000-step limit. Shorten the duration or increase the timestep.");
        }

        State state = initialState(bodies);
        double initialStep = Math.min(parameters.timeStepYears(), parameters.durationYears());
        requireResolvedInteractions(bodies, state.positions(), initialStep);
        List<Sample> samples = new ArrayList<>(steps + 1);
        samples.add(sample(0.0, bodies, state.positions(), state.velocities()));

        double elapsed = 0.0;
        for (int stepIndex = 0; stepIndex < steps; stepIndex++) {
            double step = Math.min(parameters.timeStepYears(), parameters.durationYears() - elapsed);
            State next = advance(bodies, state, step);
            elapsed = stepIndex == steps - 1 ? parameters.durationYears() : elapsed + step;
            samples.add(sample(elapsed, bodies, next.positions(), next.velocities()));
            state = next;
        }

        return new Output(parameters.durationYears(), List.copyOf(samples));
    }

    private State initialState(List<Body> bodies) {
        List<Vector> positions = bodies.stream()
                .map(body -> new Vector(body.positionXAu(), body.positionYAu(), body.positionZAu()))
                .toList();
        List<Vector> velocities = bodies.stream()
                .map(body -> new Vector(
                        body.velocityXAuPerYear(),
                        body.velocityYAuPerYear(),
                        body.velocityZAuPerYear()))
                .toList();
        return new State(positions, velocities, accelerations(bodies, positions));
    }

    private State advance(List<Body> bodies, State state, double step) {
        List<Vector> nextPositions = new ArrayList<>(bodies.size());
        for (int index = 0; index < bodies.size(); index++) {
            Vector position = state.positions().get(index);
            Vector velocity = state.velocities().get(index);
            Vector acceleration = state.accelerations().get(index);
            nextPositions.add(position.add(velocity.scale(step))
                    .add(acceleration.scale(0.5 * step * step)));
        }
        requireFiniteState(nextPositions, state.velocities());
        requireResolvedInteractions(bodies, nextPositions, step);

        List<Vector> nextAccelerations = accelerations(bodies, nextPositions);
        List<Vector> nextVelocities = new ArrayList<>(bodies.size());
        for (int index = 0; index < bodies.size(); index++) {
            Vector velocity = state.velocities().get(index);
            Vector acceleration = state.accelerations().get(index);
            Vector nextAcceleration = nextAccelerations.get(index);
            nextVelocities.add(velocity.add(acceleration.add(nextAcceleration).scale(0.5 * step)));
        }
        requireFiniteState(nextPositions, nextVelocities);
        return new State(List.copyOf(nextPositions), List.copyOf(nextVelocities), nextAccelerations);
    }

    private List<Vector> accelerations(List<Body> bodies, List<Vector> positions) {
        List<Vector> result = new ArrayList<>(bodies.size());
        for (int index = 0; index < bodies.size(); index++) {
            result.add(new Vector(0.0, 0.0, 0.0));
        }
        double softeningSquared = SOFTENING_AU * SOFTENING_AU;
        for (int first = 0; first < bodies.size(); first++) {
            for (int second = first + 1; second < bodies.size(); second++) {
                Vector separation = positions.get(second).subtract(positions.get(first));
                double softenedDistanceSquared = separation.lengthSquared() + softeningSquared;
                double inverseDistanceCubed = 1.0 / (softenedDistanceSquared * Math.sqrt(softenedDistanceSquared));
                double firstFactor = GRAVITATIONAL_CONSTANT * bodies.get(second).massSolar() * inverseDistanceCubed;
                double secondFactor = GRAVITATIONAL_CONSTANT * bodies.get(first).massSolar() * inverseDistanceCubed;
                result.set(first, result.get(first).add(separation.scale(firstFactor)));
                result.set(second, result.get(second).subtract(separation.scale(secondFactor)));
            }
        }
        return List.copyOf(result);
    }

    private Sample sample(double timeYears, List<Body> bodies, List<Vector> positions, List<Vector> velocities) {
        double kineticEnergy = 0.0;
        for (int index = 0; index < bodies.size(); index++) {
            kineticEnergy += 0.5 * bodies.get(index).massSolar() * velocities.get(index).lengthSquared();
        }

        double potentialEnergy = 0.0;
        for (int first = 0; first < bodies.size(); first++) {
            for (int second = first + 1; second < bodies.size(); second++) {
                Vector separation = positions.get(second).subtract(positions.get(first));
                double softenedDistance = Math.sqrt(
                        separation.lengthSquared() + SOFTENING_AU * SOFTENING_AU);
                potentialEnergy -= GRAVITATIONAL_CONSTANT
                        * bodies.get(first).massSolar()
                        * bodies.get(second).massSolar()
                        / softenedDistance;
            }
        }
        return new Sample(
                timeYears,
                positions.stream().map(position -> new Position(position.x(), position.y(), position.z())).toList(),
                kineticEnergy,
                potentialEnergy,
                kineticEnergy + potentialEnergy);
    }

    private void requireResolvedInteractions(List<Body> bodies, List<Vector> positions, double step) {
        for (int first = 0; first < bodies.size(); first++) {
            for (int second = first + 1; second < bodies.size(); second++) {
                Vector separation = positions.get(second).subtract(positions.get(first));
                double softenedDistanceSquared = separation.lengthSquared() + SOFTENING_AU * SOFTENING_AU;
                double dynamicalTime = Math.sqrt(
                        Math.pow(softenedDistanceSquared, 1.5)
                                / (GRAVITATIONAL_CONSTANT
                                        * (bodies.get(first).massSolar() + bodies.get(second).massSolar())));
                if (step > dynamicalTime * 0.1) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "The timestep is too large to resolve the closest gravitational interaction. "
                                    + "Reduce the timestep or separate the objects.");
                }
            }
        }
    }

    private void requireFiniteState(List<Vector> positions, List<Vector> velocities) {
        for (Vector vector : positions) {
            if (!vector.isFinite() || Math.abs(vector.x()) > 10_000.0
                    || Math.abs(vector.y()) > 10_000.0 || Math.abs(vector.z()) > 10_000.0) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "The simulation became numerically unstable. Reduce the timestep or adjust the initial conditions.");
            }
        }
        for (Vector vector : velocities) {
            if (!vector.isFinite() || Math.abs(vector.x()) > 10_000.0
                    || Math.abs(vector.y()) > 10_000.0 || Math.abs(vector.z()) > 10_000.0) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "The simulation became numerically unstable. Reduce the timestep or adjust the initial conditions.");
            }
        }
    }

    private void validateModelInputs(Parameters parameters) {
        if (parameters == null || parameters.bodies() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Universe simulation parameters are required.");
        }
        Set<String> names = new HashSet<>();
        for (Body body : parameters.bodies()) {
            if (body == null || body.name() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Every universe object needs a name.");
            }
            if (!names.add(body.name().trim().toLowerCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Universe object names must be unique.");
            }
            if (!body.isFinite()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All object properties must be finite.");
            }
        }
        if (parameters.durationYears() == null
                || parameters.timeStepYears() == null
                || !Double.isFinite(parameters.durationYears())
                || !Double.isFinite(parameters.timeStepYears())
                || parameters.durationYears() <= 0.0
                || parameters.timeStepYears() <= 0.0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duration and timestep must be finite.");
        }
        if (parameters.bodies().size() < 2 || parameters.bodies().size() > MAX_BODIES) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A universe run must contain between 2 and 12 objects.");
        }
    }

    public record Parameters(
            @NotNull @Size(min = 2, max = MAX_BODIES) List<@NotNull @Valid Body> bodies,
            @NotNull @DecimalMin("0.1") @DecimalMax("100") Double durationYears,
            @NotNull @DecimalMin("0.001") @DecimalMax("0.1") Double timeStepYears) {
    }

    public record Body(
            @NotBlank @Size(max = 32) String name,
            @NotNull @DecimalMin("0.000001") @DecimalMax("100") Double massSolar,
            @NotNull @DecimalMin("-100") @DecimalMax("100") Double positionXAu,
            @NotNull @DecimalMin("-100") @DecimalMax("100") Double positionYAu,
            @NotNull @DecimalMin("-100") @DecimalMax("100") Double positionZAu,
            @NotNull @DecimalMin("-50") @DecimalMax("50") Double velocityXAuPerYear,
            @NotNull @DecimalMin("-50") @DecimalMax("50") Double velocityYAuPerYear,
            @NotNull @DecimalMin("-50") @DecimalMax("50") Double velocityZAuPerYear) {
        boolean isFinite() {
            return massSolar != null
                    && positionXAu != null
                    && positionYAu != null
                    && positionZAu != null
                    && velocityXAuPerYear != null
                    && velocityYAuPerYear != null
                    && velocityZAuPerYear != null
                    && Double.isFinite(massSolar)
                    && Double.isFinite(positionXAu)
                    && Double.isFinite(positionYAu)
                    && Double.isFinite(positionZAu)
                    && Double.isFinite(velocityXAuPerYear)
                    && Double.isFinite(velocityYAuPerYear)
                    && Double.isFinite(velocityZAuPerYear);
        }
    }

    public record Position(double xAu, double yAu, double zAu) {
    }

    public record Sample(
            double timeYears,
            List<Position> positions,
            double kineticEnergy,
            double potentialEnergy,
            double totalEnergy) {
    }

    public record Output(double durationYears, List<Sample> samples) {
    }

    private record State(List<Vector> positions, List<Vector> velocities, List<Vector> accelerations) {
    }

    private record Vector(double x, double y, double z) {
        Vector add(Vector other) {
            return new Vector(x + other.x, y + other.y, z + other.z);
        }

        Vector subtract(Vector other) {
            return new Vector(x - other.x, y - other.y, z - other.z);
        }

        Vector scale(double factor) {
            return new Vector(x * factor, y * factor, z * factor);
        }

        double lengthSquared() {
            return x * x + y * y + z * z;
        }

        boolean isFinite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        }
    }
}
