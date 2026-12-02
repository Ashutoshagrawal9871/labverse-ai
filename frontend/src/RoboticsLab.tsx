import { ChangeEvent, FormEvent, useEffect, useMemo, useState } from "react";
import {
  createRobotDesign,
  createRobotDesignRevision,
  getRobotDesign,
  getRobotSimulationRun,
  listRobotDesignRevisions,
  listRobotDesigns,
  listRobotSimulationRuns,
  RobotArmDesignParameters,
  RobotArmSample,
  RobotDesignRevision,
  RobotDesignSaveRequest,
  RobotDesignSummary,
  RobotSimulationRun,
  RobotSimulationRunSummary,
  simulateRobotArm,
} from "./lib/api";
import RobotArmPreview from "./RobotArmPreview";

type Props = {
  projectId: string;
  readOnly: boolean;
  canEdit?: boolean;
};

type NumericParameter = Exclude<keyof RobotArmDesignParameters, "linkMaterial">;

const defaultParameters: RobotArmDesignParameters = {
  upperArmLengthMm: 400,
  forearmLengthMm: 300,
  upperArmMassKg: 1.2,
  forearmMassKg: 0.8,
  gripperMassKg: 0.2,
  maxPayloadKg: 0.5,
  gripperOpeningMm: 80,
  shoulderRatedTorqueNm: 25,
  elbowRatedTorqueNm: 12,
  shoulderMinDegrees: -120,
  shoulderMaxDegrees: 120,
  elbowMinDegrees: 0,
  elbowMaxDegrees: 150,
  linkMaterial: "Aluminum",
};

function emptyDraft(): RobotDesignSaveRequest {
  return {
    title: "",
    naturalLanguageSpecification: "",
    parameters: { ...defaultParameters },
    sourceRepositoryUrl: null,
    sourceLicense: null,
  };
}

const numericFields: Array<{ key: NumericParameter; label: string; unit: string; step: number }> = [
  { key: "upperArmLengthMm", label: "Upper arm length", unit: "mm", step: 10 },
  { key: "forearmLengthMm", label: "Forearm length", unit: "mm", step: 10 },
  { key: "upperArmMassKg", label: "Upper arm mass", unit: "kg", step: 0.1 },
  { key: "forearmMassKg", label: "Forearm mass", unit: "kg", step: 0.1 },
  { key: "gripperMassKg", label: "Gripper mass", unit: "kg", step: 0.1 },
  { key: "maxPayloadKg", label: "Maximum payload", unit: "kg", step: 0.1 },
  { key: "gripperOpeningMm", label: "Gripper opening", unit: "mm", step: 5 },
  { key: "shoulderRatedTorqueNm", label: "Shoulder actuator rating", unit: "N·m", step: 1 },
  { key: "elbowRatedTorqueNm", label: "Elbow actuator rating", unit: "N·m", step: 1 },
  { key: "shoulderMinDegrees", label: "Shoulder minimum", unit: "°", step: 5 },
  { key: "shoulderMaxDegrees", label: "Shoulder maximum", unit: "°", step: 5 },
  { key: "elbowMinDegrees", label: "Elbow minimum", unit: "°", step: 5 },
  { key: "elbowMaxDegrees", label: "Elbow maximum", unit: "°", step: 5 },
];

const numericBounds: Record<NumericParameter, [number, number]> = {
  upperArmLengthMm: [50, 1_000],
  forearmLengthMm: [50, 1_000],
  upperArmMassKg: [0.1, 20],
  forearmMassKg: [0.1, 20],
  gripperMassKg: [0.1, 10],
  maxPayloadKg: [0, 20],
  gripperOpeningMm: [0, 200],
  shoulderRatedTorqueNm: [0.1, 500],
  elbowRatedTorqueNm: [0.1, 500],
  shoulderMinDegrees: [-180, 0],
  shoulderMaxDegrees: [0, 180],
  elbowMinDegrees: [0, 180],
  elbowMaxDegrees: [0, 180],
};

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function isRobotDesignSaveRequest(value: unknown): value is RobotDesignSaveRequest {
  if (!isRecord(value) || !isRecord(value.parameters)) return false;
  const design = value.parameters;
  const numberKeys = numericFields.map((field) => field.key);
  return typeof value.title === "string"
    && value.title.trim().length > 0
    && value.title.length <= 120
    && typeof value.naturalLanguageSpecification === "string"
    && value.naturalLanguageSpecification.trim().length > 0
    && value.naturalLanguageSpecification.length <= 4_000
    && numberKeys.every((key) =>
      typeof design[key] === "number"
      && Number.isFinite(design[key])
      && design[key] >= numericBounds[key][0]
      && design[key] <= numericBounds[key][1])
    && Number(design.shoulderMinDegrees) < Number(design.shoulderMaxDegrees)
    && Number(design.elbowMinDegrees) <= Number(design.elbowMaxDegrees)
    && typeof design.linkMaterial === "string"
    && design.linkMaterial.trim().length > 0
    && design.linkMaterial.length <= 64
    && (value.sourceRepositoryUrl === null
      || (typeof value.sourceRepositoryUrl === "string" && value.sourceRepositoryUrl.length <= 2_048))
    && (value.sourceLicense === null
      || (typeof value.sourceLicense === "string" && value.sourceLicense.length <= 80));
}

