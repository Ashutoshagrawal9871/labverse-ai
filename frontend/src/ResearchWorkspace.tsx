import { FormEvent, lazy, Suspense, useEffect, useState } from "react";
import {
  archiveProject,
  createExperiment,
  createProject,
  Experiment,
  ExperimentSpecification,
  ExperimentVariable,
  listExperimentRevisions,
  listExperiments,
  listProjects,
  Profile,
  Project,
  ResearchDomain,
  restoreExperimentRevision,
  updateExperiment,
  updateProfile,
  updateProject,
  VariableRole,
} from "./lib/api";
import BiologyPopulationGrowth from "./BiologyPopulationGrowth";
import SyntheticMeasurements from "./SyntheticMeasurements";
import ResearchPapers from "./ResearchPapers";
import { CollaborationInbox, ProjectCollaborationPanel } from "./CollaborationPanel";

const UniverseSimulator = lazy(() => import("./UniverseSimulator"));
const RoboticsLab = lazy(() => import("./RoboticsLab"));
const ExperimentEvolution = lazy(() => import("./ExperimentEvolution"));

type Props = {
  profile: Profile;
  onLogout: () => void;
  onProfileChange: (profile: Profile) => void;
};

const domainLabels: Record<ResearchDomain, string> = {
  BIOLOGY: "Biology",
  CHEMISTRY: "Chemistry",
  PHYSICS: "Physics",
  MOLECULAR_SCIENCE: "Molecular science",
  OTHER: "Other",
};

const roleLabels: Record<VariableRole, string> = {
  INDEPENDENT: "Independent",
  DEPENDENT: "Dependent",
  CONTROL: "Control",
};

function emptySpecification(): ExperimentSpecification {
  return {
    domain: "BIOLOGY",
    researchQuestion: "",
    hypothesis: "",
    methodology: "",
    variables: [],
  };
}

function formatDate(value: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(value));
}

