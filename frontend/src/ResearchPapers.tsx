import { FormEvent, useEffect, useState } from "react";
import {
  createResearchPaperDraft,
  generateResearchPaperDraft,
  getResearchPaperDraft,
  getResearchPaperGenerationAvailability,
  getResearchPaperRevisions,
  listResearchPaperDrafts,
  listResearchPaperSources,
  ResearchPaperDraft,
  ResearchPaperDraftSummary,
  ResearchPaperFigure,
  ResearchPaperGenerationAvailability,
  ResearchPaperRevision,
  ResearchPaperSourceOption,
  ResearchPaperSourceType,
  researchPaperDocxUrl,
  researchPaperLatexUrl,
  restoreResearchPaperRevision,
  updateResearchPaperDraft,
} from "./lib/api";

type Props = {
  projectId: string;
  experimentId: string;
  experimentRevision: number;
  readOnly: boolean;
};

const sourceTypeLabels: Record<ResearchPaperSourceType, string> = {
  SYNTHETIC_MEASUREMENTS: "Synthetic measurements",
  POPULATION_GROWTH: "Biology simulation",
  UNIVERSE_SIMULATION: "Universe simulation",
  ROBOTICS_SIMULATION: "Robotics simulation",
};

const chartColors = ["#225b49", "#ca5c3f", "#3d6ea9", "#997237"];

