import { FormEvent, useEffect, useMemo, useState } from "react";
import {
  approveEvolutionRecommendation,
  branchExperiment,
  compareMeasurementRuns,
  dismissEvolutionRecommendation,
  EvolutionAvailability,
  EvolutionComparison,
  EvolutionHistory,
  EvolutionRecommendation,
  generateEvolutionRecommendations,
  getEvolutionAvailability,
  getEvolutionHistory,
  getEvolutionRecommendations,
} from "./lib/evolution";
import { listExperiments } from "./lib/api";
import type { Experiment } from "./lib/api";

type Props = {
  projectId: string;
  projectTitle: string;
  readOnly: boolean;
  onClose: () => void;
  onExperimentsChanged: (createdExperimentId?: string, created?: Experiment) => void;
};

function formatDate(value: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

export default function ExperimentEvolution({
  projectId,
  projectTitle,
  readOnly,
  onClose,
  onExperimentsChanged,
}: Props) {
  const [history, setHistory] = useState<EvolutionHistory | null>(null);
  const [branchableExperiments, setBranchableExperiments] = useState<Experiment[]>([]);
  const [availability, setAvailability] = useState<EvolutionAvailability | null>(null);
  const [recommendations, setRecommendations] = useState<EvolutionRecommendation[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [confirmExternalProcessing, setConfirmExternalProcessing] = useState(false);
  const [sourceExperimentId, setSourceExperimentId] = useState("");
  const [sourceRevisionNumber, setSourceRevisionNumber] = useState(1);
  const [branchTitle, setBranchTitle] = useState("");
  const [leftRunId, setLeftRunId] = useState("");
  const [rightRunId, setRightRunId] = useState("");
  const [comparison, setComparison] = useState<EvolutionComparison | null>(null);

  async function refresh() {
    const [nextHistory, nextRecommendations, nextExperiments] = await Promise.all([
      getEvolutionHistory(projectId),
      getEvolutionRecommendations(projectId),
      listExperiments(projectId),
    ]);
    setHistory(nextHistory);
    setRecommendations(nextRecommendations);
    setSourceExperimentId((current) =>
      nextExperiments.some((item) => item.id === current)
        ? current
        : nextExperiments[0]?.id ?? "",
    );
    setBranchableExperiments(nextExperiments);
    setSourceRevisionNumber((current) => {
      const selected = nextExperiments.find((item) => item.id === sourceExperimentId);
      return selected ? Math.min(current, selected.currentRevision) : 1;
    });
  }

  useEffect(() => {
    let active = true;
    Promise.all([
      getEvolutionAvailability(projectId),
      getEvolutionHistory(projectId),
      getEvolutionRecommendations(projectId),
      listExperiments(projectId),
    ])
      .then(([nextAvailability, nextHistory, nextRecommendations, nextExperiments]) => {
        if (!active) return;
        setAvailability(nextAvailability);
        setHistory(nextHistory);
        setRecommendations(nextRecommendations);
        setSourceExperimentId(nextExperiments[0]?.id ?? "");
        setBranchableExperiments(nextExperiments);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load experiment evolution.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [projectId]);

  const selectedSource = branchableExperiments.find((item) => item.id === sourceExperimentId) ?? null;
  const availableRuns = useMemo(
    () => (history?.experiments ?? []).flatMap((experiment) =>
      experiment.recentMeasurements.map((run) => ({
        ...run,
        label: `${experiment.title} · rev ${run.experimentRevision} · ${formatDate(run.createdAt)}`,
      })),
    ),
    [history],
  );
  const pendingRecommendations = recommendations.filter((item) => item.status === "PENDING");

  async function handleGenerateRecommendations() {
    if (!confirmExternalProcessing || readOnly) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const generated = await generateEvolutionRecommendations(projectId);
      setRecommendations((current) => [...generated, ...current]);
      setConfirmExternalProcessing(false);
      setNotice(`${generated.length} follow-up suggestion${generated.length === 1 ? "" : "s"} created.`);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't generate follow-up suggestions.");
    } finally {
      setBusy(false);
    }
  }

  async function handleApprove(recommendation: EvolutionRecommendation) {
    if (readOnly || !window.confirm(`Approve this suggestion and create “${recommendation.title}” as a new branch?`)) {
      return;
    }
    setBusy(true);
    setError("");
    try {
      const approved = await approveEvolutionRecommendation(projectId, recommendation.id);
      setRecommendations((current) => current.map((item) => item.id === approved.id ? approved : item));
      setNotice("Suggestion approved. A new experiment branch was created.");
      if (approved.branchExperimentId) onExperimentsChanged(approved.branchExperimentId);
      try {
        await refresh();
      } catch (reason) {
        setError(reason instanceof Error
          ? `Suggestion approved, but the history couldn't refresh: ${reason.message}`
          : "Suggestion approved, but the history couldn't refresh.");
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't approve the suggestion.");
    } finally {
      setBusy(false);
    }
  }

  async function handleDismiss(recommendation: EvolutionRecommendation) {
    if (readOnly) return;
    setBusy(true);
    setError("");
    try {
      const updated = await dismissEvolutionRecommendation(projectId, recommendation.id);
      setRecommendations((current) => current.map((item) => item.id === updated.id ? updated : item));
      setNotice("Suggestion dismissed.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't dismiss the suggestion.");
    } finally {
      setBusy(false);
    }
  }

  async function handleBranch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedSource || readOnly) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const created = await branchExperiment(
        projectId,
        selectedSource.id,
        sourceRevisionNumber,
        branchTitle.trim() || `${selectedSource.title} (branch)`,
      );
      onExperimentsChanged(created.experiment.id, created.experiment);
      setNotice(`Created a branch from revision ${created.lineage.sourceRevisionNumber}.`);
      try {
        await refresh();
      } catch (reason) {
        setError(reason instanceof Error
          ? `Branch created, but the history couldn't refresh: ${reason.message}`
          : "Branch created, but the history couldn't refresh.");
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't branch the experiment.");
    } finally {
      setBusy(false);
    }
  }

  async function handleCompare() {
    setBusy(true);
    setError("");
    setComparison(null);
    try {
      setComparison(await compareMeasurementRuns(projectId, leftRunId, rightRunId));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't compare these results.");
    } finally {
      setBusy(false);
    }
  }

  if (loading) {
    return <p className="py-12 text-center text-sm text-moss">Analyzing project history…</p>;
  }

  return (
    <section className="space-y-8" aria-labelledby="evolution-title">
      <header className="flex flex-wrap items-start justify-between gap-4 border-b border-ink/10 pb-5">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Phase 6 · Experiment evolution</p>
          <h2 id="evolution-title" className="mt-2 text-2xl font-semibold text-ink">{projectTitle}</h2>
          <p className="mt-2 max-w-3xl text-sm leading-6 text-moss">
            Review project history, compare saved synthetic results, branch an earlier revision, and choose whether to
            approve Gemini's follow-up suggestions.
          </p>
        </div>
        <button type="button" className="rounded-full border border-ink/20 px-4 py-2 text-sm" onClick={onClose}>
          Close
        </button>
      </header>

      {error && <p role="alert" className="rounded-xl bg-red-50 px-4 py-3 text-sm text-red-800">{error}</p>}
      {notice && <p role="status" className="rounded-xl bg-moss/10 px-4 py-3 text-sm text-ink">{notice}</p>}
      {history?.truncated && (
        <p className="rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-900">
          History view includes the 10 most recently updated experiments. Suggestions use this bounded history.
        </p>
      )}

      <div className="grid gap-6 xl:grid-cols-2">
        <section className="rounded-2xl border border-ink/10 bg-white p-5">
          <h3 className="text-lg font-semibold text-ink">Project history</h3>
          <p className="mt-1 text-sm text-moss">Up to 10 experiments and two recent saved result sets per experiment.</p>
          <div className="mt-4 space-y-3">
            {(history?.experiments ?? []).map((experiment) => (
              <article key={experiment.id} className="rounded-xl bg-paper p-4">
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <h4 className="font-semibold text-ink">{experiment.title}</h4>
                  <span className="text-xs text-moss">Revision {experiment.currentRevision} · {experiment.specification.domain}</span>
                </div>
                <p className="mt-2 text-sm text-ink">{experiment.specification.researchQuestion}</p>
                <div className="mt-3 flex flex-wrap gap-2">
                  {experiment.recentMeasurements.map((run) => (
                    <span key={run.runId} className="rounded-full bg-white px-3 py-1 text-xs text-moss">
                      {run.observationCount} synthetic rows · rev {run.experimentRevision} · {formatDate(run.createdAt)}
                    </span>
                  ))}
                </div>
              </article>
            ))}
            {!history?.experiments.length && <p className="py-5 text-sm text-moss">No experiments in this project yet.</p>}
          </div>
          {history?.branches.length ? (
            <div className="mt-5 border-t border-ink/10 pt-4">
              <h4 className="text-sm font-semibold text-ink">Branch lineage</h4>
              <ul className="mt-2 space-y-2 text-sm text-moss">
                {history.branches.map((branch) => (
                  <li key={branch.branchExperimentId}>
                    Experiment {branch.branchExperimentId.slice(0, 8)} branched from revision {branch.sourceRevisionNumber}
                    <span className="ml-1">on {formatDate(branch.createdAt)}</span>
                  </li>
                ))}
              </ul>
            </div>
          ) : null}
        </section>

        <div className="space-y-6">
          <section className="rounded-2xl border border-ink/10 bg-white p-5">
            <h3 className="text-lg font-semibold text-ink">Branch an experiment</h3>
            <p className="mt-1 text-sm text-moss">
              Creates a separate experiment copied from the selected immutable revision. The source remains unchanged.
            </p>
            <form className="mt-4 space-y-3" onSubmit={handleBranch}>
              <label className="block text-sm font-medium text-ink">
                Source experiment
                <select
                  className="mt-1 w-full rounded-lg border border-ink/20 bg-white px-3 py-2"
                  value={sourceExperimentId}
                  onChange={(event) => {
                    setSourceExperimentId(event.target.value);
                    setSourceRevisionNumber(1);
                  }}
                  required
                >
                  {branchableExperiments.map((item) => <option key={item.id} value={item.id}>{item.title}</option>)}
                </select>
              </label>
              <label className="block text-sm font-medium text-ink">
                Source revision
                <select
                  className="mt-1 w-full rounded-lg border border-ink/20 bg-white px-3 py-2"
                  value={sourceRevisionNumber}
                  onChange={(event) => setSourceRevisionNumber(Number(event.target.value))}
                  disabled={!selectedSource}
                >
                  {Array.from({ length: selectedSource?.currentRevision ?? 0 }, (_, index) => index + 1)
                    .reverse()
                    .map((version) => <option key={version} value={version}>Revision {version}</option>)}
                </select>
              </label>
              <label className="block text-sm font-medium text-ink">
                New experiment title
                <input
                  className="mt-1 w-full rounded-lg border border-ink/20 px-3 py-2"
                  value={branchTitle}
                  maxLength={120}
                  onChange={(event) => setBranchTitle(event.target.value)}
                  placeholder={selectedSource ? `${selectedSource.title} (branch)` : "Follow-up experiment"}
                />
              </label>
              <button
                type="submit"
                disabled={busy || readOnly || !selectedSource}
                className="rounded-full bg-ink px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                Create branch
              </button>
            </form>
          </section>

          <section className="rounded-2xl border border-ink/10 bg-white p-5">
            <h3 className="text-lg font-semibold text-ink">Compare saved results</h3>
            <p className="mt-1 text-sm text-moss">Compare means for matching numeric variables in two saved datasets.</p>
            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              <label className="text-sm font-medium text-ink">
                First result
                <select className="mt-1 w-full rounded-lg border border-ink/20 bg-white px-3 py-2" value={leftRunId} onChange={(event) => setLeftRunId(event.target.value)}>
                  <option value="">Select a result</option>
                  {availableRuns.map((run) => <option key={run.runId} value={run.runId}>{run.label}</option>)}
                </select>
              </label>
              <label className="text-sm font-medium text-ink">
                Second result
                <select className="mt-1 w-full rounded-lg border border-ink/20 bg-white px-3 py-2" value={rightRunId} onChange={(event) => setRightRunId(event.target.value)}>
                  <option value="">Select a result</option>
                  {availableRuns.map((run) => <option key={run.runId} value={run.runId}>{run.label}</option>)}
                </select>
              </label>
            </div>
            <button
              type="button"
              onClick={handleCompare}
              disabled={busy || !leftRunId || !rightRunId || leftRunId === rightRunId}
              className="mt-3 rounded-full border border-ink/20 px-4 py-2 text-sm font-semibold text-ink disabled:opacity-50"
            >
              Compare results
            </button>
            {comparison && (
              <div className="mt-4 overflow-x-auto">
                <p className="mb-3 text-xs text-amber-800">{comparison.warning}</p>
                <table className="w-full text-left text-sm">
                  <thead><tr className="border-b border-ink/10 text-xs text-moss">
                    <th className="py-2 pr-3">Variable</th><th className="py-2 pr-3">First mean</th>
                    <th className="py-2 pr-3">Second mean</th><th className="py-2">Difference</th>
                  </tr></thead>
                  <tbody>{comparison.variables.map((item) => (
                    <tr key={`${item.name}:${item.unit}`} className="border-b border-ink/5">
                      <td className="py-2 pr-3">{item.name} {item.unit && `(${item.unit})`}</td>
                      <td className="py-2 pr-3">{item.leftMean.toPrecision(5)}</td>
                      <td className="py-2 pr-3">{item.rightMean.toPrecision(5)}</td>
                      <td className="py-2">{item.meanDifference.toPrecision(5)}{item.percentDifference === null ? "" : ` (${item.percentDifference.toFixed(1)}%)`}</td>
                    </tr>
                  ))}</tbody>
                </table>
                <p className="mt-2 text-xs text-moss">
                  Rows: {comparison.leftObservationCount} vs {comparison.rightObservationCount}. Descriptive comparison only; no significance test is performed.
                </p>
              </div>
            )}
          </section>
        </div>
      </div>

      <section className="rounded-2xl border border-ink/10 bg-white p-5">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h3 className="text-lg font-semibold text-ink">AI follow-up suggestions</h3>
            <p className="mt-1 max-w-3xl text-sm leading-6 text-moss">
              {availability?.message ?? "Checking recommendation availability…"} Suggestions are untrusted drafts;
              review them before approving and creating a new experiment branch.
            </p>
          </div>
          {pendingRecommendations.length > 0 && (
            <span className="rounded-full bg-paper px-3 py-1 text-xs text-moss">{pendingRecommendations.length} pending</span>
          )}
        </div>
        {!readOnly && (
          <div className="mt-4 rounded-xl bg-paper p-4">
            <label className="flex items-start gap-3 text-sm leading-5 text-ink">
              <input
                type="checkbox"
                className="mt-1"
                checked={confirmExternalProcessing}
                onChange={(event) => setConfirmExternalProcessing(event.target.checked)}
              />
              <span>
                I agree to send the latest 10 experiment plans and up to two recent numeric result summaries per plan to
                Google Gemini to generate follow-up suggestions. Raw measurement rows and account details are not sent.
              </span>
            </label>
            <button
              type="button"
              onClick={handleGenerateRecommendations}
              disabled={!availability?.available || !confirmExternalProcessing || busy || !history?.experiments.length}
              className="mt-3 rounded-full bg-ink px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
            >
              Generate suggestions
            </button>
          </div>
        )}
        <div className="mt-4 grid gap-3 md:grid-cols-2">
          {recommendations.map((recommendation) => (
            <article key={recommendation.id} className="rounded-xl border border-ink/10 p-4">
              <div className="flex items-start justify-between gap-3">
                <h4 className="font-semibold text-ink">{recommendation.title}</h4>
                <span className="shrink-0 rounded-full bg-paper px-2 py-1 text-xs text-moss">{recommendation.status.toLowerCase()}</span>
              </div>
              <p className="mt-2 text-sm text-moss">{recommendation.rationale}</p>
              <p className="mt-2 text-xs text-moss">{recommendation.providerKey} · {recommendation.modelKey}</p>
              <p className="mt-3 text-sm font-medium text-ink">{recommendation.proposedSpecification.researchQuestion}</p>
              <p className="mt-2 text-xs text-moss">
                {recommendation.proposedSpecification.domain} · {recommendation.proposedSpecification.variables
                  .map((variable) => `${variable.role.toLowerCase()}: ${variable.name}${variable.unit ? ` (${variable.unit})` : ""}`)
                  .join(" · ")}
              </p>
              {recommendation.proposedSpecification.hypothesis && (
                <p className="mt-2 text-sm text-ink">
                  <span className="font-medium">Hypothesis:</span> {recommendation.proposedSpecification.hypothesis}
                </p>
              )}
              {recommendation.proposedSpecification.methodology && (
                <p className="mt-2 text-sm text-ink">
                  <span className="font-medium">Method:</span> {recommendation.proposedSpecification.methodology}
                </p>
              )}
              <p className="mt-2 text-xs text-moss">
                Source: {branchableExperiments.find((item) => item.id === recommendation.sourceExperimentId)?.title
                  ?? recommendation.sourceExperimentId.slice(0, 8)}
                {" "}revision {recommendation.sourceRevisionNumber} · created {formatDate(recommendation.createdAt)}
              </p>
              {recommendation.status === "PENDING" && !readOnly && (
                <div className="mt-4 flex flex-wrap gap-2">
                  <button type="button" onClick={() => handleApprove(recommendation)} disabled={busy} className="rounded-full bg-ink px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">
                    Review & approve branch
                  </button>
                  <button type="button" onClick={() => handleDismiss(recommendation)} disabled={busy} className="rounded-full border border-ink/20 px-3 py-2 text-xs disabled:opacity-50">
                    Dismiss
                  </button>
                </div>
              )}
            </article>
          ))}
          {!recommendations.length && (
            <p className="py-4 text-sm text-moss">No suggestions yet. Generate them only when you choose to share the bounded history summary.</p>
          )}
        </div>
      </section>
    </section>
  );
}