function number(value: number, digits = 2): string {
  return new Intl.NumberFormat(undefined, { maximumFractionDigits: digits }).format(value);
}

function componentList(parameters: RobotArmDesignParameters) {
  return [
    { name: "Upper arm link", quantity: 1, details: `${parameters.linkMaterial}, ${parameters.upperArmLengthMm} mm, ${parameters.upperArmMassKg} kg` },
    { name: "Forearm link", quantity: 1, details: `${parameters.linkMaterial}, ${parameters.forearmLengthMm} mm, ${parameters.forearmMassKg} kg` },
    { name: "Shoulder rotary actuator", quantity: 1, details: `Rated torque ${parameters.shoulderRatedTorqueNm} N·m; verify duty cycle and gearbox` },
    { name: "Elbow rotary actuator", quantity: 1, details: `Rated torque ${parameters.elbowRatedTorqueNm} N·m; verify duty cycle and gearbox` },
    { name: "Parallel gripper", quantity: 1, details: `${parameters.gripperOpeningMm} mm opening, ${parameters.gripperMassKg} kg; payload limit ${parameters.maxPayloadKg} kg` },
    { name: "Robot controller", quantity: 1, details: "Select a controller compatible with both actuators and limit inputs" },
    { name: "Joint limit switches", quantity: 4, details: "Two end-stop inputs per revolute joint" },
    { name: "Power supply and harness", quantity: 1, details: "Size from selected actuator voltage, current, and cable datasheets" },
    { name: "Mounting hardware", quantity: 1, details: "Fasteners and bearings selected for the final load case" },
  ];
}

function writeExportFile(draft: RobotDesignSaveRequest) {
  const file = new Blob(
    [JSON.stringify({ schemaVersion: "labverse-robot-arm/v1", design: draft }, null, 2)],
    { type: "application/json" },
  );
  const url = URL.createObjectURL(file);
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = `${draft.title.trim().replace(/[^a-z0-9]+/gi, "-").replace(/^-|-$/g, "") || "robot-arm"}.json`;
  anchor.click();
  URL.revokeObjectURL(url);
}

