import { FormEvent, useEffect, useState } from "react";
import {
  generateSyntheticMeasurements,
  getMeasurementGenerationAvailability,
  getSyntheticMeasurementRun,
  listSyntheticMeasurementRuns,
  MeasurementGenerationAvailability,
  SyntheticMeasurementRun,
  SyntheticMeasurementRunSummary,
} from "./lib/api";

type Props = {
  projectId: string;
  experimentId: string;
  experimentRevision: number;
  readOnly: boolean;
};

function formatDate(value: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

export default function SyntheticMeasurements({
  projectId,
  experimentId,
  experimentRevision,
  readOnly,
}: Props) {
  const [availability, setAvailability] = useState<MeasurementGenerationAvailability | null>(null);
  const [history, setHistory] = useState<SyntheticMeasurementRunSummary[]>([]);
  const [selectedRun, setSelectedRun] = useState<SyntheticMeasurementRun | null>(null);
  const [loading, setLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [observationCount, setObservationCount] = useState(20);
  const [confirmExternalProcessing, setConfirmExternalProcessing] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    setLoading(true);
    setAvailability(null);
    setHistory([]);
    setSelectedRun(null);
    setError("");

    Promise.all([
      getMeasurementGenerationAvailability(projectId, experimentId),
      listSyntheticMeasurementRuns(projectId, experimentId),
    ])
      .then(([status, runs]) => {
        if (!active) return;
        setAvailability(status);
        setHistory(runs);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load synthetic measurement tools.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [projectId, experimentId]);

  async function handleGenerate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setGenerating(true);
    setError("");
    try {
      const run = await generateSyntheticMeasurements(projectId, experimentId, {
        observationCount,
        confirmExternalProcessing,
      });
      setSelectedRun(run);
      try {
        setHistory(await listSyntheticMeasurementRuns(projectId, experimentId));
      } catch (reason: unknown) {
        const detail = reason instanceof Error ? ` ${reason.message}` : "";
        setError(`The synthetic dataset was saved, but its history could not be refreshed.${detail}`);
      }
    } catch (reason: unknown) {
      setError(reason instanceof Error ? reason.message : "Synthetic measurements could not be generated.");
    } finally {
      setGenerating(false);
    }
  }

  async function openRun(runId: string) {
    setError("");
    try {
      setSelectedRun(await getSyntheticMeasurementRun(projectId, experimentId, runId));
    } catch (reason: unknown) {
      setError(reason instanceof Error ? reason.message : "Couldn't load this saved dataset.");
    }
  }

  return (
    <section className="mt-8 rounded-3xl border border-[#dce5d8] bg-white p-6 shadow-card sm:p-8">
      <div>
        <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Phase 5 · AI-generated measurements</p>
        <h2 className="mt-3 text-2xl font-semibold tracking-tight text-ink">Synthetic measurement datasets</h2>
        <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">
          Generate clearly labeled synthetic values from this experiment plan. These are not real observations or
          scientific evidence, and each saved dataset is linked to its source revision.
        </p>
      </div>

      <div className="mt-5 rounded-2xl bg-amber-50 px-5 py-4 text-sm leading-6 text-amber-900">
        AI-generated values are synthetic and must not be presented as collected experimental data.
      </div>

      {error && (
        <p className="mt-5 rounded-xl bg-rose-50 px-4 py-3 text-sm text-rose-800" role="alert">
          {error}
        </p>
      )}

      {loading ? (
        <p className="mt-6 text-sm text-slate-500">Loading measurement tools…</p>
      ) : (
        <>
          {availability && (
            <p className="mt-5 rounded-xl bg-paper px-4 py-3 text-sm text-slate-700" role="status">
              {availability.message}
            </p>
          )}

          {availability?.available && (
            <form className="mt-5 flex flex-wrap items-end gap-4" onSubmit={handleGenerate}>
              <label className="field-label w-40">
                Observation rows
                <input
                  className="field-input"
                  max={100}
                  min={1}
                  onChange={(event) => setObservationCount(Number(event.target.value))}
                  required
                  type="number"
                  value={observationCount}
                />
              </label>
              {availability.requiresExternalProcessingConsent && (
                <label className="flex max-w-xl items-start gap-2 pb-3 text-sm leading-5 text-slate-700">
                  <input
                    checked={confirmExternalProcessing}
                    className="mt-1"
                    onChange={(event) => setConfirmExternalProcessing(event.target.checked)}
                    required
                    type="checkbox"
                  />
                  I agree to send this experiment plan to the configured external provider for synthetic generation.
                </label>
              )}
              <button
                className="button-primary"
                disabled={readOnly || generating}
                type="submit"
              >
                {generating ? "Generating…" : `Generate for revision ${experimentRevision}`}
              </button>
            </form>
          )}

          {readOnly && (
            <p className="mt-5 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
              This project is archived. Existing datasets remain available, but new generation is disabled.
            </p>
          )}

          <div className="mt-6 grid gap-5 lg:grid-cols-[minmax(0,1fr)_18rem]">
            <div className="min-w-0">
              {selectedRun ? (
                <div>
                  <p className="text-xs font-semibold uppercase tracking-[0.16em] text-moss">
                    Synthetic · revision {selectedRun.experimentRevision} · {selectedRun.providerKey}:{selectedRun.modelKey}
                  </p>
                  <p className="mt-2 text-sm text-slate-600">{selectedRun.warning}</p>
                  <div className="mt-4 overflow-x-auto rounded-xl border border-[#e2e8e1]">
                    <table className="min-w-full text-left text-sm">
                      <thead className="bg-paper text-xs text-slate-600">
                        <tr>
                          {selectedRun.results.variables.map((variable) => (
                            <th className="px-3 py-2 font-semibold" key={variable.name}>
                              {variable.name}{variable.unit ? ` (${variable.unit})` : ""}
                            </th>
                          ))}
                        </tr>
                      </thead>
                      <tbody>
                        {selectedRun.results.observations.map((row, rowIndex) => (
                          <tr className="border-t border-[#e2e8e1]" key={rowIndex}>
                            {row.map((value, columnIndex) => (
                              <td className="px-3 py-2 text-slate-700" key={columnIndex}>{value}</td>
                            ))}
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              ) : (
                <p className="rounded-xl bg-paper px-4 py-3 text-sm text-slate-600">
                  Select a saved dataset to inspect its synthetic values.
                </p>
              )}
            </div>

            <aside className="rounded-2xl bg-paper p-4">
              <h3 className="text-sm font-semibold text-ink">Saved datasets</h3>
              {history.length === 0 ? (
                <p className="mt-3 text-sm text-slate-500">No synthetic datasets have been saved.</p>
              ) : (
                <ul className="mt-3 space-y-2">
                  {history.map((run) => (
                    <li key={run.id}>
                      <button
                        className="w-full rounded-xl bg-white px-3 py-2 text-left text-sm hover:bg-lime/20"
                        onClick={() => void openRun(run.id)}
                        type="button"
                      >
                        <span className="block font-medium text-ink">
                          {run.observationCount} rows · revision {run.experimentRevision}
                        </span>
                        <span className="mt-1 block text-xs text-slate-500">{formatDate(run.createdAt)}</span>
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </aside>
          </div>
        </>
      )}
    </section>
  );
}
