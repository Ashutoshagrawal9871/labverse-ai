import { FormEvent, ReactNode, useEffect, useState } from "react";
import {
  getPopulationGrowthRun,
  listPopulationGrowthRuns,
  PopulationGrowthParameters,
  PopulationGrowthRun,
  PopulationGrowthRunSummary,
  PopulationGrowthSample,
  runPopulationGrowth,
} from "./lib/api";

type Props = {
  projectId: string;
  experimentId: string;
  experimentRevision: number;
  readOnly: boolean;
};

const initialParameters: PopulationGrowthParameters = {
  initialPopulation: 100,
  carryingCapacity: 1000,
  intrinsicGrowthRatePerDay: 0.2,
  durationDays: 60,
  timeStepDays: 1,
};

function number(value: number, digits = 2): string {
  return new Intl.NumberFormat(undefined, { maximumFractionDigits: digits }).format(value);
}

export default function BiologyPopulationGrowth({
  projectId,
  experimentId,
  experimentRevision,
  readOnly,
}: Props) {
  const [history, setHistory] = useState<PopulationGrowthRunSummary[]>([]);
  const [selectedRun, setSelectedRun] = useState<PopulationGrowthRun | null>(null);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    setLoading(true);
    setHistory([]);
    setSelectedRun(null);
    setError("");
    listPopulationGrowthRuns(projectId, experimentId)
      .then((result) => {
        if (active) setHistory(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load population-growth history.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [projectId, experimentId]);

  async function handleRun(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const parameters: PopulationGrowthParameters = {
      initialPopulation: Number(form.get("initialPopulation")),
      carryingCapacity: Number(form.get("carryingCapacity")),
      intrinsicGrowthRatePerDay: Number(form.get("intrinsicGrowthRatePerDay")),
      durationDays: Number(form.get("durationDays")),
      timeStepDays: Number(form.get("timeStepDays")),
    };
    if (parameters.carryingCapacity <= parameters.initialPopulation) {
      setError("Carrying capacity must be greater than the initial population.");
      return;
    }

    setRunning(true);
    setError("");
    try {
      const run = await runPopulationGrowth(projectId, experimentId, parameters);
      setSelectedRun(run);
      try {
        setHistory(await listPopulationGrowthRuns(projectId, experimentId));
      } catch (reason: unknown) {
        const detail = reason instanceof Error ? ` ${reason.message}` : "";
        setError(`The run was saved, but its history could not be refreshed.${detail}`);
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "The population-growth run could not be completed.");
    } finally {
      setRunning(false);
    }
  }

  async function openRun(runId: string) {
    setError("");
    try {
      setSelectedRun(await getPopulationGrowthRun(projectId, experimentId, runId));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't load this saved run.");
    }
  }

  return (
    <section className="mt-8 rounded-3xl border border-[#dce5d8] bg-white p-6 shadow-card sm:p-8">
      <div className="flex flex-wrap items-start justify-between gap-5">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Phase 3 · Biology model</p>
          <h2 className="mt-3 text-2xl font-semibold tracking-tight text-ink">Logistic population growth</h2>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">
            Explore a deterministic single-population growth trajectory. Each run is saved against experiment revision{" "}
            {experimentRevision}.
          </p>
        </div>
        <span className="rounded-full bg-lime/40 px-3 py-1 text-xs font-medium text-moss">Model v1.0.0</span>
      </div>

      <div className="mt-6 rounded-2xl bg-paper px-5 py-4">
        <p className="font-mono text-sm text-ink">dN/dt = rN(1 − N/K)</p>
        <p className="mt-2 text-xs leading-5 text-slate-600">
          This logistic model represents resource-limited growth in a closed population. Its trajectory is calculated
          from the stated parameters; it is not observed data or a prediction for a particular species.
        </p>
      </div>

      {readOnly ? (
        <p className="mt-6 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
          This project is archived. Existing runs remain available, but new population-growth runs are disabled.
        </p>
      ) : (
        <form className="mt-7" onSubmit={handleRun}>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <ParameterField
              label="Initial population (individuals)"
              name="initialPopulation"
              min="1"
              max="1000000000"
              step="1"
              value={initialParameters.initialPopulation}
            />
            <ParameterField
              label="Carrying capacity (individuals)"
              name="carryingCapacity"
              min="2"
              max="1000000000000"
              step="1"
              value={initialParameters.carryingCapacity}
            />
            <ParameterField
              label="Intrinsic growth rate (per day)"
              name="intrinsicGrowthRatePerDay"
              min="0"
              max="2"
              step="0.01"
              value={initialParameters.intrinsicGrowthRatePerDay}
            />
            <ParameterField
              label="Duration (days)"
              name="durationDays"
              min="0.1"
              max="3650"
              step="0.1"
              value={initialParameters.durationDays}
            />
            <ParameterField
              label="Timestep (days)"
              name="timeStepDays"
              min="0.1"
              max="30"
              step="0.1"
              value={initialParameters.timeStepDays}
            />
          </div>
          <div className="mt-5 flex flex-wrap items-center gap-4">
            <button className="button-primary" disabled={running} type="submit">
              {running ? "Calculating…" : "Run population model"}
            </button>
            <p className="text-xs text-slate-500">Maximum 5,000 time intervals per run.</p>
          </div>
        </form>
      )}

      {error && (
        <p aria-live="polite" className="mt-5 rounded-xl border border-red-200 bg-white px-4 py-3 text-sm text-red-700">
          {error}
        </p>
      )}

      {selectedRun && <RunResults run={selectedRun} />}

      <div className="mt-8 border-t border-[#e7ece5] pt-6">
        <div className="flex items-center justify-between gap-4">
          <h3 className="font-semibold text-ink">Saved runs</h3>
          <span className="text-xs text-slate-500">
            {loading ? "Loading…" : `${history.length} run${history.length === 1 ? "" : "s"}`}
          </span>
        </div>
        {history.length === 0 && !loading ? (
          <p className="mt-3 rounded-xl bg-paper px-4 py-3 text-sm text-slate-500">
            No saved runs yet. Set the population parameters and run the model to create the first result.
          </p>
        ) : (
          <ul className="mt-3 grid gap-2 sm:grid-cols-2 xl:grid-cols-3">
            {history.map((run) => (
              <li key={run.id}>
                <button
                  aria-current={selectedRun?.id === run.id ? "true" : undefined}
                  className="w-full rounded-xl border border-[#e4eae2] px-4 py-3 text-left transition hover:border-moss/40 hover:bg-paper"
                  onClick={() => void openRun(run.id)}
                >
                  <span className="block text-sm font-medium text-ink">
                    Revision {run.experimentRevision} · {formatDate(run.createdAt)}
                  </span>
                  <span className="mt-1 block text-xs text-slate-500">
                    {number(run.initialPopulation, 0)} → {number(run.finalPopulation)} individuals ·{" "}
                    {number(run.durationDays, 1)} days
                  </span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}

function ParameterField({
  label,
  name,
  min,
  max,
  step,
  value,
}: {
  label: string;
  name: keyof PopulationGrowthParameters;
  min: string;
  max: string;
  step: string;
  value: number;
}) {
  return (
    <label className="field-label">
      {label}
      <input
        className="field-input"
        defaultValue={value}
        max={max}
        min={min}
        name={name}
        required
        step={step}
        type="number"
      />
    </label>
  );
}

function RunResults({ run }: { run: PopulationGrowthRun }) {
  const { results } = run;
  return (
    <div className="mt-8 border-t border-[#e7ece5] pt-7">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Calculated trajectory</p>
          <h3 className="mt-2 text-xl font-semibold text-ink">Run from experiment revision {run.experimentRevision}</h3>
        </div>
        <span className="text-xs text-slate-500">
          Saved {formatDate(run.createdAt)} · {run.modelKey} {run.modelVersion}
        </span>
      </div>
      <dl className="mt-5 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Metric label="Initial population" value={`${number(results.initialPopulation, 0)} individuals`} />
        <Metric label="Final population" value={`${number(results.finalPopulation)} individuals`} />
        <Metric label="Change over run" value={`${number(results.percentChange)}%`} />
        <Metric
          label="Final growth rate"
          value={`${number(results.finalGrowthRateIndividualsPerDay)} individuals/day`}
        />
      </dl>
      <div className="mt-5 grid gap-4 lg:grid-cols-2">
        <TimeSeriesChart
          color="#315b49"
          label="Population"
          samples={results.samples}
          unit="individuals"
          value={(sample) => sample.population}
        />
        <TimeSeriesChart
          color="#a56836"
          label="Instantaneous growth rate"
          samples={results.samples}
          unit="individuals/day"
          value={(sample) => sample.growthRateIndividualsPerDay}
        />
      </div>
      <div className="mt-5 rounded-2xl border border-[#e5ebe3] p-5">
        <h4 className="text-sm font-semibold text-ink">Model assumptions and limits</h4>
        <ul className="mt-3 list-disc space-y-2 pl-5 text-xs leading-5 text-slate-600">
          <li>One closed population with a constant intrinsic growth rate and fixed carrying capacity.</li>
          <li>Resource limitation is represented by the logistic term; the model has no age or spatial structure.</li>
          <li>Migration, predation, species interactions, environmental variation, and stochastic effects are not modeled.</li>
          <li>Population values are continuous deterministic abundances, not measured individual counts.</li>
        </ul>
      </div>
    </div>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-2xl bg-paper p-4">
      <dt className="text-xs text-slate-500">{label}</dt>
      <dd className="mt-2 text-lg font-semibold text-ink">{value}</dd>
    </div>
  );
}

function TimeSeriesChart({
  color,
  label,
  samples,
  unit,
  value,
}: {
  color: string;
  label: string;
  samples: PopulationGrowthSample[];
  unit: string;
  value: (sample: PopulationGrowthSample) => number;
}) {
  const values = samples.map(value);
  const { min, max } = bounds(values);
  const polyline = samples.map((sample, index) => {
    const x = chartX(sample.timeDays, samples[0].timeDays, samples[samples.length - 1].timeDays);
    const y = chartY(values[index], min, max);
    return `${x.toFixed(2)},${y.toFixed(2)}`;
  }).join(" ");

  return (
    <div className="rounded-2xl border border-[#e5ebe3] p-4">
      <h4 className="text-sm font-medium text-ink">{label} over time</h4>
      <ChartFrame label={`${label} over time`}>
        <polyline fill="none" points={polyline} stroke={color} strokeLinejoin="round" strokeWidth="2" />
      </ChartFrame>
      <ChartAxisLabels
        min={min}
        max={max}
        start={samples[0].timeDays}
        end={samples[samples.length - 1].timeDays}
        unit={unit}
      />
    </div>
  );
}

function ChartFrame({ children, label }: { children: ReactNode; label: string }) {
  return (
    <svg aria-label={label} className="mt-3 w-full" role="img" viewBox="0 0 640 220">
      <line stroke="#dce5d8" x1="44" x2="624" y1="16" y2="16" />
      <line stroke="#dce5d8" x1="44" x2="624" y1="188" y2="188" />
      <line stroke="#dce5d8" x1="44" x2="44" y1="16" y2="188" />
      {children}
    </svg>
  );
}

function ChartAxisLabels({
  min,
  max,
  start,
  end,
  unit,
}: {
  min: number;
  max: number;
  start: number;
  end: number;
  unit: string;
}) {
  return (
    <div className="flex justify-between pl-11 text-[10px] text-slate-500">
      <span>{number(min)} {unit}</span>
      <span>{number(start, 1)}–{number(end, 1)} days</span>
      <span>{number(max)} {unit}</span>
    </div>
  );
}

function bounds(values: number[]) {
  let min = Math.min(...values);
  let max = Math.max(...values);
  if (min === max) {
    const padding = Math.max(Math.abs(min) * 0.1, 0.01);
    min -= padding;
    max += padding;
  } else {
    const padding = (max - min) * 0.05;
    min -= padding;
    max += padding;
  }
  return { min, max };
}

function chartX(time: number, start: number, end: number): number {
  return 44 + (time - start) / (end - start || 1) * 580;
}

function chartY(value: number, min: number, max: number): number {
  return 188 - (value - min) / (max - min) * 172;
}

function formatDate(value: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}