export default function ResearchWorkspace({ profile, onLogout, onProfileChange }: Props) {
  const [projects, setProjects] = useState<Project[]>([]);
  const [selectedProject, setSelectedProject] = useState<Project | null>(null);
  const [experiments, setExperiments] = useState<Experiment[]>([]);
  const [selectedExperiment, setSelectedExperiment] = useState<Experiment | null>(null);
  const [revisions, setRevisions] = useState<Awaited<ReturnType<typeof listExperimentRevisions>>["revisions"]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [creatingProject, setCreatingProject] = useState(false);
  const [creatingExperiment, setCreatingExperiment] = useState(false);
  const [accountSettings, setAccountSettings] = useState(false);
  const [showCollaboration, setShowCollaboration] = useState(false);
  const [showRoboticsLab, setShowRoboticsLab] = useState(false);
  const [showEvolutionPanel, setShowEvolutionPanel] = useState(false);
  const [projectTitle, setProjectTitle] = useState("");
  const [projectDescription, setProjectDescription] = useState("");
  const [experimentTitle, setExperimentTitle] = useState("");
  const [specification, setSpecification] = useState<ExperimentSpecification>(emptySpecification);
  const [profileName, setProfileName] = useState(profile.displayName);
  const [profileBio, setProfileBio] = useState(profile.bio);
  const canEditProject = selectedProject !== null
    && ["OWNER", "ADMIN", "EDITOR"].includes(selectedProject.role);
  const canRunExperiments = selectedProject !== null
    && ["OWNER", "ADMIN", "EDITOR", "EXPERIMENT_RUNNER"].includes(selectedProject.role);
  const canManageProject = selectedProject !== null
    && ["OWNER", "ADMIN"].includes(selectedProject.role);

  async function refreshRevisions(projectId: string, experimentId: string) {
    const result = await listExperimentRevisions(projectId, experimentId);
    setRevisions(result.revisions);
  }

  useEffect(() => {
    let active = true;
    listProjects()
      .then((result) => {
        if (active) setProjects(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load your projects.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!selectedProject) {
      setExperiments([]);
      setSelectedExperiment(null);
      setRevisions([]);
      return;
    }
    let active = true;
    listExperiments(selectedProject.id)
      .then((result) => {
        if (active) {
          setExperiments(result);
          setSelectedExperiment((current) =>
            current ? result.find((item) => item.id === current.id) ?? null : null,
          );
        }
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load experiments.");
      });
    return () => {
      active = false;
    };
  }, [selectedProject?.id]);

  useEffect(() => {
    if (!selectedProject || !selectedExperiment) {
      setRevisions([]);
      return;
    }
    let active = true;
    listExperimentRevisions(selectedProject.id, selectedExperiment.id)
      .then((result) => {
        if (active) setRevisions(result.revisions);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load experiment history.");
      });
    return () => {
      active = false;
    };
  }, [selectedProject?.id, selectedExperiment?.id]);

  async function handleCreateProject(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const created = await createProject({ title: projectTitle, description: projectDescription });
      setProjects((current) => [created, ...current]);
      setSelectedProject(created);
      setCreatingProject(false);
      setProjectTitle("");
      setProjectDescription("");
      setExperimentTitle("");
      setSpecification(emptySpecification());
      setNotice("Project created.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't create the project.");
    } finally {
      setBusy(false);
    }
  }

  async function handleSaveProject(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedProject) return;
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError("");
    try {
      const saved = await updateProject(selectedProject.id, {
        title: String(form.get("title") ?? ""),
        description: String(form.get("description") ?? ""),
      });
      setSelectedProject(saved);
      setProjects((current) => current.map((item) => item.id === saved.id ? saved : item));
      setNotice("Project details saved.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't save the project.");
    } finally {
      setBusy(false);
    }
  }

  async function handleArchiveProject() {
    if (!selectedProject || !window.confirm("Archive this project? Its history will remain available read-only.")) {
      return;
    }
    setBusy(true);
    setError("");
    try {
      const saved = await archiveProject(selectedProject.id);
      setSelectedProject(saved);
      setProjects((current) => current.map((item) => item.id === saved.id ? saved : item));
      setNotice("Project archived. Its history is preserved.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't archive the project.");
    } finally {
      setBusy(false);
    }
  }

  async function handleCreateExperiment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedProject) return;
    setBusy(true);
    setError("");
    try {
      const created = await createExperiment(selectedProject.id, {
        title: experimentTitle,
        specification,
      });
      setExperiments((current) => [created, ...current]);
      setSelectedExperiment(created);
      setCreatingExperiment(false);
      setExperimentTitle("");
      setSpecification(created.specification);
      setNotice("Experiment saved as revision 1.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't create the experiment.");
    } finally {
      setBusy(false);
    }
  }

  async function handleSaveExperiment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedProject || !selectedExperiment) return;
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError("");
    try {
      const saved = await updateExperiment(selectedProject.id, selectedExperiment.id, {
        title: String(form.get("experimentTitle") ?? ""),
        specification,
      });
      setSelectedExperiment(saved);
      setExperiments((current) => current.map((item) => item.id === saved.id ? saved : item));
      await refreshRevisions(selectedProject.id, saved.id);
      setNotice(`Saved as revision ${saved.currentRevision}.`);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't save the experiment.");
    } finally {
      setBusy(false);
    }
  }

  async function handleRestore(revisionNumber: number) {
    if (!selectedProject || !selectedExperiment) return;
    if (!window.confirm(`Restore revision ${revisionNumber}? The current version will remain in history.`)) {
      return;
    }
    setBusy(true);
    setError("");
    try {
      const restored = await restoreExperimentRevision(
        selectedProject.id,
        selectedExperiment.id,
        revisionNumber,
      );
      setSelectedExperiment(restored);
      setExperiments((current) => current.map((item) => item.id === restored.id ? restored : item));
      setSpecification(restored.specification);
      await refreshRevisions(selectedProject.id, restored.id);
      setNotice(`Restored as new revision ${restored.currentRevision}.`);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't restore the revision.");
    } finally {
      setBusy(false);
    }
  }

  async function handleSaveProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const saved = await updateProfile({ displayName: profileName, bio: profileBio });
      setProfileName(saved.displayName);
      setProfileBio(saved.bio);
      onProfileChange(saved);
      setNotice("Your profile has been saved.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't save your profile.");
    } finally {
      setBusy(false);
    }
  }

  function openProject(project: Project) {
    setError("");
    setNotice("");
    setSelectedProject(project);
    setSelectedExperiment(null);
    setCreatingExperiment(false);
    setAccountSettings(false);
    setShowRoboticsLab(false);
    setShowEvolutionPanel(false);
  }

  function updateVariable(index: number, patch: Partial<ExperimentVariable>) {
    setSpecification((current) => ({
      ...current,
      variables: current.variables.map((variable, position) =>
        position === index ? { ...variable, ...patch } : variable,
      ),
    }));
  }

  if (loading) {
    return <main className="grid min-h-screen place-items-center bg-paper text-sm text-moss">Loading your projects…</main>;
  }

  return (
    <main className="min-h-screen bg-paper">
      {showCollaboration && selectedProject && (
        <ProjectCollaborationPanel
          archived={selectedProject.status === "ARCHIVED"}
          currentUserEmail={profile.email}
          onClose={() => setShowCollaboration(false)}
          projectId={selectedProject.id}
          projectTitle={selectedProject.title}
          role={selectedProject.role}
        />
      )}
      {selectedProject && !accountSettings && !showRoboticsLab && (
        <button
          type="button"
          className="fixed bottom-6 right-6 z-30 rounded-full bg-ink px-5 py-3 text-sm font-semibold text-white shadow-lg"
          onClick={() => setShowEvolutionPanel(true)}
        >
          Experiment evolution
        </button>
      )}
      {showEvolutionPanel && selectedProject && (
        <div
          className="fixed inset-0 z-40 overflow-y-auto bg-ink/60 p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Experiment evolution"
        >
          <div className="mx-auto my-6 max-w-7xl rounded-3xl bg-paper p-5 shadow-2xl md:p-8">
            <Suspense fallback={<p className="py-12 text-center text-sm text-moss">Loading experiment evolution…</p>}>
              <ExperimentEvolution
                projectId={selectedProject.id}
                projectTitle={selectedProject.title}
                readOnly={selectedProject.status === "ARCHIVED" || !canEditProject}
                onClose={() => setShowEvolutionPanel(false)}
                onExperimentsChanged={(createdExperimentId, created) => {
                  if (created) {
                    setSelectedExperiment(created);
                    setSpecification(created.specification);
                    setCreatingExperiment(false);
                  }
                  listExperiments(selectedProject.id)
                    .then((result) => {
                      setExperiments(result);
                      if (createdExperimentId) {
                        const selected = result.find((item) => item.id === createdExperimentId);
                        if (selected) {
                          setSelectedExperiment(selected);
                          setSpecification(selected.specification);
                        }
                      }
                    })
                    .catch((reason: unknown) => {
                      setError(reason instanceof Error
                        ? `Branch created, but the experiment list couldn't refresh: ${reason.message}`
                        : "Branch created, but the experiment list couldn't refresh.");
                    });
                }}
              />
            </Suspense>
          </div>
        </div>
      )}
      <header className="mx-auto flex max-w-7xl items-center justify-between px-6 py-6 lg:px-10">
        <button
          className="flex items-center gap-3 font-semibold tracking-tight text-ink"
          onClick={() => {
            setSelectedProject(null);
            setSelectedExperiment(null);
            setAccountSettings(false);
            setShowRoboticsLab(false);
          }}
        >
          <span className="grid h-9 w-9 place-items-center rounded-xl bg-moss text-lime">L</span>
          LabVerse <span className="font-normal text-moss">AI</span>
        </button>
        <div className="flex items-center gap-4">
          <span className="hidden text-sm text-slate-500 sm:block">{profile.displayName}</span>
          <button
            className="text-sm font-medium text-moss hover:text-ink"
            onClick={() => {
              setAccountSettings((current) => !current);
              setSelectedProject(null);
              setSelectedExperiment(null);
              setShowRoboticsLab(false);
              setError("");
              setNotice("");
            }}
          >
            {accountSettings ? "Projects" : "Account"}
          </button>
          <button className="text-sm font-medium text-moss hover:text-ink" onClick={onLogout}>
            Sign out
          </button>
        </div>
      </header>

      <section className="mx-auto max-w-7xl px-6 pb-16 pt-8 lg:px-10">
        {accountSettings ? (
          <div className="mx-auto max-w-xl rounded-3xl border border-[#e2e8e1] bg-white p-7 shadow-card sm:p-9">
            <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Account settings</p>
            <h1 className="mt-3 text-3xl font-semibold tracking-tight text-ink">Your profile</h1>
            <form className="mt-7 space-y-5" onSubmit={handleSaveProfile}>
              <label className="field-label">
                Display name
                <input
                  className="field-input"
                  maxLength={80}
                  onChange={(event) => setProfileName(event.target.value)}
                  required
                  value={profileName}
                />
              </label>
              <label className="field-label">
                Email
                <input className="field-input bg-slate-50 text-slate-500" readOnly value={profile.email} />
              </label>
              <label className="field-label">
                About you
                <textarea
                  className="field-input min-h-28 resize-y"
                  maxLength={280}
                  onChange={(event) => setProfileBio(event.target.value)}
                  value={profileBio}
                />
              </label>
              <button className="button-primary" disabled={busy} type="submit">
                {busy ? "Saving…" : "Save profile"}
              </button>
            </form>
          </div>
        ) : selectedExperiment && selectedProject ? (
          <div>
            <button
              className="text-sm font-medium text-moss hover:text-ink"
              onClick={() => setSelectedExperiment(null)}
            >
              ← {selectedProject.title}
            </button>
            <div className="mt-6 grid gap-8 xl:grid-cols-[minmax(0,1fr)_20rem]">
              <div className="rounded-3xl border border-[#e2e8e1] bg-white p-7 shadow-card sm:p-9">
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div>
                    <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Experiment specification</p>
                    <h1 className="mt-3 text-3xl font-semibold tracking-tight text-ink">{selectedExperiment.title}</h1>
                  </div>
                  <span className="rounded-full bg-lime/50 px-3 py-1 text-xs font-medium text-moss">
                    Revision {selectedExperiment.currentRevision}
                  </span>
                </div>
                {selectedProject.status === "ARCHIVED" && (
                  <p className="mt-5 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
                    This project is archived. Its experiments are available read-only.
                  </p>
                )}
                <form
                  className="mt-7 space-y-5"
                  key={`${selectedExperiment.id}-${selectedExperiment.currentRevision}`}
                  onSubmit={handleSaveExperiment}
                >
                  <label className="field-label">
                    Experiment title
                    <input
                      className="field-input"
                      defaultValue={selectedExperiment.title}
                      disabled={!canEditProject}
                      maxLength={120}
                      name="experimentTitle"
                      required
                    />
                  </label>
                  <SpecificationFields
                    disabled={!canEditProject}
                    onChange={setSpecification}
                    onUpdateVariable={updateVariable}
                    specification={specification}
                  />
                  {selectedProject.status === "ACTIVE" && canEditProject && (
                    <button className="button-primary" disabled={busy} type="submit">
                      {busy ? "Saving…" : "Save new revision"}
                    </button>
                  )}
                </form>
              </div>
              <RevisionHistory
                busy={busy}
                onRestore={handleRestore}
                revisions={revisions}
                selectedRevision={selectedExperiment.currentRevision}
              />
            </div>
            {selectedExperiment.specification.domain === "BIOLOGY" && (
              <BiologyPopulationGrowth
                experimentId={selectedExperiment.id}
                experimentRevision={selectedExperiment.currentRevision}
                key={selectedExperiment.id}
                projectId={selectedProject.id}
                readOnly={selectedProject.status === "ARCHIVED" || !canRunExperiments}
              />
            )}
            {selectedExperiment.specification.domain === "PHYSICS" && (
              <Suspense fallback={<p className="mt-8 rounded-2xl bg-white p-6 text-sm text-slate-500">Loading 3D universe tools…</p>}>
                <UniverseSimulator
                  experimentId={selectedExperiment.id}
                  experimentRevision={selectedExperiment.currentRevision}
                  key={selectedExperiment.id}
                  projectId={selectedProject.id}
                  readOnly={selectedProject.status === "ARCHIVED" || !canRunExperiments}
                />
              </Suspense>
            )}
            <SyntheticMeasurements
              experimentId={selectedExperiment.id}
              experimentRevision={selectedExperiment.currentRevision}
              key={`${selectedExperiment.id}-synthetic-measurements`}
              projectId={selectedProject.id}
              readOnly={selectedProject.status === "ARCHIVED" || !canRunExperiments}
            />
            <ResearchPapers
              experimentId={selectedExperiment.id}
              experimentRevision={selectedExperiment.currentRevision}
              key={`${selectedExperiment.id}-research-papers`}
              projectId={selectedProject.id}
              readOnly={selectedProject.status === "ARCHIVED" || !canEditProject}
            />
          </div>
        ) : selectedProject ? (
          <div>
            <button
              className="text-sm font-medium text-moss hover:text-ink"
              onClick={() => {
                setSelectedProject(null);
                setSelectedExperiment(null);
                setShowRoboticsLab(false);
              }}
            >
              ← All projects
            </button>
            <div className="mt-6 grid gap-8 xl:grid-cols-[minmax(0,1fr)_22rem]">
              <div>
                <div className="rounded-3xl border border-[#e2e8e1] bg-white p-7 shadow-card sm:p-9">
                  <div className="flex flex-wrap items-start justify-between gap-4">
                    <div>
                      <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">
                        {selectedProject.status === "ACTIVE" ? "Research project" : "Archived project"}
                      </p>
                      <h1 className="mt-3 text-3xl font-semibold tracking-tight text-ink">{selectedProject.title}</h1>
                    </div>
                    {(selectedProject.status === "ACTIVE" && canManageProject) && (
                      <button
                        className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-600 hover:bg-paper"
                        disabled={busy}
                        onClick={handleArchiveProject}
                      >
                        Archive
                      </button>
                    )}
                    <button
                      className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-paper"
                      onClick={() => setShowCollaboration(true)}
                      type="button"
                    >
                      Collaboration · {selectedProject.role.toLowerCase().replace(/_/g, " ")}
                    </button>
                  </div>
                  {selectedProject.status === "ACTIVE" && canEditProject ? (
                    <form className="mt-6 grid gap-4 md:grid-cols-[1fr_1.5fr_auto]" onSubmit={handleSaveProject}>
                      <label className="field-label">
                        Project title
                        <input
                          className="field-input"
                          defaultValue={selectedProject.title}
                          maxLength={120}
                          name="title"
                          required
                        />
                      </label>
                      <label className="field-label">
                        Description
                        <input
                          className="field-input"
                          defaultValue={selectedProject.description}
                          maxLength={1000}
                          name="description"
                        />
                      </label>
                      <button className="button-primary self-end" disabled={busy} type="submit">Save</button>
                    </form>
                  ) : (
                    <p className="mt-4 text-sm leading-6 text-slate-600">{selectedProject.description || "No description."}</p>
                  )}
                  <div className="mt-8 flex flex-wrap items-center justify-between gap-4 border-t border-[#e7ece5] pt-6">
                    <div>
                      <h2 className="text-lg font-semibold text-ink">Experiments</h2>
                      <p className="mt-1 text-sm text-slate-500">
                        Biology population models and Physics universe simulations can be linked to experiment plans.
                      </p>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      <button
                        className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-paper"
                        onClick={() => {
                          setShowRoboticsLab((current) => !current);
                          setCreatingExperiment(false);
                        }}
                        type="button"
                      >
                        {showRoboticsLab ? "Close Robotics Lab" : "Robotics Lab"}
                      </button>
                      {selectedProject.status === "ACTIVE" && canEditProject && (
                        <button
                          className="button-primary"
                          onClick={() => {
                            setSpecification(emptySpecification());
                            setExperimentTitle("");
                            setCreatingExperiment(true);
                            setSelectedExperiment(null);
                            setShowRoboticsLab(false);
                          }}
                        >
                          New experiment
                        </button>
                      )}
                    </div>
                  </div>
                </div>

                {creatingExperiment && selectedProject.status === "ACTIVE" && canEditProject && (
                  <form className="mt-6 rounded-3xl border border-[#e2e8e1] bg-white p-7 shadow-card sm:p-9" onSubmit={handleCreateExperiment}>
                    <div className="flex items-start justify-between gap-4">
                      <div>
                        <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">New experiment</p>
                        <h2 className="mt-3 text-2xl font-semibold tracking-tight text-ink">Describe the plan</h2>
                      </div>
                      <button className="text-sm text-slate-500 hover:text-ink" onClick={() => setCreatingExperiment(false)} type="button">
                        Cancel
                      </button>
                    </div>
                    <label className="field-label mt-6">
                      Experiment title
                      <input
                        autoFocus
                        className="field-input"
                        maxLength={120}
                        onChange={(event) => setExperimentTitle(event.target.value)}
                        required
                        value={experimentTitle}
                      />
                    </label>
                    <SpecificationFields
                      disabled={false}
                      onChange={setSpecification}
                      onUpdateVariable={updateVariable}
                      specification={specification}
                    />
                    <button className="button-primary mt-6" disabled={busy} type="submit">
                      {busy ? "Saving…" : "Save experiment"}
                    </button>
                  </form>
                )}

                <div className="mt-6 space-y-3">
                  {experiments.length === 0 && !creatingExperiment ? (
                    <div className="rounded-3xl border border-dashed border-[#cbd8c8] bg-white/70 px-6 py-12 text-center">
                      <h3 className="font-semibold text-ink">No experiments yet</h3>
                      <p className="mt-2 text-sm text-slate-500">Save a structured experiment plan to start the project history.</p>
                    </div>
                  ) : experiments.map((experiment) => (
                    <button
                      className="flex w-full items-center justify-between gap-4 rounded-2xl border border-[#e2e8e1] bg-white px-5 py-4 text-left transition hover:border-moss/40 hover:shadow-card"
                      key={experiment.id}
                      onClick={() => {
                        setCreatingExperiment(false);
                        setShowRoboticsLab(false);
                        setSelectedExperiment(experiment);
                        setSpecification(experiment.specification);
                        setError("");
                      }}
                    >
                      <span>
                        <span className="block font-medium text-ink">{experiment.title}</span>
                        <span className="mt-1 block text-sm text-slate-500">
                          {domainLabels[experiment.specification.domain]} · {experiment.specification.researchQuestion}
                        </span>
                      </span>
                      <span className="shrink-0 text-xs text-slate-500">v{experiment.currentRevision} →</span>
                    </button>
                  ))}
                </div>
              </div>

              <aside className="h-fit rounded-3xl border border-[#e2e8e1] bg-white p-6 shadow-card">
                <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Project record</p>
                <dl className="mt-5 space-y-4 text-sm">
                  <div>
                    <dt className="text-slate-500">Created</dt>
                    <dd className="mt-1 font-medium text-ink">{formatDate(selectedProject.createdAt)}</dd>
                  </div>
                  <div>
                    <dt className="text-slate-500">Status</dt>
                    <dd className="mt-1 font-medium text-ink">{selectedProject.status === "ACTIVE" ? "Active" : "Archived"}</dd>
                  </div>
                  <div>
                    <dt className="text-slate-500">Experiments</dt>
                    <dd className="mt-1 font-medium text-ink">{experiments.length}</dd>
                  </div>
                </dl>
              </aside>
            </div>
            {showRoboticsLab && (
              <Suspense fallback={<p className="mt-8 rounded-2xl bg-white p-6 text-sm text-slate-500">Loading robotics tools…</p>}>
                <RoboticsLab
                  key={selectedProject.id}
                  projectId={selectedProject.id}
                  readOnly={selectedProject.status === "ARCHIVED" || !canRunExperiments}
                  canEdit={canEditProject}
                />
              </Suspense>
            )}
          </div>
        ) : (
          <div>
            <CollaborationInbox
              onAccepted={() => {
                listProjects()
                  .then(setProjects)
                  .catch((reason: unknown) => setError(
                    reason instanceof Error ? reason.message : "Invitation accepted, but projects couldn't be refreshed.",
                  ));
              }}
            />
            <div className="flex flex-wrap items-end justify-between gap-5">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.2em] text-moss">Research workspace</p>
                <h1 className="mt-3 text-4xl font-semibold tracking-tight text-ink sm:text-5xl">
                  Your projects, {profile.displayName}.
                </h1>
                <p className="mt-3 max-w-xl text-sm leading-6 text-slate-600">
                  Organize experiment plans and explore bounded scientific models. Synthetic measurement generation
                  requires a configured provider adapter.
                </p>
              </div>
              <button
                className="button-primary"
                onClick={() => {
                  setProjectTitle("");
                  setProjectDescription("");
                  setCreatingProject(true);
                  setError("");
                }}
              >
                Create project <span aria-hidden="true">+</span>
              </button>
            </div>

            {creatingProject && (
              <form className="mt-8 grid gap-4 rounded-3xl border border-[#e2e8e1] bg-white p-6 shadow-card md:grid-cols-[1fr_1.5fr_auto] md:items-end" onSubmit={handleCreateProject}>
                <label className="field-label">
                  Project title
                  <input
                    autoFocus
                    className="field-input"
                    maxLength={120}
                    onChange={(event) => setProjectTitle(event.target.value)}
                    required
                    value={projectTitle}
                  />
                </label>
                <label className="field-label">
                  Description <span className="font-normal text-slate-400">(optional)</span>
                  <input
                    className="field-input"
                    maxLength={1000}
                    onChange={(event) => setProjectDescription(event.target.value)}
                    value={projectDescription}
                  />
                </label>
                <div className="flex gap-2">
                  <button className="button-primary" disabled={busy} type="submit">{busy ? "Creating…" : "Create"}</button>
                  <button className="rounded-xl border border-slate-200 px-4 py-3 text-sm text-slate-600" onClick={() => setCreatingProject(false)} type="button">
                    Cancel
                  </button>
                </div>
              </form>
            )}

            {projects.length === 0 ? (
              <div className="mt-10 rounded-3xl border border-dashed border-[#cbd8c8] bg-white/70 px-6 py-16 text-center">
                <span className="mx-auto grid h-12 w-12 place-items-center rounded-2xl bg-lime/50 text-xl text-moss">✳</span>
                <h2 className="mt-5 text-lg font-semibold text-ink">A clear place for your next question</h2>
                <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-slate-500">
                  Create a private research project, then add structured experiment plans and keep their revisions together.
                </p>
                {!creatingProject && (
                  <button className="button-primary mt-6" onClick={() => setCreatingProject(true)}>
                    Create your first project
                  </button>
                )}
              </div>
            ) : (
              <div className="mt-9 grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                {projects.map((project) => (
                  <button
                    className="group rounded-3xl border border-[#e2e8e1] bg-white p-6 text-left shadow-card transition hover:-translate-y-0.5 hover:border-moss/40"
                    key={project.id}
                    onClick={() => openProject(project)}
                  >
                    <div className="flex items-start justify-between gap-4">
                      <span className="grid h-11 w-11 place-items-center rounded-2xl bg-moss text-lg text-lime">◈</span>
                      <span className={`rounded-full px-3 py-1 text-[11px] font-medium ${project.status === "ACTIVE" ? "bg-lime/40 text-moss" : "bg-slate-100 text-slate-500"}`}>
                        {project.status === "ACTIVE" ? "Active" : "Archived"}
                      </span>
                    </div>
                    <h2 className="mt-5 text-lg font-semibold text-ink group-hover:text-moss">{project.title}</h2>
                    <p className="mt-2 min-h-10 text-sm leading-5 text-slate-500">
                      {project.description || "No description yet."}
                    </p>
                    <p className="mt-5 border-t border-[#edf0eb] pt-4 text-xs text-slate-500">
                      Updated {formatDate(project.updatedAt)}
                    </p>
                  </button>
                ))}
              </div>
            )}
          </div>
        )}
      </section>
      <Feedback error={error} notice={notice} />
    </main>
  );
}