export default function ResearchPapers({
  projectId,
  experimentId,
  experimentRevision,
  readOnly,
}: Props) {
  const [drafts, setDrafts] = useState<ResearchPaperDraftSummary[]>([]);
  const [sources, setSources] = useState<ResearchPaperSourceOption[]>([]);
  const [availability, setAvailability] = useState<ResearchPaperGenerationAvailability | null>(null);
  const [revisions, setRevisions] = useState<ResearchPaperRevision[]>([]);
  const [selectedSources, setSelectedSources] = useState<string[]>([]);
  const [selectedId, setSelectedId] = useState("");
  const [draft, setDraft] = useState<ResearchPaperDraft | null>(null);
  const [dirty, setDirty] = useState(false);
  const [confirmExternalProcessing, setConfirmExternalProcessing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");
    setSelectedSources([]);
    setSelectedId("");
    setDraft(null);
    setDirty(false);
    Promise.all([
      listResearchPaperDrafts(projectId, experimentId),
      listResearchPaperSources(projectId, experimentId),
      getResearchPaperGenerationAvailability(projectId, experimentId),
    ])
      .then(([paperDrafts, projectSources, generationAvailability]) => {
        if (!active) return;
        setDrafts(paperDrafts);
        setSources(projectSources);
        setAvailability(generationAvailability);
        setSelectedId(paperDrafts[0]?.id ?? "");
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load research manuscripts.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [projectId, experimentId]);

  useEffect(() => {
    if (!selectedId) {
      setDraft(null);
      setRevisions([]);
      return;
    }

    let active = true;
    setError("");
    Promise.all([
      getResearchPaperDraft(projectId, experimentId, selectedId),
      getResearchPaperRevisions(projectId, experimentId, selectedId),
    ])
      .then(([result, history]) => {
        if (!active) return;
        setDraft(result);
        setRevisions(history.revisions);
        setDirty(false);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load this manuscript.");
      });
    return () => {
      active = false;
    };
  }, [projectId, experimentId, selectedId]);

  function updateDraft(patch: Partial<ResearchPaperDraft>) {
    if (!draft) return;
    setDraft({ ...draft, ...patch });
    setDirty(true);
  }

  async function handleCreate() {
    const selections = sources
      .filter((source) => selectedSources.includes(sourceKey(source)))
      .map(({ type, runId }) => ({ type, runId }));
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const created = await createResearchPaperDraft(projectId, experimentId, selections);
      setDrafts((current) => [created, ...current]);
      setSelectedId(created.id);
      setDraft(created);
      setRevisions([]);
      setDirty(false);
      setNotice("Editable manuscript created from the selected saved results.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't create a manuscript.");
    } finally {
      setBusy(false);
    }
  }

  async function handleSave(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!draft) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const saved = await updateResearchPaperDraft(
        projectId,
        experimentId,
        draft.id,
        {
          title: draft.title,
          manuscriptMarkdown: draft.manuscriptMarkdown,
          expectedRevision: draft.revisionNumber,
        },
      );
      setDraft(saved);
      setDirty(false);
      updateDraftSummary(saved);
      await refreshHistory(saved.id);
      setNotice("Manuscript saved as a new revision.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't save the manuscript.");
    } finally {
      setBusy(false);
    }
  }

  async function handleGenerate() {
    if (!draft || !confirmExternalProcessing) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const generated = await generateResearchPaperDraft(
        projectId,
        experimentId,
        draft.id,
        true,
      );
      setDraft(generated);
      setDirty(false);
      updateDraftSummary(generated);
      await refreshHistory(generated.id);
      setConfirmExternalProcessing(false);
      setNotice("AI-assisted prose added. Review and verify every statement before use.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't generate manuscript prose.");
    } finally {
      setBusy(false);
    }
  }

  async function handleReloadLatest() {
    if (!draft || !dirty
        || !window.confirm("Discard your unsaved edits and reload the latest saved manuscript?")) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const [latest, history] = await Promise.all([
        getResearchPaperDraft(projectId, experimentId, draft.id),
        getResearchPaperRevisions(projectId, experimentId, draft.id),
      ]);
      setDraft(latest);
      setDrafts((current) => current.map((item) => item.id === latest.id ? latest : item));
      setRevisions(history.revisions);
      setDirty(false);
      setNotice("Latest saved manuscript loaded.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't reload the latest manuscript.");
    } finally {
      setBusy(false);
    }
  }

  async function handleRestore(revisionNumber: number) {
    if (!draft) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const restored = await restoreResearchPaperRevision(
        projectId,
        experimentId,
        draft.id,
        revisionNumber,
        draft.revisionNumber,
      );
      setDraft(restored);
      setDirty(false);
      updateDraftSummary(restored);
      await refreshHistory(restored.id);
      setNotice(`Revision ${revisionNumber} restored as a new revision.`);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't restore this revision.");
    } finally {
      setBusy(false);
    }
  }

  function updateDraftSummary(updated: ResearchPaperDraft) {
    setDrafts((current) => [
      updated,
      ...current.filter((item) => item.id !== updated.id),
    ]);
  }

  async function refreshHistory(draftId: string) {
    const history = await getResearchPaperRevisions(projectId, experimentId, draftId);
    setRevisions(history.revisions);
  }

  function toggleSource(source: ResearchPaperSourceOption) {
    const key = sourceKey(source);
    setSelectedSources((current) =>
      current.includes(key) ? current.filter((value) => value !== key) : [...current, key],
    );
  }

  function printPdf() {
    if (!draft) return;
    const popup = window.open("", "_blank");
    if (!popup) {
      setError("The PDF print window was blocked. Allow pop-ups for this site and try again.");
      return;
    }
    const sourceData = draft.sourceSnapshots
      .map((source) => `<section><h2>${escapeHtml(source.label)}</h2>
        <p>Source revision ${source.sourceRevision}; run ${escapeHtml(source.runId)};
        saved ${escapeHtml(new Date(source.createdAt).toISOString())}; ${source.providerKey
          ? `provider ${escapeHtml(source.providerKey)}; ` : ""}model ${escapeHtml(source.modelKey)}
        ${source.modelVersion ? `version ${escapeHtml(source.modelVersion)}; ` : ""}
        ${source.adapterVersion ? `adapter ${escapeHtml(source.adapterVersion)}; ` : ""}
        ${source.synthetic ? "synthetic data only" : "simulation output"}.</p>
        ${markdownToHtml(source.tableMarkdown)}
        ${source.figure ? figureSvg(source.figure) : ""}</section>`)
      .join("");
    popup.document.open();
    popup.document.write(`<!doctype html>
      <html><head><meta charset="utf-8"><title>${escapeHtml(draft.title)}</title>
      <style>
        body{font:12pt/1.55 Georgia,serif;color:#17211d;max-width:850px;margin:40px auto;padding:0 24px}
        h1,h2,h3{font-family:Arial,sans-serif;line-height:1.25;margin-top:1.6em}
        h1{font-size:24pt;margin-top:0}h2{font-size:17pt}h3{font-size:13pt}
        table{border-collapse:collapse;width:100%;margin:1em 0;page-break-inside:avoid}
        th,td{border:1px solid #aeb8b1;padding:6px 8px;text-align:left}
        th{background:#edf1ed}blockquote{border-left:3px solid #ca5c3f;padding-left:1em;color:#53615a}
        figure{margin:2em 0;page-break-inside:avoid}figure svg{width:100%;height:auto}
        @media print{body{max-width:none;margin:0;padding:0}@page{margin:18mm}}
      </style></head><body>
      <h1>${escapeHtml(draft.title)}</h1>
      <p><strong>Working draft; not peer-reviewed. Verify all content before publication.</strong></p>
      ${markdownToHtml(draft.manuscriptMarkdown)}${sourceData}
      </body></html>`);
    popup.document.close();
    popup.focus();
    window.setTimeout(() => popup.print(), 250);
  }

  return (
    <section className="mt-8 rounded-3xl border border-[#e2e8e1] bg-white p-7 shadow-card sm:p-9">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Phase 7</p>
          <h2 className="mt-2 text-2xl font-semibold tracking-tight text-ink">Research manuscripts</h2>
          <p className="mt-2 max-w-3xl text-sm leading-6 text-slate-600">
            Build editable, project-private manuscripts from saved experiment results. Source tables and
            charts remain attached; citations and unobserved results are never invented.
          </p>
        </div>
        <span className="rounded-full bg-amber-50 px-3 py-1 text-xs font-medium text-amber-800">
          Working draft · not peer-reviewed
        </span>
      </div>

      <div className="mt-6 grid gap-4 lg:grid-cols-[minmax(14rem,1fr)_minmax(16rem,1.2fr)_auto]">
        <label className="field-label">
          Saved manuscript
          <select
            className="field-input"
            disabled={loading || drafts.length === 0 || busy || dirty}
            onChange={(event) => setSelectedId(event.target.value)}
            value={selectedId}
          >
            {drafts.length === 0 ? <option value="">No drafts yet</option> : null}
            {drafts.map((item) => (
              <option key={item.id} value={item.id}>
                {item.title} · v{item.revisionNumber}
              </option>
            ))}
          </select>
        </label>

        <fieldset className="rounded-xl border border-[#dce4dc] p-3">
          <legend className="px-1 text-sm font-medium text-ink">Saved result sources (optional)</legend>
          {sources.length === 0 ? (
            <p className="text-sm text-slate-500">No saved results for this experiment yet.</p>
          ) : (
            <div className="max-h-44 space-y-2 overflow-y-auto">
              {sources.map((source) => (
                <label key={sourceKey(source)} className="flex items-start gap-2 text-sm text-slate-700">
                  <input
                    checked={selectedSources.includes(sourceKey(source))}
                    disabled={readOnly || busy
                      || (!selectedSources.includes(sourceKey(source)) && selectedSources.length >= 12)}
                    onChange={() => toggleSource(source)}
                    type="checkbox"
                  />
                  <span>
                    {source.label}
                    {source.synthetic ? (
                      <span className="ml-1 font-medium text-amber-800">· synthetic</span>
                    ) : null}
                    <span className="block text-xs text-slate-500">
                      {sourceTypeLabels[source.type]} · {source.providerKey ? `${source.providerKey} · ` : ""}
                      {source.modelKey}
                      {source.modelVersion ? ` version ${source.modelVersion}` : ""}
                      {source.adapterVersion ? ` · adapter ${source.adapterVersion}` : ""}
                    </span>
                    <span className="block text-xs text-slate-500">
                      Saved {new Date(source.createdAt).toLocaleString()}
                    </span>
                  </span>
                </label>
              ))}
            </div>
          )}
          {sources.length > 0 && (
            <p className="mt-2 text-xs text-slate-500">{selectedSources.length}/12 selected</p>
          )}
        </fieldset>

        <div className="flex items-end">
          <button
            className="button-primary w-full lg:w-auto"
            disabled={readOnly || busy || loading || dirty}
            onClick={handleCreate}
            type="button"
          >
            Create manuscript
          </button>
        </div>
      </div>

      {readOnly && (
        <p className="mt-4 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
          This project is archived. Existing manuscripts are read-only.
        </p>
      )}

      {draft && (
        <form className="mt-6 space-y-4" onSubmit={handleSave}>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-slate-500">
              Experiment revision {draft.experimentRevision} · {draft.sourceSnapshots.length} saved source
              {draft.sourceSnapshots.length === 1 ? "" : "s"} · manuscript revision {draft.revisionNumber}
            </p>
            <div className="flex flex-wrap gap-4">
              <a
                aria-disabled={dirty}
                className={`text-sm font-medium text-moss underline hover:text-ink ${dirty ? "pointer-events-none opacity-50" : ""}`}
                href={dirty ? undefined : researchPaperDocxUrl(projectId, experimentId, draft.id)}
              >
                Download DOCX
              </a>
              <a
                aria-disabled={dirty}
                className={`text-sm font-medium text-moss underline hover:text-ink ${dirty ? "pointer-events-none opacity-50" : ""}`}
                href={dirty ? undefined : researchPaperLatexUrl(projectId, experimentId, draft.id)}
              >
                Download LaTeX
              </a>
              <button
                className="text-sm font-medium text-moss underline hover:text-ink"
                onClick={printPdf}
                type="button"
              >
                Print / Save PDF
              </button>
            </div>
          </div>

          <label className="field-label">
            Manuscript title
            <input
              className="field-input"
              disabled={readOnly}
              maxLength={160}
              onChange={(event) => updateDraft({ title: event.target.value })}
              required
              value={draft.title}
            />
          </label>
          <label className="field-label">
            Editable manuscript (Markdown)
            <textarea
              className="field-input min-h-[32rem] resize-y font-mono text-sm leading-6"
              disabled={readOnly}
              maxLength={400000}
              onChange={(event) => updateDraft({ manuscriptMarkdown: event.target.value })}
              required
              value={draft.manuscriptMarkdown}
            />
          </label>

          <div className="rounded-2xl border border-[#e2e8e1] bg-[#fbfcfa] p-4">
            <h3 className="font-semibold text-ink">Source tables and figures</h3>
            {draft.sourceSnapshots.length === 0 ? (
              <p className="mt-2 text-sm text-slate-600">No saved result sources are attached.</p>
            ) : (
              <div className="mt-3 space-y-5">
                {draft.sourceSnapshots.map((source) => (
                  <article key={sourceKey(source)} className="overflow-hidden">
                    <h4 className="font-medium text-ink">{source.label}</h4>
                    <p className="mt-1 text-xs text-slate-500">
                      {source.type.replace(/_/g, " ")} · source revision {source.sourceRevision} ·{" "}
                      {source.providerKey ? `${source.providerKey} · ` : ""}
                      {source.modelKey}
                      {source.modelVersion ? ` version ${source.modelVersion}` : ""}
                      {source.adapterVersion ? ` · adapter ${source.adapterVersion}` : ""}
                      {source.synthetic ? " · synthetic values, not evidence" : " · simulation output"}
                    </p>
                    <p className="text-xs text-slate-500">Saved run {source.runId} · {new Date(source.createdAt).toLocaleString()}</p>
                    <div className="mt-2 overflow-x-auto">{renderMarkdownTable(source.tableMarkdown)}</div>
                    {source.figure && <ChartPreview figure={source.figure} />}
                  </article>
                ))}
              </div>
            )}
          </div>

          {!readOnly && (
            <div className="rounded-2xl border border-[#e2e8e1] p-4">
              <h3 className="font-semibold text-ink">AI-assisted prose (optional)</h3>
              <p className="mt-1 text-sm text-slate-600">
                {availability?.message ?? "Checking whether manuscript generation is configured."}
              </p>
              <label className="mt-3 flex items-start gap-2 text-sm text-slate-700">
                <input
                  checked={confirmExternalProcessing}
                  disabled={!availability?.available || busy}
                  onChange={(event) => setConfirmExternalProcessing(event.target.checked)}
                  type="checkbox"
                />
                <span>
                  I agree to send this experiment revision and selected result summaries to Google Gemini
                  for prose drafting. Raw measurement rows, account details, and project IDs are not sent.
                  AI prose will not create results or references and must be reviewed.
                </span>
              </label>
              <button
                className="button-primary mt-3"
                disabled={!availability?.available || !confirmExternalProcessing || busy || dirty}
                onClick={handleGenerate}
                type="button"
              >
                {busy ? "Working..." : "Generate draft prose"}
              </button>
              {dirty && <p className="mt-2 text-xs text-amber-800">Save your edits before generating prose or downloading document files.</p>}
            </div>
          )}

          <div className="flex flex-wrap items-center gap-3">
            {!readOnly && (
              <button className="button-primary" disabled={busy} type="submit">
                {busy ? "Saving..." : "Save manuscript"}
              </button>
            )}
            {dirty && (
              <button
                className="text-sm font-medium text-red-700 underline"
                disabled={busy}
                onClick={handleReloadLatest}
                type="button"
              >
                Discard edits and reload
              </button>
            )}
            {revisions.length > 1 && (
              <label className="field-label min-w-64">
                Revision history
                <select
                  className="field-input"
                  disabled={readOnly || busy || dirty}
                  onChange={(event) => {
                    if (event.target.value) void handleRestore(Number(event.target.value));
                  }}
                  value=""
                >
                  <option value="">Restore an earlier revision…</option>
                  {revisions
                    .filter((revision) => revision.revisionNumber !== draft.revisionNumber)
                    .map((revision) => (
                      <option key={revision.revisionNumber} value={revision.revisionNumber}>
                        v{revision.revisionNumber} · {new Date(revision.createdAt).toLocaleString()}
                        {revision.aiAssisted ? " · AI-assisted" : ""}
                      </option>
                    ))}
                </select>
              </label>
            )}
          </div>
        </form>
      )}

      {loading && <p className="mt-4 text-sm text-slate-500">Loading manuscripts...</p>}
      {error && <p className="mt-4 rounded-xl bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}
      {notice && <p className="mt-4 rounded-xl bg-lime/30 px-4 py-3 text-sm text-moss">{notice}</p>}
      {!draft && !loading && (
        <p className="mt-4 text-sm text-slate-500">
          Current experiment revision: {experimentRevision}. Create a manuscript to capture this plan revision.
        </p>
      )}
    </section>
  );
}

