package com.labverse.api.research;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ResearchPaperSourceService {
    private static final int MAX_SOURCES = 12;

    private final ResearchProjectService projects;
    private final ExperimentRepository experiments;
    private final SyntheticMeasurementRunRepository measurementRuns;
    private final PopulationGrowthRunRepository populationRuns;
    private final UniverseSimulationRunRepository universeRuns;
    private final RobotDesignRepository robotDesigns;
    private final RobotDesignRevisionRepository robotRevisions;
    private final RobotArmSimulationRunRepository robotRuns;

    public ResearchPaperSourceService(
            ResearchProjectService projects,
            ExperimentRepository experiments,
            SyntheticMeasurementRunRepository measurementRuns,
            PopulationGrowthRunRepository populationRuns,
            UniverseSimulationRunRepository universeRuns,
            RobotDesignRepository robotDesigns,
            RobotDesignRevisionRepository robotRevisions,
            RobotArmSimulationRunRepository robotRuns) {
        this.projects = projects;
        this.experiments = experiments;
        this.measurementRuns = measurementRuns;
        this.populationRuns = populationRuns;
        this.universeRuns = universeRuns;
        this.robotDesigns = robotDesigns;
        this.robotRevisions = robotRevisions;
        this.robotRuns = robotRuns;
    }

    @Transactional(readOnly = true)
    public List<ResearchPaperDtos.SourceOption> listSources(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projects.requireOwned(authentication, projectId);
        requireExperiment(projectId, experimentId);
        List<ResearchPaperDtos.SourceOption> options = new ArrayList<>();

        measurementRuns.findTop10ByExperimentIdOrderByCreatedAtDesc(experimentId).forEach(run ->
                options.add(new ResearchPaperDtos.SourceOption(
                        ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS,
                        run.getId(),
                        "Synthetic measurements - revision " + run.getExperimentRevision()
                                + " (" + run.getResults().observations().size() + " rows)",
                        run.getExperimentRevision(),
                        run.getProviderKey(),
                        run.getModelKey(),
                        null,
                        run.getAdapterVersion(),
                        true,
                        run.getCreatedAt())));

        populationRuns.findTop10ByExperimentIdOrderByCreatedAtDesc(experimentId).forEach(run ->
                options.add(new ResearchPaperDtos.SourceOption(
                        ResearchPaperSourceType.POPULATION_GROWTH,
                        run.getId(),
                        "Biology simulation - revision " + run.getExperimentRevision(),
                        run.getExperimentRevision(),
                        null,
                        run.getModelKey(),
                        run.getModelVersion(),
                        null,
                        false,
                        run.getCreatedAt())));

        universeRuns.findTop10ByExperimentIdOrderByCreatedAtDesc(experimentId).forEach(run ->
                options.add(new ResearchPaperDtos.SourceOption(
                        ResearchPaperSourceType.UNIVERSE_SIMULATION,
                        run.getId(),
                        "Universe simulation - revision " + run.getExperimentRevision(),
                        run.getExperimentRevision(),
                        null,
                        run.getModelKey(),
                        run.getModelVersion(),
                        null,
                        false,
                        run.getCreatedAt())));

        for (RobotDesign design : robotDesigns.findTop10ByProjectIdOrderByUpdatedAtDesc(projectId)) {
            for (RobotArmSimulationRun run : robotRuns.findTop5ByDesignIdOrderByCreatedAtDesc(design.getId())) {
                RobotDesignRevision revision = requireRobotRevision(design.getId(), run.getDesignRevision());
                options.add(new ResearchPaperDtos.SourceOption(
                        ResearchPaperSourceType.ROBOTICS_SIMULATION,
                        run.getId(),
                        "Robotics simulation - " + revision.getTitle()
                                + " (design revision " + run.getDesignRevision() + ")",
                        run.getDesignRevision(),
                        null,
                        run.getModelKey(),
                        run.getModelVersion(),
                        null,
                        false,
                        run.getCreatedAt()));
            }
        }

        options.sort(Comparator.comparing(
                ResearchPaperDtos.SourceOption::createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return List.copyOf(options);
    }

    @Transactional(readOnly = true)
    public List<ResearchPaperDtos.SourceSnapshot> resolveSources(
            UUID projectId,
            UUID experimentId,
            List<ResearchPaperDtos.SourceSelection> selections) {
        if (selections == null || selections.size() > MAX_SOURCES
                || selections.stream().anyMatch(selection -> selection == null
                        || selection.type() == null || selection.runId() == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Select no more than 12 valid saved results.");
        }
        Experiment experiment = requireExperiment(projectId, experimentId);
        Map<String, ResearchPaperDtos.SourceSnapshot> snapshots = new LinkedHashMap<>();
        for (ResearchPaperDtos.SourceSelection selection : selections) {
            String key = selection.type().name() + ":" + selection.runId();
            if (snapshots.containsKey(key)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A saved result was selected more than once.");
            }
            snapshots.put(key, resolveSource(projectId, experiment, selection));
        }
        return List.copyOf(snapshots.values());
    }

    private ResearchPaperDtos.SourceSnapshot resolveSource(
            UUID projectId,
            Experiment experiment,
            ResearchPaperDtos.SourceSelection selection) {
        return switch (selection.type()) {
            case SYNTHETIC_MEASUREMENTS -> measurementRuns
                    .findByIdAndExperimentId(selection.runId(), experiment.getId())
                    .map(this::snapshot)
                    .orElseThrow(() -> sourceNotFound(selection.type()));
            case POPULATION_GROWTH -> populationRuns
                    .findByIdAndExperimentId(selection.runId(), experiment.getId())
                    .map(this::snapshot)
                    .orElseThrow(() -> sourceNotFound(selection.type()));
            case UNIVERSE_SIMULATION -> universeRuns
                    .findByIdAndExperimentId(selection.runId(), experiment.getId())
                    .map(this::snapshot)
                    .orElseThrow(() -> sourceNotFound(selection.type()));
            case ROBOTICS_SIMULATION -> robotRuns.findById(selection.runId())
                    .flatMap(run -> robotDesigns.findByIdAndProjectId(run.getDesignId(), projectId)
                            .map(design -> snapshot(run, requireRobotRevision(
                                    design.getId(), run.getDesignRevision()))))
                    .orElseThrow(() -> sourceNotFound(selection.type()));
        };
    }

    private ResearchPaperDtos.SourceSnapshot snapshot(SyntheticMeasurementRun run) {
        SyntheticMeasurementProvider.GeneratedDataset dataset = run.getResults();
        List<String> headers = List.of("Variable", "Unit", "Type", "N", "Summary");
        List<List<String>> rows = new ArrayList<>();
        ResearchPaperDtos.FigureData figure = null;
        List<ResearchPaperDtos.FigurePoint> numericPoints = List.of();
        String numericName = null;
        String numericUnit = "";
        for (int column = 0; column < dataset.variables().size(); column++) {
            ExperimentSpecification.Variable variable = dataset.variables().get(column);
            List<Double> numbers = numericValues(dataset.observations(), column);
            if (numericName == null && !numbers.isEmpty()) {
                numericName = variable.name();
                numericUnit = variable.unit();
                numericPoints = new ArrayList<>();
                for (int index = 0; index < numbers.size(); index++) {
                    numericPoints.add(new ResearchPaperDtos.FigurePoint(index + 1, numbers.get(index)));
                }
            }
            if (!numbers.isEmpty()) {
                double mean = numbers.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                double minimum = numbers.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
                double maximum = numbers.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
                rows.add(List.of(
                        variable.name(),
                        variable.unit(),
                        "Numeric (synthetic)",
                        Integer.toString(numbers.size()),
                        "mean " + format(mean) + "; min " + format(minimum) + "; max " + format(maximum)));
            } else {
                Map<String, Integer> counts = new LinkedHashMap<>();
                for (List<String> observation : dataset.observations()) {
                    counts.merge(observation.get(column), 1, Integer::sum);
                }
                String frequencies = counts.entrySet().stream()
                        .map(entry -> entry.getKey() + " (" + entry.getValue() + ")")
                        .reduce((left, right) -> left + "; " + right)
                        .orElse("No values");
                rows.add(List.of(variable.name(), variable.unit(), "Categorical (synthetic)",
                        Integer.toString(dataset.observations().size()), frequencies));
            }
        }
        if (numericName != null) {
            figure = new ResearchPaperDtos.FigureData(
                    "Synthetic values by observation: " + numericName,
                    "Observation number",
                    numericName + unitSuffix(numericUnit),
                    List.of(new ResearchPaperDtos.FigureSeries(numericName, numericPoints)));
        }
        String summary = "Synthetic dataset with " + dataset.observations().size()
                + " rows; generated by " + run.getProviderKey() + " using " + run.getModelKey()
                + ". Descriptive summaries only; values are not real measurements or scientific evidence.";
        return new ResearchPaperDtos.SourceSnapshot(
                ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS,
                run.getId(),
                "Synthetic measurements",
                run.getExperimentRevision(),
                run.getProviderKey(),
                run.getModelKey(),
                null,
                run.getAdapterVersion(),
                true,
                run.getCreatedAt(),
                summary,
                markdownTable(headers, rows),
                figure);
    }

    private ResearchPaperDtos.SourceSnapshot snapshot(PopulationGrowthRun run) {
        LogisticPopulationGrowthModel.Output results = run.getResults();
        List<List<String>> rows = sampleRows(results.samples(), sample ->
                List.of(format(sample.timeDays()), format(sample.population()),
                        format(sample.growthRateIndividualsPerDay())));
        String summary = "Deterministic logistic population-growth simulation. Initial population "
                + format(run.getParameters().initialPopulation()) + ", carrying capacity "
                + format(run.getParameters().carryingCapacity()) + ", intrinsic growth rate "
                + format(run.getParameters().intrinsicGrowthRatePerDay()) + " per day, timestep "
                + format(run.getParameters().timeStepDays()) + " days. Final population "
                + format(results.finalPopulation())
                + ", change " + format(results.percentChange()) + "% over "
                + format(results.durationDays()) + " days. Model " + run.getModelKey()
                + " version " + run.getModelVersion()
                + ". No uncertainty intervals or stochastic variation are provided; these are calculated values, not observations. "
                + "The table reports up to eight evenly spaced samples; the figure uses up to 120.";
        ResearchPaperDtos.FigureData figure = figure(
                "Simulated population over time", "Time (days)", "Population",
                "Population", results.samples().stream()
                        .map(sample -> new ResearchPaperDtos.FigurePoint(
                                sample.timeDays(), sample.population())).toList());
        return new ResearchPaperDtos.SourceSnapshot(
                ResearchPaperSourceType.POPULATION_GROWTH,
                run.getId(),
                "Biology population-growth simulation",
                run.getExperimentRevision(),
                null,
                run.getModelKey(),
                run.getModelVersion(),
                null,
                false,
                run.getCreatedAt(),
                summary,
                markdownTable(
                        List.of("Time (days)", "Population", "Growth rate (individuals/day)"),
                        rows),
                figure);
    }

    private ResearchPaperDtos.SourceSnapshot snapshot(UniverseSimulationRun run) {
        UniverseNBodyModel.Output results = run.getResults();
        List<UniverseNBodyModel.Sample> samples = results.samples();
        UniverseNBodyModel.Sample first = samples.get(0);
        UniverseNBodyModel.Sample last = samples.get(samples.size() - 1);
        double energyChangePercent = first.totalEnergy() == 0.0
                ? Double.NaN
                : (last.totalEnergy() - first.totalEnergy()) / Math.abs(first.totalEnergy()) * 100.0;
        String energyChange = Double.isFinite(energyChangePercent) ? format(energyChangePercent) + "%" : "undefined";
        String bodyParameters = run.getParameters().bodies().stream()
                .map(body -> safeInline(body.name()) + " (mass " + format(body.massSolar())
                        + " solar masses; initial position " + format(body.positionXAu()) + ", "
                        + format(body.positionYAu()) + ", " + format(body.positionZAu()) + " AU; velocity "
                        + format(body.velocityXAuPerYear()) + ", " + format(body.velocityYAuPerYear())
                        + ", " + format(body.velocityZAuPerYear()) + " AU/year)")
                .reduce((left, right) -> left + "; " + right)
                .orElse("None");
        String summary = "Deterministic Newtonian N-body simulation with "
                + run.getParameters().bodies().size() + " point masses over "
                + format(run.getParameters().durationYears()) + " years, timestep "
                + format(run.getParameters().timeStepYears()) + " years. Initial bodies: "
                + bodyParameters + ". Model " + run.getModelKey()
                + " version " + run.getModelVersion() + ". Total energy changed by "
                + energyChange + " from first to last sample. This is not an astronomical observation or prediction; "
                + "the model omits relativistic effects and supplies no uncertainty interval. The table reports up to "
                + "eight evenly spaced samples; the figure uses up to 120.";
        ResearchPaperDtos.FigureData figure = figure(
                "Simulated total energy over time", "Time (years)", "Total energy (solar-mass AU^2/year^2)",
                "Total energy", samples.stream().map(sample -> new ResearchPaperDtos.FigurePoint(
                        sample.timeYears(), sample.totalEnergy())).toList());
        return new ResearchPaperDtos.SourceSnapshot(
                ResearchPaperSourceType.UNIVERSE_SIMULATION,
                run.getId(),
                "Universe N-body simulation",
                run.getExperimentRevision(),
                null,
                run.getModelKey(),
                run.getModelVersion(),
                null,
                false,
                run.getCreatedAt(),
                summary,
                markdownTable(
                        List.of("Time (years)", "Kinetic energy", "Potential energy", "Total energy"),
                        sampleRows(samples, sample -> List.of(
                                format(sample.timeYears()),
                                format(sample.kineticEnergy()),
                                format(sample.potentialEnergy()),
                                format(sample.totalEnergy())))),
                figure);
    }

    private ResearchPaperDtos.SourceSnapshot snapshot(
            RobotArmSimulationRun run,
            RobotDesignRevision designRevision) {
        RobotArmModel.Output results = run.getResults();
        ResearchPaperDtos.FigureData figure = new ResearchPaperDtos.FigureData(
                "Required joint torque over time",
                "Time (seconds)",
                "Required torque (N m)",
                List.of(
                        new ResearchPaperDtos.FigureSeries(
                                "Shoulder",
                                results.samples().stream().map(sample -> new ResearchPaperDtos.FigurePoint(
                                        sample.timeSeconds(), sample.requiredShoulderTorqueNm())).toList()),
                        new ResearchPaperDtos.FigureSeries(
                                "Elbow",
                                results.samples().stream().map(sample -> new ResearchPaperDtos.FigurePoint(
                                        sample.timeSeconds(), sample.requiredElbowTorqueNm())).toList())));
        RobotArmModel.SimulationRequest parameters = run.getParameters();
        RobotArmModel.DesignParameters design = designRevision.getParameters();
        String summary = "Kinematic pick-and-place simulation for robot design \""
                + designRevision.getTitle() + "\" (design revision " + run.getDesignRevision() + ") using "
                + run.getModelKey() + " version " + run.getModelVersion() + ". Design links "
                + format(design.upperArmLengthMm()) + " mm and " + format(design.forearmLengthMm())
                + " mm; torque ratings " + format(design.shoulderRatedTorqueNm()) + " and "
                + format(design.elbowRatedTorqueNm()) + " N m. Path from ("
                + format(parameters.start().xMm()) + ", " + format(parameters.start().zMm()) + ") mm to ("
                + format(parameters.end().xMm()) + ", " + format(parameters.end().zMm()) + ") mm with payload "
                + format(parameters.payloadKg()) + " kg over " + format(parameters.durationSeconds())
                + " seconds. Peak static shoulder torque "
                + format(results.peakShoulderTorqueNm()) + " N m; peak elbow torque "
                + format(results.peakElbowTorqueNm()) + " N m. Within configured torque ratings: "
                + results.torqueWithinRating() + ". This is a conceptual static-load/kinematics simulation, "
                + "not hardware validation or engineering certification. The table reports up to eight evenly spaced "
                + "samples; the figure uses up to 120.";
        return new ResearchPaperDtos.SourceSnapshot(
                ResearchPaperSourceType.ROBOTICS_SIMULATION,
                run.getId(),
                "Robotics simulation - " + designRevision.getTitle(),
                run.getDesignRevision(),
                null,
                run.getModelKey(),
                run.getModelVersion(),
                null,
                false,
                run.getCreatedAt(),
                summary,
                markdownTable(
                        List.of("Time (seconds)", "Shoulder angle (degrees)", "Elbow angle (degrees)",
                                "Shoulder torque (N m)", "Elbow torque (N m)"),
                        sampleRows(results.samples(), sample -> List.of(
                                format(sample.timeSeconds()),
                                format(sample.shoulderAngleDegrees()),
                                format(sample.elbowAngleDegrees()),
                                format(sample.requiredShoulderTorqueNm()),
                                format(sample.requiredElbowTorqueNm())))),
                figure);
    }

    private RobotDesignRevision requireRobotRevision(UUID designId, int revisionNumber) {
        return robotRevisions.findByDesignIdAndRevisionNumber(designId, revisionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Robot design revision not found."));
    }

    private Experiment requireExperiment(UUID projectId, UUID experimentId) {
        return experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found."));
    }

    private ResponseStatusException sourceNotFound(ResearchPaperSourceType type) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND, "The selected " + type.name().toLowerCase().replace('_', ' ') + " source was not found.");
    }

    private List<Double> numericValues(List<List<String>> observations, int column) {
        List<Double> numbers = new ArrayList<>();
        for (List<String> observation : observations) {
            try {
                double value = Double.parseDouble(observation.get(column));
                if (Double.isFinite(value)) numbers.add(value);
            } catch (NumberFormatException ignored) {
                // Non-numeric cells are represented by category counts in the result table.
            }
        }
        return List.copyOf(numbers);
    }

    private <T> List<List<String>> sampleRows(List<T> samples, java.util.function.Function<T, List<String>> row) {
        List<List<String>> rows = new ArrayList<>();
        for (int index : sampleIndices(samples.size(), 8)) rows.add(row.apply(samples.get(index)));
        return rows;
    }

    private List<Integer> sampleIndices(int size, int maximum) {
        if (size <= maximum) {
            List<Integer> indices = new ArrayList<>(size);
            for (int index = 0; index < size; index++) indices.add(index);
            return indices;
        }
        List<Integer> indices = new ArrayList<>(maximum);
        for (int index = 0; index < maximum; index++) {
            indices.add((int) Math.round((double) index * (size - 1) / (maximum - 1)));
        }
        return indices;
    }

    private ResearchPaperDtos.FigureData figure(
            String title,
            String xAxis,
            String yAxis,
            String seriesName,
            List<ResearchPaperDtos.FigurePoint> points) {
        return new ResearchPaperDtos.FigureData(
                title, xAxis, yAxis,
                List.of(new ResearchPaperDtos.FigureSeries(seriesName, downsample(points, 120))));
    }

    private List<ResearchPaperDtos.FigurePoint> downsample(
            List<ResearchPaperDtos.FigurePoint> points,
            int maximum) {
        if (points.size() <= maximum) return List.copyOf(points);
        List<ResearchPaperDtos.FigurePoint> selected = new ArrayList<>(maximum);
        for (int index : sampleIndices(points.size(), maximum)) selected.add(points.get(index));
        return List.copyOf(selected);
    }

    private String markdownTable(List<String> headers, List<List<String>> rows) {
        StringBuilder table = new StringBuilder("| ")
                .append(headers.stream().map(this::markdownCell).reduce((a, b) -> a + " | " + b).orElse(""))
                .append(" |\n|");
        for (int index = 0; index < headers.size(); index++) table.append("---|");
        table.append('\n');
        for (List<String> row : rows) {
            table.append("| ")
                    .append(row.stream().map(this::markdownCell).reduce((a, b) -> a + " | " + b).orElse(""))
                    .append(" |\n");
        }
        return table.toString();
    }

    private String markdownCell(String value) {
        return value.replace("\r", " ").replace("\n", " ").replace("|", "\\|");
    }

    private String unitSuffix(String unit) {
        return unit == null || unit.isBlank() ? "" : " (" + unit + ")";
    }

    private String safeInline(String value) {
        return value.replace("\r", " ").replace("\n", " ").replace("`", "'");
    }

    private String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.8g", value);
    }
}