function SpecificationFields({
  disabled,
  onChange,
  onUpdateVariable,
  specification,
}: {
  disabled: boolean;
  onChange: (value: ExperimentSpecification) => void;
  onUpdateVariable: (index: number, patch: Partial<ExperimentVariable>) => void;
  specification: ExperimentSpecification;
}) {
  return (
    <div className="mt-5 space-y-5">
      <label className="field-label">
        Scientific domain
        <select
          className="field-input"
          disabled={disabled}
          onChange={(event) => onChange({ ...specification, domain: event.target.value as ResearchDomain })}
          value={specification.domain}
        >
          {Object.entries(domainLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select>
      </label>
      <label className="field-label">
        Research question
        <textarea
          className="field-input min-h-24 resize-y"
          disabled={disabled}
          maxLength={2000}
          onChange={(event) => onChange({ ...specification, researchQuestion: event.target.value })}
          required
          value={specification.researchQuestion}
        />
      </label>
      <label className="field-label">
        Hypothesis <span className="font-normal text-slate-400">(optional)</span>
        <textarea
          className="field-input min-h-20 resize-y"
          disabled={disabled}
          maxLength={4000}
          onChange={(event) => onChange({ ...specification, hypothesis: event.target.value })}
          value={specification.hypothesis}
        />
      </label>
      <label className="field-label">
        Methodology <span className="font-normal text-slate-400">(optional)</span>
        <textarea
          className="field-input min-h-24 resize-y"
          disabled={disabled}
          maxLength={10000}
          onChange={(event) => onChange({ ...specification, methodology: event.target.value })}
          value={specification.methodology}
        />
      </label>
      <div>
        <div className="flex items-center justify-between gap-4">
          <div>
            <h3 className="text-sm font-medium text-ink">Variables</h3>
            <p className="mt-1 text-xs text-slate-500">Independent, dependent, or control variables.</p>
          </div>
          {!disabled && specification.variables.length < 32 && (
            <button
              className="rounded-lg border border-slate-200 px-3 py-2 text-xs font-medium text-moss hover:bg-paper"
              onClick={() => onChange({
                ...specification,
                variables: [...specification.variables, { name: "", role: "INDEPENDENT", unit: "", description: "" }],
              })}
              type="button"
            >
              Add variable
            </button>
          )}
        </div>
        {specification.variables.length === 0 ? (
          <p className="mt-3 rounded-xl bg-paper px-4 py-3 text-sm text-slate-500">No variables added.</p>
        ) : (
          <div className="mt-3 space-y-3">
            {specification.variables.map((variable, index) => (
              <div className="grid gap-3 rounded-2xl bg-paper p-4 sm:grid-cols-2" key={`${index}-${variable.name}`}>
                <label className="field-label">
                  Name
                  <input
                    className="field-input"
                    disabled={disabled}
                    maxLength={100}
                    onChange={(event) => onUpdateVariable(index, { name: event.target.value })}
                    required
                    value={variable.name}
                  />
                </label>
                <label className="field-label">
                  Role
                  <select
                    className="field-input"
                    disabled={disabled}
                    onChange={(event) => onUpdateVariable(index, { role: event.target.value as VariableRole })}
                    value={variable.role}
                  >
                    {Object.entries(roleLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                  </select>
                </label>
                <label className="field-label">
                  Unit <span className="font-normal text-slate-400">(optional)</span>
                  <input
                    className="field-input"
                    disabled={disabled}
                    maxLength={40}
                    onChange={(event) => onUpdateVariable(index, { unit: event.target.value })}
                    value={variable.unit}
                  />
                </label>
                <label className="field-label">
                  Notes <span className="font-normal text-slate-400">(optional)</span>
                  <input
                    className="field-input"
                    disabled={disabled}
                    maxLength={500}
                    onChange={(event) => onUpdateVariable(index, { description: event.target.value })}
                    value={variable.description}
                  />
                </label>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function RevisionHistory({
  busy,
  onRestore,
  revisions,
  selectedRevision,
}: {
  busy: boolean;
  onRestore: (revisionNumber: number) => void;
  revisions: Awaited<ReturnType<typeof listExperimentRevisions>>["revisions"];
  selectedRevision: number;
}) {
  return (
    <aside className="h-fit rounded-3xl border border-[#e2e8e1] bg-white p-6 shadow-card">
      <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Revision history</p>
      <p className="mt-2 text-sm text-slate-500">Every save is preserved. Restoring adds a new revision.</p>
      <ol className="mt-5 space-y-3">
        {revisions.map((revision) => (
          <li className="rounded-2xl bg-paper p-4" key={revision.revisionNumber}>
            <div className="flex items-center justify-between gap-2">
              <span className="text-sm font-semibold text-ink">Revision {revision.revisionNumber}</span>
              {revision.revisionNumber === selectedRevision && (
                <span className="text-[10px] font-medium uppercase tracking-wide text-moss">Current</span>
              )}
            </div>
            <p className="mt-1 text-sm text-slate-600">{revision.title}</p>
            <p className="mt-1 text-xs text-slate-500">{formatDate(revision.createdAt)}</p>
            {revision.revisionNumber !== selectedRevision && (
              <button
                className="mt-3 text-xs font-medium text-moss hover:text-ink"
                disabled={busy}
                onClick={() => onRestore(revision.revisionNumber)}
              >
                Restore this revision
              </button>
            )}
          </li>
        ))}
        {revisions.length === 0 && (
          <li className="rounded-xl bg-paper px-4 py-3 text-sm text-slate-500">No saved revisions.</li>
        )}
      </ol>
    </aside>
  );
}

function Feedback({ error, notice }: { error: string; notice: string }) {
  if (!error && !notice) return null;
  return (
    <div aria-live="polite" className="fixed bottom-5 left-1/2 z-20 w-[min(90vw,32rem)] -translate-x-1/2">
      {error ? (
        <p className="rounded-xl border border-red-200 bg-white px-4 py-3 text-sm text-red-700 shadow-card">{error}</p>
      ) : (
        <p className="rounded-xl border border-[#cadcc5] bg-white px-4 py-3 text-sm text-moss shadow-card">{notice}</p>
      )}
    </div>
  );
}