function sourceKey(source: { type: ResearchPaperSourceType; runId: string }) {
  return `${source.type}:${source.runId}`;
}

function parseTable(markdown: string): string[][] {
  const lines = markdown.split(/\r?\n/).filter((line) => line.trim().includes("|"));
  return lines
    .filter((line) => !/^\s*\|?\s*:?-+:?\s*(\|\s*:?-+:?\s*)+\|?\s*$/.test(line))
    .map((line) => {
      let value = line.trim();
      if (value.startsWith("|")) value = value.slice(1);
      if (value.endsWith("|")) value = value.slice(0, -1);
      return value.split(/(?<!\\)\|/).map((cell) => cell.trim().replace(/\\\|/g, "|"));
    });
}

function renderMarkdownTable(markdown: string) {
  const rows = parseTable(markdown);
  if (rows.length === 0) return <p className="text-sm text-slate-500">No summary table available.</p>;
  return (
    <table className="min-w-full border-collapse text-left text-xs">
      <thead className="bg-[#edf1ed]">
        <tr>{rows[0].map((cell, index) => <th className="border border-[#dce4dc] px-2 py-1.5" key={index}>{cell}</th>)}</tr>
      </thead>
      <tbody>
        {rows.slice(1).map((row, index) => (
          <tr key={index}>
            {rows[0].map((_, column) => (
              <td className="border border-[#dce4dc] px-2 py-1.5" key={column}>{row[column] ?? ""}</td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function ChartPreview({ figure }: { figure: ResearchPaperFigure }) {
  const points = figure.series.flatMap((series) => series.points)
    .filter((point) => Number.isFinite(point.x) && Number.isFinite(point.y));
  if (points.length === 0) return null;
  const xMin = Math.min(...points.map((point) => point.x));
  const xMax = Math.max(...points.map((point) => point.x));
  const yMin = Math.min(...points.map((point) => point.y));
  const yMax = Math.max(...points.map((point) => point.y));
  const xRange = xMax - xMin || 1;
  const yRange = yMax - yMin || 1;
  const coordinates = (point: { x: number; y: number }) => ({
    x: 50 + ((point.x - xMin) / xRange) * 650,
    y: 270 - ((point.y - yMin) / yRange) * 220,
  });
  const coordinate = (point: { x: number; y: number }) => {
    const position = coordinates(point);
    return `${position.x},${position.y}`;
  };
  return (
    <figure className="mt-3 max-w-3xl rounded-xl border border-[#e2e8e1] bg-white p-3">
      <figcaption className="mb-2 text-sm font-medium text-ink">{figure.title}</figcaption>
      <svg aria-label={`${figure.title}: ${figure.yAxisLabel} by ${figure.xAxisLabel}`} className="w-full" role="img" viewBox="0 0 760 330">
        <line x1="50" y1="270" x2="710" y2="270" stroke="#647067" />
        <line x1="50" y1="35" x2="50" y2="270" stroke="#647067" />
        <text x="380" y="315" textAnchor="middle" className="fill-slate-600 text-[12px]">{figure.xAxisLabel}</text>
        <text x="15" y="150" textAnchor="middle" transform="rotate(-90 15 150)" className="fill-slate-600 text-[12px]">{figure.yAxisLabel}</text>
        {figure.series.map((series, index) => (
          <g key={series.name}>
            <polyline
              fill="none"
              points={series.points.filter((point) => Number.isFinite(point.x) && Number.isFinite(point.y)).map(coordinate).join(" ")}
              stroke={chartColors[index % chartColors.length]}
              strokeWidth="2"
            />
            {series.points.filter((point) => Number.isFinite(point.x) && Number.isFinite(point.y)).map((point, pointIndex) => {
              const position = coordinates(point);
              return <circle cx={position.x} cy={position.y} fill={chartColors[index % chartColors.length]} key={pointIndex} r="3" />;
            })}
            <text x="65" y={24 + index * 16} className="fill-slate-700 text-[11px]">{series.name}</text>
          </g>
        ))}
      </svg>
    </figure>
  );
}

function escapeHtml(value: string) {
  return value
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function inlineMarkdownToHtml(value: string) {
  return escapeHtml(value)
    .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
    .replace(/`([^`]+)`/g, "<code>$1</code>");
}

function markdownToHtml(markdown: string) {
  const lines = markdown.split(/\r?\n/);
  const output: string[] = [];
  for (let index = 0; index < lines.length;) {
    const line = lines[index].trim();
    if (!line) {
      index++;
      continue;
    }
    if (index + 1 < lines.length && line.includes("|")
        && /^\s*\|?\s*:?-+:?\s*(\|\s*:?-+:?\s*)+\|?\s*$/.test(lines[index + 1])) {
      const tableLines = [line];
      index += 2;
      while (index < lines.length && lines[index].includes("|")) tableLines.push(lines[index++].trim());
      const rows = parseTable(tableLines.join("\n"));
      output.push(`<table><thead><tr>${(rows[0] ?? []).map((cell) => `<th>${inlineMarkdownToHtml(cell)}</th>`).join("")}</tr></thead><tbody>`);
      output.push(rows.slice(1).map((row) => `<tr>${(rows[0] ?? []).map((_, column) => `<td>${inlineMarkdownToHtml(row[column] ?? "")}</td>`).join("")}</tr>`).join(""));
      output.push("</tbody></table>");
      continue;
    }
    const heading = /^(#{1,3})\s+(.+)$/.exec(line);
    if (heading) {
      const level = heading[1].length;
      output.push(`<h${level}>${inlineMarkdownToHtml(heading[2])}</h${level}>`);
    } else if (line.startsWith("> ")) {
      output.push(`<blockquote>${inlineMarkdownToHtml(line.slice(2))}</blockquote>`);
    } else if (line.startsWith("- ") || line.startsWith("* ")) {
      output.push(`<ul><li>${inlineMarkdownToHtml(line.slice(2))}</li></ul>`);
    } else {
      output.push(`<p>${inlineMarkdownToHtml(line)}</p>`);
    }
    index++;
  }
  return output.join("\n");
}

function figureSvg(figure: ResearchPaperFigure) {
  const points = figure.series.flatMap((series) => series.points)
    .filter((point) => Number.isFinite(point.x) && Number.isFinite(point.y));
  if (points.length === 0) return "";
  const xMin = Math.min(...points.map((point) => point.x));
  const xMax = Math.max(...points.map((point) => point.x));
  const yMin = Math.min(...points.map((point) => point.y));
  const yMax = Math.max(...points.map((point) => point.y));
  const xRange = xMax - xMin || 1;
  const yRange = yMax - yMin || 1;
  const coordinates = (point: { x: number; y: number }) => ({
    x: 50 + ((point.x - xMin) / xRange) * 650,
    y: 270 - ((point.y - yMin) / yRange) * 220,
  });
  const coordinate = (point: { x: number; y: number }) => {
    const position = coordinates(point);
    return `${position.x},${position.y}`;
  };
  const paths = figure.series.map((series, index) => {
    const validPoints = series.points.filter((point) => Number.isFinite(point.x) && Number.isFinite(point.y));
    const line = validPoints.map(coordinate).join(" ");
    const markers = validPoints.map((point) => {
      const position = coordinates(point);
      return `<circle cx="${position.x}" cy="${position.y}" r="3" fill="${chartColors[index % chartColors.length]}"/>`;
    }).join("");
    return `<polyline fill="none" stroke="${chartColors[index % chartColors.length]}" stroke-width="2" points="${line}"/>${markers}
      <text x="65" y="${24 + index * 16}" font-size="12">${escapeHtml(series.name)}</text>`;
  }).join("");
  return `<figure><figcaption>${escapeHtml(figure.title)}</figcaption>
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 760 330" role="img" aria-label="${escapeHtml(figure.title)}">
      <line x1="50" y1="270" x2="710" y2="270" stroke="#647067"/><line x1="50" y1="35" x2="50" y2="270" stroke="#647067"/>
      ${paths}
      <text x="380" y="315" text-anchor="middle" font-size="12">${escapeHtml(figure.xAxisLabel)}</text>
      <text x="15" y="150" text-anchor="middle" font-size="12" transform="rotate(-90 15 150)">${escapeHtml(figure.yAxisLabel)}</text>
    </svg></figure>`;
}