export default function RoboticsLab({ projectId, readOnly, canEdit = !readOnly }: Props) {
  const [designs, setDesigns] = useState<RobotDesignSummary[]>([]);
  const [designId, setDesignId] = useState<string | null>(null);
  const [revision, setRevision] = useState<RobotDesignRevision | null>(null);
  const [history, setHistory] = useState<RobotDesignRevision[]>([]);
  const [runs, setRuns] = useState<RobotSimulationRunSummary[]>([]);
  const [selectedRun, setSelectedRun] = useState<RobotSimulationRun | null>(null);
  const [draft, setDraft] = useState<RobotDesignSaveRequest>(emptyDraft);
  const [isNew, setIsNew] = useState(false);
  const [dirty, setDirty] = useState(false);
  const [exploded, setExploded] = useState(false);
  const [sampleIndex, setSampleIndex] = useState(0);
  const [startX, setStartX] = useState(350);
  const [startZ, setStartZ] = useState(150);
  const [endX, setEndX] = useState(450);
  const [endZ, setEndZ] = useState(100);
  const [payload, setPayload] = useState(0.2);
  const [duration, setDuration] = useState(4);
  const [sampleCount, setSampleCount] = useState(41);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [simulating, setSimulating] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    let active = true;
    setLoading(true);
    listRobotDesigns(projectId)
      .then((result) => {
        if (active) setDesigns(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load robot designs.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [projectId]);

  const currentSample: RobotArmSample | null = selectedRun?.results.samples[sampleIndex] ?? null;
  const parts = useMemo(() => componentList(draft.parameters), [draft.parameters]);
  const trajectoryFields: Array<{
    label: string;
    value: number;
    unit: string;
    onChange: (value: number) => void;
    step: number;
    min?: number;
    max?: number;
  }> = [
    { label: "Start X", value: startX, unit: "mm", onChange: setStartX, step: 1, min: -2_000, max: 2_000 },
    { label: "Start Z", value: startZ, unit: "mm", onChange: setStartZ, step: 1, min: -2_000, max: 2_000 },
    { label: "Target X", value: endX, unit: "mm", onChange: setEndX, step: 1, min: -2_000, max: 2_000 },
    { label: "Target Z", value: endZ, unit: "mm", onChange: setEndZ, step: 1, min: -2_000, max: 2_000 },
    { label: "Payload", value: payload, unit: "kg", onChange: setPayload, step: 0.1, min: 0, max: draft.parameters.maxPayloadKg },
    { label: "Duration", value: duration, unit: "s", onChange: setDuration, step: 0.1, min: 0.1, max: 60 },
  ];

  async function refreshDesigns() {
    setDesigns(await listRobotDesigns(projectId));
  }

  async function openDesign(id: string) {
    setError("");
    setNotice("");
    setSelectedRun(null);
    try {
      const [current, revisions, simulationRuns] = await Promise.all([
        getRobotDesign(projectId, id),
        listRobotDesignRevisions(projectId, id),
        listRobotSimulationRuns(projectId, id),
      ]);
      setDesignId(id);
      setRevision(current);
      setHistory(revisions.revisions);
      setRuns(simulationRuns);
      setDraft(draftFromRevision(current));
      setIsNew(false);
      setDirty(false);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't open this robot design.");
    }
  }

  function draftFromRevision(value: RobotDesignRevision): RobotDesignSaveRequest {
    return {
      title: value.title,
      naturalLanguageSpecification: value.naturalLanguageSpecification,
      parameters: { ...value.parameters },
      sourceRepositoryUrl: value.sourceRepositoryUrl,
      sourceLicense: value.sourceLicense,
    };
  }

  function startNewDesign() {
    setDesignId(null);
    setRevision(null);
    setHistory([]);
    setRuns([]);
    setSelectedRun(null);
    setDraft(emptyDraft());
    setIsNew(true);
    setDirty(false);
    setError("");
    setNotice("");
  }

  function updateDraft(patch: Partial<RobotDesignSaveRequest>) {
    setDraft((current) => ({ ...current, ...patch }));
    setDirty(true);
  }

  function updateParameter(key: NumericParameter, value: string) {
    const parsed = Number(value);
    if (!Number.isFinite(parsed)) return;
    setDraft((current) => ({
      ...current,
      parameters: { ...current.parameters, [key]: parsed },
    }));
    setDirty(true);
  }

  async function handleSave(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canEdit) return;
    setSaving(true);
    setError("");
    setNotice("");
    try {
      const saved = designId === null
        ? await createRobotDesign(projectId, draft)
        : await createRobotDesignRevision(projectId, designId, draft);
      setDesignId(saved.designId);
      setRevision(saved);
      setDraft(draftFromRevision(saved));
      setIsNew(false);
      setDirty(false);
      setSelectedRun(null);
      setNotice(`Saved immutable design revision ${saved.revisionNumber}.`);
      try {
        const [revisions, simulationRuns] = await Promise.all([
          listRobotDesignRevisions(projectId, saved.designId),
          listRobotSimulationRuns(projectId, saved.designId),
        ]);
        setHistory(revisions.revisions);
        setRuns(simulationRuns);
        await refreshDesigns();
      } catch (reason) {
        const detail = reason instanceof Error ? ` ${reason.message}` : "";
        setError(`Revision ${saved.revisionNumber} was saved, but its history could not be refreshed.${detail}`);
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't save the robot design.");
    } finally {
      setSaving(false);
    }
  }

  async function handleImport(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    if (file.size > 1_000_000) {
      setError("Design JSON files must be smaller than 1 MB.");
      return;
    }
    setError("");
    try {
      const parsed: unknown = JSON.parse(await file.text());
      if (!isRecord(parsed) || parsed.schemaVersion !== "labverse-robot-arm/v1"
          || !isRobotDesignSaveRequest(parsed.design)) {
        throw new Error("This file is not a supported LabVerse robot-arm design.");
      }
      setDesignId(null);
      setRevision(null);
      setHistory([]);
      setRuns([]);
      setSelectedRun(null);
      setDraft(parsed.design);
      setIsNew(true);
      setDirty(true);
      setNotice("Imported design draft. Review its source license and parameters before saving.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't read this robot design file.");
    }
  }

  async function handleLoadRevision(revisionNumber: number) {
    if (!designId) return;
    setError("");
    try {
      const previous = await getRobotDesign(projectId, designId, revisionNumber);
      setRevision(previous);
      setDraft(draftFromRevision(previous));
      setSelectedRun(null);
      setDirty(false);
      setNotice(`Viewing revision ${previous.revisionNumber}. Saving changes will create a new revision.`);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't load this robot design revision.");
    }
  }

  async function handleRun(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!designId || !revision || readOnly) return;
    setSimulating(true);
    setError("");
    setNotice("");
    try {
      const run = await simulateRobotArm(projectId, designId, revision.revisionNumber, {
        start: { xMm: startX, zMm: startZ },
        end: { xMm: endX, zMm: endZ },
        payloadKg: payload,
        durationSeconds: duration,
        sampleCount,
      });
      setSelectedRun(run);
      setSampleIndex(0);
      setNotice(`Pick-and-place trajectory saved against design revision ${run.designRevision}.`);
      try {
        setRuns(await listRobotSimulationRuns(projectId, designId));
      } catch (reason) {
        const detail = reason instanceof Error ? ` ${reason.message}` : "";
        setError(`The simulation was saved, but run history could not be refreshed.${detail}`);
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "The arm trajectory could not be simulated.");
    } finally {
      setSimulating(false);
    }
  }

  async function handleOpenRun(runId: string) {
    if (!designId) return;
    setError("");
    try {
      const run = await getRobotSimulationRun(projectId, designId, runId);
      setRevision(await getRobotDesign(projectId, designId, run.designRevision));
      setSelectedRun(run);
      setSampleIndex(0);
      setStartX(run.parameters.start.xMm);
      setStartZ(run.parameters.start.zMm);
      setEndX(run.parameters.end.xMm);
      setEndZ(run.parameters.end.zMm);
      setPayload(run.parameters.payloadKg);
      setDuration(run.parameters.durationSeconds);
      setSampleCount(run.parameters.sampleCount);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't load this saved robot simulation.");
    }
  }

  function handleExport() {
    if (!draft.title.trim()) {
      setError("Add a design title before exporting.");
      return;
    }
    setError("");
    writeExportFile(draft);
  }

  async function handleRestoreRevision() {
    if (!designId || !revision || !canEdit) return;
    setSaving(true);
    setError("");
    try {
      const restored = await createRobotDesignRevision(projectId, designId, draftFromRevision(revision));
      setRevision(restored);
      setDraft(draftFromRevision(restored));
      setDirty(false);
      setSelectedRun(null);
      setNotice(`Restored as new immutable revision ${restored.revisionNumber}.`);
      try {
        const [revisions, simulationRuns] = await Promise.all([
          listRobotDesignRevisions(projectId, designId),
          listRobotSimulationRuns(projectId, designId),
        ]);
        setHistory(revisions.revisions);
        setRuns(simulationRuns);
        await refreshDesigns();
      } catch (reason) {
        const detail = reason instanceof Error ? ` ${reason.message}` : "";
        setError(`Revision ${restored.revisionNumber} was saved, but history could not be refreshed.${detail}`);
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't restore this design revision.");
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <p className="mt-8 rounded-2xl bg-white p-6 text-sm text-slate-500">Loading robot designs…</p>;
  }

  return (
    <section className="mt-8 rounded-3xl border border-[#dce5d8] bg-white p-6 shadow-card sm:p-8">
      <header className="flex flex-wrap items-start justify-between gap-5">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Phase 5 · Mechanical &amp; robotics lab</p>
          <h2 className="mt-3 text-2xl font-semibold tracking-tight text-ink">Robot arm &amp; hand design studio</h2>
          <p className="mt-2 max-w-3xl text-sm leading-6 text-slate-600">
            Describe a compact two-link arm in plain language, configure its geometry, and validate a pick-and-place
            path. This conceptual model is not fabrication-ready or a safety certification.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {canEdit && (
            <label className="cursor-pointer rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-paper">
              Import design JSON
              <input accept=".json,application/json" className="sr-only" onChange={handleImport} type="file" />
            </label>
          )}
          <button className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-paper" onClick={handleExport} type="button">
            Export JSON
          </button>
          {canEdit && (
            <button className="button-primary" onClick={startNewDesign} type="button">New design</button>
          )}
        </div>
      </header>

      {readOnly && (
        <p className="mt-5 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
          Your project access is read-only. Saved designs and simulations remain available.
        </p>
      )}
      {error && <p className="mt-5 rounded-xl bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">{error}</p>}
      {notice && <p className="mt-5 rounded-xl bg-emerald-50 px-4 py-3 text-sm text-emerald-800" role="status">{notice}</p>}

      <div className="mt-7 grid gap-6 xl:grid-cols-[17rem_minmax(0,1fr)]">
        <aside className="space-y-3">
          <h3 className="text-sm font-semibold text-ink">Saved designs</h3>
          {designs.length === 0 ? (
            <p className="rounded-2xl border border-dashed border-[#cbd8c8] px-4 py-6 text-sm text-slate-500">
              No robot designs yet. Create one or import a compatible JSON file.
            </p>
          ) : designs.map((item) => (
            <button
              aria-current={designId === item.id ? "true" : undefined}
              className={`w-full rounded-2xl border px-4 py-3 text-left transition ${
                designId === item.id ? "border-moss bg-lime/20" : "border-[#e2e8e1] hover:border-moss/40"
              }`}
              key={item.id}
              onClick={() => void openDesign(item.id)}
              type="button"
            >
              <span className="block font-medium text-ink">{item.title}</span>
              <span className="mt-1 block text-xs text-slate-500">Revision {item.currentRevision}</span>
            </button>
          ))}
          {history.length > 0 && (
            <div className="pt-4">
              <h3 className="text-sm font-semibold text-ink">Design history</h3>
              <div className="mt-2 space-y-2">
                {history.map((item) => (
                  <button
                    className={`w-full rounded-xl px-3 py-2 text-left text-sm ${
                      revision?.revisionNumber === item.revisionNumber ? "bg-paper font-medium text-ink" : "text-slate-600 hover:bg-paper"
                    }`}
                    key={item.revisionNumber}
                    onClick={() => void handleLoadRevision(item.revisionNumber)}
                    type="button"
                  >
                    Revision {item.revisionNumber} · {new Date(item.createdAt).toLocaleDateString()}
                  </button>
                ))}
              </div>
            </div>
          )}
        </aside>

        <div className="min-w-0 space-y-7">
          {isNew || revision ? (
            <>
              <form className="space-y-6 rounded-2xl border border-[#e2e8e1] p-5 sm:p-6" onSubmit={handleSave}>
                <div>
                  <h3 className="font-semibold text-ink">{isNew ? "New robot design" : `Design revision ${revision?.revisionNumber}`}</h3>
                  <p className="mt-1 text-xs leading-5 text-slate-500">
                    The natural-language brief is stored with each immutable design revision; dimensions and limits below drive the model.
                  </p>
                </div>
                <label className="field-label">
                  Design title
                  <input
                    className="field-input"
                    disabled={!canEdit}
                    maxLength={120}
                    onChange={(event) => updateDraft({ title: event.target.value })}
                    required
                    value={draft.title}
                  />
                </label>
                <label className="field-label">
                  Natural-language specification
                  <textarea
                    className="field-input min-h-24 resize-y"
                    disabled={!canEdit}
                    maxLength={4_000}
                    onChange={(event) => updateDraft({ naturalLanguageSpecification: event.target.value })}
                    placeholder="Describe the intended task, workspace, payload, materials, and constraints."
                    required
                    value={draft.naturalLanguageSpecification}
                  />
                </label>
                <div>
                  <h4 className="text-sm font-semibold text-ink">Two-link arm and parallel gripper parameters</h4>
                  <div className="mt-3 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                    {numericFields.map((field) => (
                      <label className="field-label" key={field.key}>
                        {field.label} <span className="font-normal text-slate-400">({field.unit})</span>
                        <input
                          className="field-input"
                          disabled={!canEdit}
                          max={numericBounds[field.key][1]}
                          min={numericBounds[field.key][0]}
                          onChange={(event) => updateParameter(field.key, event.target.value)}
                          required
                          step={field.step}
                          type="number"
                          value={draft.parameters[field.key]}
                        />
                      </label>
                    ))}
                    <label className="field-label">
                      Link material
                      <input
                        className="field-input"
                        disabled={!canEdit}
                        maxLength={64}
                        onChange={(event) => updateDraft({
                          parameters: { ...draft.parameters, linkMaterial: event.target.value },
                        })}
                        required
                        value={draft.parameters.linkMaterial}
                      />
                    </label>
                  </div>
                </div>
                <div className="grid gap-4 sm:grid-cols-2">
                  <label className="field-label">
                    Open-source repository URL (optional)
                    <input
                      className="field-input"
                      disabled={!canEdit}
                      onChange={(event) => updateDraft({ sourceRepositoryUrl: event.target.value || null })}
                      placeholder="https://github.com/owner/project"
                      type="url"
                      value={draft.sourceRepositoryUrl ?? ""}
                    />
                  </label>
                  <label className="field-label">
                    License / attribution
                    <input
                      className="field-input"
                      disabled={!canEdit}
                      maxLength={80}
                      onChange={(event) => updateDraft({ sourceLicense: event.target.value || null })}
                      placeholder="Required when a repository URL is provided"
                      value={draft.sourceLicense ?? ""}
                    />
                  </label>
                </div>
                <div className="flex flex-wrap gap-3">
                  {canEdit && (
                    <button className="button-primary" disabled={saving || (!isNew && !dirty)} type="submit">
                      {saving ? "Saving…" : isNew ? "Save design" : "Save as new revision"}
                    </button>
                  )}
                  {revision && (
                    <span className="self-center text-xs text-slate-500">
                      Assessment and history belong to the selected saved revision. Saving edits creates a new revision.
                    </span>
                  )}
                  {revision && canEdit && history.length > 0 && revision.revisionNumber !== history[0].revisionNumber && (
                    <button
                      className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-paper"
                      disabled={saving}
                      onClick={() => void handleRestoreRevision()}
                      type="button"
                    >
                      Restore as new latest revision
                    </button>
                  )}
                </div>
              </form>

              <div className="grid gap-6 lg:grid-cols-2">
                {revision ? (
                  <section className="rounded-2xl border border-[#e2e8e1] p-5">
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <h3 className="font-semibold text-ink">Static feasibility assessment</h3>
                        <p className="mt-1 text-xs text-slate-500">
                          Worst-case horizontal extension · {revision.feasibility.safetyFactor}× static torque factor · model v{revision.feasibilityModelVersion}
                        </p>
                      </div>
                      <span className={`rounded-full px-3 py-1 text-xs font-semibold ${
                        revision.feasibility.withinRating ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-800"
                      }`}>
                        {revision.feasibility.withinRating ? "Within static rating" : "Review actuator sizing"}
                      </span>
                    </div>
                    <dl className="mt-4 grid grid-cols-2 gap-3 text-sm">
                      <div><dt className="text-slate-500">Shoulder demand</dt><dd className="font-medium text-ink">{number(revision.feasibility.shoulderRequiredTorqueNm)} N·m</dd></div>
                      <div><dt className="text-slate-500">Shoulder rating</dt><dd className="font-medium text-ink">{number(revision.feasibility.shoulderRatedTorqueNm)} N·m</dd></div>
                      <div><dt className="text-slate-500">Elbow demand</dt><dd className="font-medium text-ink">{number(revision.feasibility.elbowRequiredTorqueNm)} N·m</dd></div>
                      <div><dt className="text-slate-500">Elbow rating</dt><dd className="font-medium text-ink">{number(revision.feasibility.elbowRatedTorqueNm)} N·m</dd></div>
                    </dl>
                    {revision.feasibility.warnings.map((warning) => (
                      <p className="mt-3 text-sm text-amber-800" key={warning}>{warning}</p>
                    ))}
                    <p className="mt-4 text-xs leading-5 text-slate-500">
                      This simplified static estimate excludes acceleration, gearbox efficiency, thermal limits, structural strength, and real actuator curves.
                    </p>
                  </section>
                ) : (
                  <div className="rounded-2xl border border-[#e2e8e1] bg-paper p-5">
                    <h3 className="font-semibold text-ink">Feasibility assessment</h3>
                    <p className="mt-2 text-sm leading-6 text-slate-600">
                      Save this design to calculate its conservative static actuator-torque estimate and keep it with a revision.
                    </p>
                  </div>
                )}
                <section className="rounded-2xl border border-[#e2e8e1] p-5">
                  <div className="flex items-center justify-between gap-3">
                    <div>
                      <h3 className="font-semibold text-ink">Assembly visualization</h3>
                      <p className="mt-1 text-xs text-slate-500">Conceptual 3D geometry · sizes in metres</p>
                    </div>
                    <button
                      className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700"
                      onClick={() => setExploded((value) => !value)}
                      type="button"
                    >
                      {exploded ? "Assembled view" : "Exploded view"}
                    </button>
                  </div>
                  <div className="mt-4">
                    <RobotArmPreview exploded={exploded} parameters={draft.parameters} sample={currentSample} />
                  </div>
                </section>
              </div>

              <section className="grid gap-6 lg:grid-cols-2">
                <div className="rounded-2xl border border-[#e2e8e1] p-5">
                  <h3 className="font-semibold text-ink">Component list &amp; bill of materials</h3>
                  <p className="mt-1 text-xs text-slate-500">Conceptual quantities only; no vendor or price claims.</p>
                  <div className="mt-4 overflow-x-auto">
                    <table className="w-full min-w-[32rem] text-left text-sm">
                      <thead className="text-xs uppercase tracking-wide text-slate-500">
                        <tr><th className="pb-2 pr-3">Component</th><th className="pb-2 pr-3">Qty</th><th className="pb-2">Specification</th></tr>
                      </thead>
                      <tbody>
                        {parts.map((part) => (
                          <tr className="border-t border-[#edf0eb]" key={part.name}>
                            <td className="py-2 pr-3 font-medium text-ink">{part.name}</td>
                            <td className="py-2 pr-3">{part.quantity}</td>
                            <td className="py-2 text-slate-600">{part.details}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
                <div className="rounded-2xl border border-[#e2e8e1] p-5">
                  <h3 className="font-semibold text-ink">Conceptual wiring architecture</h3>
                  <p className="mt-1 text-xs text-slate-500">Functional blocks only; confirm voltage, current, fusing, and pinouts from component datasheets.</p>
                  <svg aria-label="Conceptual power and signal wiring diagram" className="mt-4 h-56 w-full" role="img" viewBox="0 0 560 220">
                    <defs>
                      <marker id="robot-arrow" markerHeight="7" markerWidth="7" orient="auto" refX="6" refY="3.5">
                        <polygon fill="#52765d" points="0 0, 7 3.5, 0 7" />
                      </marker>
                    </defs>
                    <g fill="#f3f6ef" stroke="#88a08a" strokeWidth="2">
                      <rect height="52" rx="10" width="130" x="20" y="84" />
                      <rect height="52" rx="10" width="140" x="210" y="84" />
                      <rect height="42" rx="10" width="130" x="410" y="28" />
                      <rect height="42" rx="10" width="130" x="410" y="92" />
                      <rect height="42" rx="10" width="130" x="410" y="156" />
                    </g>
                    <g fill="#24372b" fontSize="13" textAnchor="middle">
                      <text x="85" y="106">DC power stage</text><text x="85" y="124">size from datasheets</text>
                      <text x="280" y="106">Robot controller</text><text x="280" y="124">motion + limit inputs</text>
                      <text x="475" y="53">Shoulder actuator</text><text x="475" y="117">Elbow actuator</text><text x="475" y="181">Gripper actuator</text>
                    </g>
                    <g fill="none" markerEnd="url(#robot-arrow)" stroke="#52765d" strokeWidth="2">
                      <path d="M150 98 H205" /><path d="M150 122 H205" />
                      <path d="M350 98 H385 V49 H405" /><path d="M350 110 H390 V113 H405" /><path d="M350 122 H385 V177 H405" />
                    </g>
                    <text fill="#64736a" fontSize="11" x="20" y="208">Power and signal paths are separated conceptually; this is not a construction schematic.</text>
                  </svg>
                </div>
              </section>

              {revision && (
                <section className="rounded-2xl border border-[#e2e8e1] p-5 sm:p-6">
                  <div>
                    <h3 className="font-semibold text-ink">Validated pick-and-place simulation</h3>
                    <p className="mt-1 text-xs leading-5 text-slate-500">
                      A bounded two-link inverse-kinematics path in the arm plane. Unreachable targets and joint-limit violations are rejected.
                    </p>
                  </div>
                  <form className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-3" onSubmit={handleRun}>
                    {trajectoryFields.map((field) => (
                      <label className="field-label" key={field.label}>
                        {field.label} ({field.unit})
                        <input
                          className="field-input"
                          disabled={readOnly}
                          max={field.max}
                          min={field.min}
                          onChange={(event) => field.onChange(Number(event.target.value))}
                          step={field.step}
                          type="number"
                          value={field.value}
                        />
                      </label>
                    ))}
                    <label className="field-label">
                      Samples (2–200)
                      <input
                        className="field-input"
                        disabled={readOnly}
                        max={200}
                        min={2}
                        onChange={(event) => setSampleCount(Number(event.target.value))}
                        type="number"
                        value={sampleCount}
                      />
                    </label>
                    {!readOnly && (
                      <button className="button-primary self-end" disabled={simulating} type="submit">
                        {simulating ? "Simulating…" : `Simulate revision ${revision.revisionNumber}`}
                      </button>
                    )}
                  </form>
                  {selectedRun && (
                    <div className="mt-5 rounded-xl bg-paper p-4">
                      <div className="flex flex-wrap items-center justify-between gap-3 text-sm">
                        <span className="font-medium text-ink">
                          {selectedRun.results.torqueWithinRating ? "Trajectory within static torque ratings" : "Actuator torque warning"}
                        </span>
                        <span className="text-slate-500">
                          Peak torque: shoulder {number(selectedRun.results.peakShoulderTorqueNm)} N·m · elbow {number(selectedRun.results.peakElbowTorqueNm)} N·m
                        </span>
                      </div>
                      {selectedRun.results.warnings.map((warning) => (
                        <p className="mt-2 text-sm text-amber-800" key={warning}>{warning}</p>
                      ))}
                      <label className="mt-4 block text-xs font-medium text-slate-600">
                        Simulation time: {number(currentSample?.timeSeconds ?? 0, 2)} s
                        <input
                          className="mt-2 w-full accent-[#52765d]"
                          max={selectedRun.results.samples.length - 1}
                          min={0}
                          onChange={(event) => setSampleIndex(Number(event.target.value))}
                          type="range"
                          value={sampleIndex}
                        />
                      </label>
                    </div>
                  )}
                  {runs.length > 0 && (
                    <div className="mt-5">
                      <h4 className="text-sm font-semibold text-ink">Saved simulation runs</h4>
                      <div className="mt-2 flex flex-wrap gap-2">
                        {runs.map((run) => (
                          <button
                            className="rounded-lg border border-slate-200 px-3 py-2 text-xs text-slate-600 hover:bg-paper"
                            key={run.id}
                            onClick={() => void handleOpenRun(run.id)}
                            type="button"
                          >
                            Revision {run.designRevision} · {new Date(run.createdAt).toLocaleString()}
                          </button>
                        ))}
                      </div>
                    </div>
                  )}
                </section>
              )}
              {revision?.sourceRepositoryUrl && (
                <p className="text-xs text-slate-500">
                  Source:{" "}
                  <a
                    className="font-medium text-moss underline"
                    href={revision.sourceRepositoryUrl}
                    rel="noreferrer"
                    target="_blank"
                  >
                    {revision.sourceRepositoryUrl}
                  </a>
                  {revision.sourceLicense ? ` · License: ${revision.sourceLicense}` : ""}
                </p>
              )}
            </>
          ) : (
            <div className="rounded-2xl border border-dashed border-[#cbd8c8] px-6 py-12 text-center">
              <h3 className="font-semibold text-ink">Start a robot arm design</h3>
              <p className="mx-auto mt-2 max-w-lg text-sm leading-6 text-slate-500">
                Save a natural-language brief and parametric two-link arm. Add a repository and license to preserve open-source provenance, or import a LabVerse JSON design.
              </p>
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
