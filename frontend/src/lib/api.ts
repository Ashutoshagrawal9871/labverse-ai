export interface Profile {
  email: string;
  displayName: string;
  bio: string;
  createdAt: string;
}

export interface AuthProviders {
  google: boolean;
  github: boolean;
}

export type ProjectStatus = "ACTIVE" | "ARCHIVED";
export type ResearchDomain = "BIOLOGY" | "CHEMISTRY" | "PHYSICS" | "MOLECULAR_SCIENCE" | "OTHER";
export type VariableRole = "INDEPENDENT" | "DEPENDENT" | "CONTROL";

export interface Project {
  id: string;
  title: string;
  description: string;
  status: ProjectStatus;
  role: ProjectRole;
  createdAt: string;
  updatedAt: string;
}

export type ProjectRole = "OWNER" | "ADMIN" | "EDITOR" | "EXPERIMENT_RUNNER" | "REVIEWER" | "VIEWER";

export interface ProjectMember {
  userId: string;
  email: string;
  displayName: string;
  role: ProjectRole;
  joinedAt: string;
}

export interface CollaborationInvitation {
  id: string;
  projectId: string;
  projectTitle: string;
  inviteeEmail: string;
  inviterName: string;
  role: Exclude<ProjectRole, "OWNER">;
  status: "PENDING" | "ACCEPTED" | "DECLINED" | "REVOKED";
  createdAt: string;
}

export interface ProjectComment {
  id: string;
  projectId: string;
  authorId: string;
  authorName: string;
  body: string;
  createdAt: string;
  updatedAt: string;
}

export interface ExperimentVariable {
  name: string;
  role: VariableRole;
  unit: string;
  description: string;
}

export interface ExperimentSpecification {
  domain: ResearchDomain;
  researchQuestion: string;
  hypothesis: string;
  methodology: string;
  variables: ExperimentVariable[];
}

export interface Experiment {
  id: string;
  projectId: string;
  title: string;
  specification: ExperimentSpecification;
  currentRevision: number;
  createdAt: string;
  updatedAt: string;
}

export interface ExperimentRevision {
  revisionNumber: number;
  title: string;
  specification: ExperimentSpecification;
  createdAt: string;
}

export interface PopulationGrowthParameters {
  initialPopulation: number;
  carryingCapacity: number;
  intrinsicGrowthRatePerDay: number;
  durationDays: number;
  timeStepDays: number;
}

export interface PopulationGrowthSample {
  timeDays: number;
  population: number;
  growthRateIndividualsPerDay: number;
}

export interface PopulationGrowthRunSummary {
  id: string;
  experimentRevision: number;
  modelKey: string;
  modelVersion: string;
  durationDays: number;
  initialPopulation: number;
  finalPopulation: number;
  percentChange: number;
  createdAt: string;
}

export interface PopulationGrowthRun {
  id: string;
  experimentId: string;
  experimentRevision: number;
  modelKey: string;
  modelVersion: string;
  parameters: PopulationGrowthParameters;
  results: {
    durationDays: number;
    initialPopulation: number;
    finalPopulation: number;
    percentChange: number;
    finalGrowthRateIndividualsPerDay: number;
    samples: PopulationGrowthSample[];
  };
  createdAt: string;
}

export interface UniverseBody {
  name: string;
  massSolar: number;
  positionXAu: number;
  positionYAu: number;
  positionZAu: number;
  velocityXAuPerYear: number;
  velocityYAuPerYear: number;
  velocityZAuPerYear: number;
}

export interface UniverseParameters {
  bodies: UniverseBody[];
  durationYears: number;
  timeStepYears: number;
}

export interface UniversePosition {
  xAu: number;
  yAu: number;
  zAu: number;
}

export interface UniverseSample {
  timeYears: number;
  positions: UniversePosition[];
  kineticEnergy: number;
  potentialEnergy: number;
  totalEnergy: number;
}

export interface UniverseRunSummary {
  id: string;
  experimentRevision: number;
  modelKey: string;
  modelVersion: string;
  objectCount: number;
  durationYears: number;
  initialTotalEnergy: number;
  finalTotalEnergy: number;
  createdAt: string;
}

export interface UniverseRun {
  id: string;
  experimentId: string;
  experimentRevision: number;
  modelKey: string;
  modelVersion: string;
  parameters: UniverseParameters;
  results: {
    durationYears: number;
    samples: UniverseSample[];
  };
  createdAt: string;
}

export interface MeasurementGenerationAvailability {
  available: boolean;
  requiresExternalProcessingConsent: boolean;
  message: string;
}

export interface MeasurementRunRequest {
  observationCount: number;
  confirmExternalProcessing: boolean;
}

export interface SyntheticMeasurementRunSummary {
  id: string;
  experimentRevision: number;
  providerKey: string;
  modelKey: string;
  observationCount: number;
  createdAt: string;
}

export interface SyntheticMeasurementRun {
  id: string;
  experimentId: string;
  experimentRevision: number;
  providerKey: string;
  modelKey: string;
  adapterVersion: string;
  request: MeasurementRunRequest;
  results: {
    variables: ExperimentVariable[];
    observations: string[][];
  };
  synthetic: true;
  warning: string;
  createdAt: string;
}

export interface ResearchPaperDraftSummary {
  id: string;
  title: string;
  revisionNumber: number;
  experimentRevision: number;
  sourceCount: number;
  aiAssisted: boolean;
  createdAt: string;
  updatedAt: string;
}

export type ResearchPaperSourceType =
  | "SYNTHETIC_MEASUREMENTS"
  | "POPULATION_GROWTH"
  | "UNIVERSE_SIMULATION"
  | "ROBOTICS_SIMULATION";

export interface ResearchPaperSourceOption {
  type: ResearchPaperSourceType;
  runId: string;
  label: string;
  sourceRevision: number;
  providerKey: string | null;
  modelKey: string;
  modelVersion: string | null;
  adapterVersion: string | null;
  synthetic: boolean;
  createdAt: string;
}

export interface ResearchPaperFigure {
  title: string;
  xAxisLabel: string;
  yAxisLabel: string;
  series: { name: string; points: { x: number; y: number }[] }[];
}

export interface ResearchPaperSourceSnapshot extends ResearchPaperSourceOption {
  resultSummary: string;
  tableMarkdown: string;
  figure: ResearchPaperFigure | null;
}

export interface ResearchPaperDraft extends ResearchPaperDraftSummary {
  projectId: string;
  experimentId: string;
  sourceSnapshots: ResearchPaperSourceSnapshot[];
  aiProviderKey: string | null;
  aiModelKey: string | null;
  manuscriptMarkdown: string;
}

export interface ResearchPaperRevision {
  revisionNumber: number;
  title: string;
  aiAssisted: boolean;
  createdAt: string;
}

export interface ResearchPaperGenerationAvailability {
  available: boolean;
  requiresExternalProcessingConsent: boolean;
  message: string;
}

export interface RobotArmDesignParameters {
  upperArmLengthMm: number;
  forearmLengthMm: number;
  upperArmMassKg: number;
  forearmMassKg: number;
  gripperMassKg: number;
  maxPayloadKg: number;
  gripperOpeningMm: number;
  shoulderRatedTorqueNm: number;
  elbowRatedTorqueNm: number;
  shoulderMinDegrees: number;
  shoulderMaxDegrees: number;
  elbowMinDegrees: number;
  elbowMaxDegrees: number;
  linkMaterial: string;
}

export interface RobotArmPoint {
  xMm: number;
  zMm: number;
}

export interface RobotArmSimulationParameters {
  start: RobotArmPoint;
  end: RobotArmPoint;
  payloadKg: number;
  durationSeconds: number;
  sampleCount: number;
}

export interface RobotArmSample {
  timeSeconds: number;
  shoulderAngleDegrees: number;
  elbowAngleDegrees: number;
  endEffectorXmm: number;
  endEffectorZmm: number;
  requiredShoulderTorqueNm: number;
  requiredElbowTorqueNm: number;
}

export interface RobotArmFeasibility {
  shoulderRequiredTorqueNm: number;
  elbowRequiredTorqueNm: number;
  shoulderRatedTorqueNm: number;
  elbowRatedTorqueNm: number;
  safetyFactor: number;
  withinRating: boolean;
  warnings: string[];
}

export interface RobotDesignSummary {
  id: string;
  currentRevision: number;
  title: string;
  naturalLanguageSpecification: string;
  createdAt: string;
  updatedAt: string;
}

export interface RobotDesignRevision {
  designId: string;
  revisionNumber: number;
  title: string;
  naturalLanguageSpecification: string;
  parameters: RobotArmDesignParameters;
  sourceRepositoryUrl: string | null;
  sourceLicense: string | null;
  feasibility: RobotArmFeasibility;
  feasibilityModelVersion: string;
  createdAt: string;
}

export interface RobotSimulationRunSummary {
  id: string;
  designRevision: number;
  modelKey: string;
  modelVersion: string;
  sampleCount: number;
  torqueWithinRating: boolean;
  createdAt: string;
}

export interface RobotSimulationRun {
  id: string;
  designId: string;
  designRevision: number;
  modelKey: string;
  modelVersion: string;
  parameters: RobotArmSimulationParameters;
  results: {
    durationSeconds: number;
    samples: RobotArmSample[];
    peakShoulderTorqueNm: number;
    peakElbowTorqueNm: number;
    safetyFactor: number;
    torqueWithinRating: boolean;
    warnings: string[];
  };
  createdAt: string;
}

export interface RobotDesignSaveRequest {
  title: string;
  naturalLanguageSpecification: string;
  parameters: RobotArmDesignParameters;
  sourceRepositoryUrl: string | null;
  sourceLicense: string | null;
}

interface ApiError {
  message?: string;
}

let csrfToken = "";
let csrfHeader = "X-CSRF-TOKEN";

export async function initializeCsrf(): Promise<void> {
  const response = await fetch("/api/csrf", { credentials: "include" });
  if (!response.ok) {
    throw new Error("Couldn't initialize secure sign-in. Please reload and try again.");
  }
  const data = (await response.json()) as { token: string; headerName: string };
  csrfToken = data.token;
  csrfHeader = data.headerName;
}

export async function getProviders(): Promise<AuthProviders> {
  const response = await fetch("/api/auth/providers");
  if (!response.ok) throw new Error("Couldn't load sign-in options.");
  return (await response.json()) as AuthProviders;
}

export async function getProfile(): Promise<Profile | null> {
  const response = await fetch("/api/me", { credentials: "include" });
  if (response.status === 401) return null;
  if (!response.ok) throw new Error("Couldn't load your account.");
  return (await response.json()) as Profile;
}

async function errorMessage(response: Response): Promise<string> {
  const body = (await response.json().catch(() => ({}))) as ApiError;
  return body.message ?? "Something went wrong. Please try again.";
}

export async function register(input: {
  email: string;
  displayName: string;
  password: string;
}): Promise<void> {
  const response = await fetch("/api/auth/register", {
    method: "POST",
    credentials: "include",
    headers: { "Content-Type": "application/json", [csrfHeader]: csrfToken },
    body: JSON.stringify(input),
  });
  if (!response.ok) throw new Error(await errorMessage(response));
}

export async function login(email: string, password: string): Promise<void> {
  const body = new URLSearchParams({ email, password });
  const response = await fetch("/api/auth/login", {
    method: "POST",
    credentials: "include",
    headers: {
      "Content-Type": "application/x-www-form-urlencoded",
      [csrfHeader]: csrfToken,
    },
    body,
  });
  if (!response.ok) throw new Error(await errorMessage(response));
  await initializeCsrf();
}

export async function updateProfile(input: {
  displayName: string;
  bio: string;
}): Promise<Profile> {
  const response = await fetch("/api/me", {
    method: "PUT",
    credentials: "include",
    headers: {
      "Content-Type": "application/json",
      [csrfHeader]: csrfToken,
    },
    body: JSON.stringify(input),
  });
  if (!response.ok) throw new Error(await errorMessage(response));
  return (await response.json()) as Profile;
}

export async function logout(): Promise<void> {
  const response = await fetch("/api/auth/logout", {
    method: "POST",
    credentials: "include",
    headers: { [csrfHeader]: csrfToken },
  });
  if (!response.ok) throw new Error(await errorMessage(response));
  await initializeCsrf();
}

async function requestJson<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    credentials: "include",
    headers: {
      ...(init?.body ? { "Content-Type": "application/json" } : {}),
      ...(init?.method && init.method !== "GET" ? { [csrfHeader]: csrfToken } : {}),
    },
  });
  if (!response.ok) throw new Error(await errorMessage(response));
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export function listProjects(): Promise<Project[]> {
  return requestJson("/api/projects");
}

export function createProject(input: { title: string; description: string }): Promise<Project> {
  return requestJson("/api/projects", { method: "POST", body: JSON.stringify(input) });
}

export function updateProject(
  projectId: string,
  input: { title: string; description: string },
): Promise<Project> {
  return requestJson(`/api/projects/${projectId}`, { method: "PUT", body: JSON.stringify(input) });
}

export function archiveProject(projectId: string): Promise<Project> {
  return requestJson(`/api/projects/${projectId}/archive`, { method: "POST" });
}

export function listProjectMembers(projectId: string): Promise<ProjectMember[]> {
  return requestJson(`/api/projects/${projectId}/collaborators`);
}

export function listProjectInvitations(projectId: string): Promise<CollaborationInvitation[]> {
  return requestJson(`/api/projects/${projectId}/collaboration/invitations`);
}

export function inviteCollaborator(
  projectId: string,
  input: { email: string; role: Exclude<ProjectRole, "OWNER"> },
): Promise<CollaborationInvitation> {
  return requestJson(`/api/projects/${projectId}/collaboration/invitations`, {
    method: "POST",
    body: JSON.stringify(input),
  });
}

export function revokeCollaborationInvitation(projectId: string, invitationId: string): Promise<void> {
  return requestJson(`/api/projects/${projectId}/collaboration/invitations/${invitationId}`, {
    method: "DELETE",
  });
}

export function changeCollaboratorRole(
  projectId: string,
  userId: string,
  role: Exclude<ProjectRole, "OWNER">,
): Promise<void> {
  return requestJson(`/api/projects/${projectId}/collaborators/${userId}`, {
    method: "PATCH",
    body: JSON.stringify({ role }),
  });
}

export function removeCollaborator(projectId: string, userId: string): Promise<void> {
  return requestJson(`/api/projects/${projectId}/collaborators/${userId}`, { method: "DELETE" });
}

export function listIncomingInvitations(): Promise<CollaborationInvitation[]> {
  return requestJson("/api/collaboration/invitations");
}

export function acceptCollaborationInvitation(invitationId: string): Promise<CollaborationInvitation> {
  return requestJson(`/api/collaboration/invitations/${invitationId}/accept`, { method: "POST" });
}

export function declineCollaborationInvitation(invitationId: string): Promise<void> {
  return requestJson(`/api/collaboration/invitations/${invitationId}/decline`, { method: "POST" });
}

export function listProjectComments(projectId: string): Promise<ProjectComment[]> {
  return requestJson(`/api/projects/${projectId}/comments`);
}

export function addProjectComment(projectId: string, body: string): Promise<ProjectComment> {
  return requestJson(`/api/projects/${projectId}/comments`, {
    method: "POST",
    body: JSON.stringify({ body }),
  });
}

export function editProjectComment(projectId: string, commentId: string, body: string): Promise<ProjectComment> {
  return requestJson(`/api/projects/${projectId}/comments/${commentId}`, {
    method: "PUT",
    body: JSON.stringify({ body }),
  });
}

export function deleteProjectComment(projectId: string, commentId: string): Promise<void> {
  return requestJson(`/api/projects/${projectId}/comments/${commentId}`, { method: "DELETE" });
}

export function listExperiments(projectId: string): Promise<Experiment[]> {
  return requestJson(`/api/projects/${projectId}/experiments`);
}

export function createExperiment(
  projectId: string,
  input: { title: string; specification: ExperimentSpecification },
): Promise<Experiment> {
  return requestJson(`/api/projects/${projectId}/experiments`, {
    method: "POST",
    body: JSON.stringify(input),
  });
}

export function updateExperiment(
  projectId: string,
  experimentId: string,
  input: { title: string; specification: ExperimentSpecification },
): Promise<Experiment> {
  return requestJson(`/api/projects/${projectId}/experiments/${experimentId}`, {
    method: "PUT",
    body: JSON.stringify(input),
  });
}

export function listExperimentRevisions(
  projectId: string,
  experimentId: string,
): Promise<{ revisions: ExperimentRevision[] }> {
  return requestJson(`/api/projects/${projectId}/experiments/${experimentId}/revisions`);
}

export function restoreExperimentRevision(
  projectId: string,
  experimentId: string,
  revisionNumber: number,
): Promise<Experiment> {
  return requestJson(
    `/api/projects/${projectId}/experiments/${experimentId}/revisions/${revisionNumber}/restore`,
    { method: "POST" },
  );
}

export function listPopulationGrowthRuns(
  projectId: string,
  experimentId: string,
): Promise<PopulationGrowthRunSummary[]> {
  return requestJson(`/api/projects/${projectId}/experiments/${experimentId}/population-growth-runs`);
}

export function getPopulationGrowthRun(
  projectId: string,
  experimentId: string,
  runId: string,
): Promise<PopulationGrowthRun> {
  return requestJson(
    `/api/projects/${projectId}/experiments/${experimentId}/population-growth-runs/${runId}`,
  );
}

export function runPopulationGrowth(
  projectId: string,
  experimentId: string,
  parameters: PopulationGrowthParameters,
): Promise<PopulationGrowthRun> {
  return requestJson(
    `/api/projects/${projectId}/experiments/${experimentId}/population-growth-runs`,
    { method: "POST", body: JSON.stringify({ parameters }) },
  );
}

export function listUniverseRuns(projectId: string, experimentId: string): Promise<UniverseRunSummary[]> {
  return requestJson(`/api/projects/${projectId}/experiments/${experimentId}/universe-runs`);
}

export function getUniverseRun(projectId: string, experimentId: string, runId: string): Promise<UniverseRun> {
  return requestJson(`/api/projects/${projectId}/experiments/${experimentId}/universe-runs/${runId}`);
}

export function runUniverseSimulation(
  projectId: string,
  experimentId: string,
  parameters: UniverseParameters,
): Promise<UniverseRun> {
  return requestJson(
    `/api/projects/${projectId}/experiments/${experimentId}/universe-runs`,
    { method: "POST", body: JSON.stringify({ parameters }) },
  );
}

export function getMeasurementGenerationAvailability(
  projectId: string,
  experimentId: string,
): Promise<MeasurementGenerationAvailability> {
  return requestJson(
    `/api/projects/${projectId}/experiments/${experimentId}/measurement-runs/availability`,
  );
}

export function listSyntheticMeasurementRuns(
  projectId: string,
  experimentId: string,
): Promise<SyntheticMeasurementRunSummary[]> {
  return requestJson(`/api/projects/${projectId}/experiments/${experimentId}/measurement-runs`);
}

export function getSyntheticMeasurementRun(
  projectId: string,
  experimentId: string,
  runId: string,
): Promise<SyntheticMeasurementRun> {
  return requestJson(`/api/projects/${projectId}/experiments/${experimentId}/measurement-runs/${runId}`);
}

export function generateSyntheticMeasurements(
  projectId: string,
  experimentId: string,
  request: MeasurementRunRequest,
): Promise<SyntheticMeasurementRun> {
  return requestJson(
    `/api/projects/${projectId}/experiments/${experimentId}/measurement-runs`,
    { method: "POST", body: JSON.stringify(request) },
  );
}

export function listRobotDesigns(projectId: string): Promise<RobotDesignSummary[]> {
  return requestJson(`/api/projects/${projectId}/robot-designs`);
}

export function createRobotDesign(
  projectId: string,
  request: RobotDesignSaveRequest,
): Promise<RobotDesignRevision> {
  return requestJson(`/api/projects/${projectId}/robot-designs`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export function getRobotDesign(
  projectId: string,
  designId: string,
  revisionNumber?: number,
): Promise<RobotDesignRevision> {
  const designPath = `/api/projects/${projectId}/robot-designs/${designId}`;
  const path = revisionNumber === undefined ? designPath : `${designPath}/revisions/${revisionNumber}`;
  return requestJson(path);
}

export function createRobotDesignRevision(
  projectId: string,
  designId: string,
  request: RobotDesignSaveRequest,
): Promise<RobotDesignRevision> {
  return requestJson(`/api/projects/${projectId}/robot-designs/${designId}/revisions`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export function listRobotDesignRevisions(
  projectId: string,
  designId: string,
): Promise<{ revisions: RobotDesignRevision[] }> {
  return requestJson(`/api/projects/${projectId}/robot-designs/${designId}/revisions`);
}

export function simulateRobotArm(
  projectId: string,
  designId: string,
  revisionNumber: number,
  parameters: RobotArmSimulationParameters,
): Promise<RobotSimulationRun> {
  return requestJson(
    `/api/projects/${projectId}/robot-designs/${designId}/revisions/${revisionNumber}/simulations`,
    { method: "POST", body: JSON.stringify({ parameters }) },
  );
}

export function listRobotSimulationRuns(
  projectId: string,
  designId: string,
): Promise<RobotSimulationRunSummary[]> {
  return requestJson(`/api/projects/${projectId}/robot-designs/${designId}/simulations`);
}

export function getRobotSimulationRun(
  projectId: string,
  designId: string,
  runId: string,
): Promise<RobotSimulationRun> {
  return requestJson(`/api/projects/${projectId}/robot-designs/${designId}/simulations/${runId}`);
}

export function listResearchPaperDrafts(
  projectId: string,
  experimentId: string,
): Promise<ResearchPaperDraftSummary[]> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers`,
  );
}

export function listResearchPaperSources(
  projectId: string,
  experimentId: string,
): Promise<ResearchPaperSourceOption[]> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/sources`,
  );
}

export function getResearchPaperGenerationAvailability(
  projectId: string,
  experimentId: string,
): Promise<ResearchPaperGenerationAvailability> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/availability`,
  );
}

export function createResearchPaperDraft(
  projectId: string,
  experimentId: string,
  sources: { type: ResearchPaperSourceType; runId: string }[],
): Promise<ResearchPaperDraft> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers`,
    { method: "POST", body: JSON.stringify({ sources }) },
  );
}

export function getResearchPaperDraft(
  projectId: string,
  experimentId: string,
  draftId: string,
): Promise<ResearchPaperDraft> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/${encodeURIComponent(draftId)}`,
  );
}

export function updateResearchPaperDraft(
  projectId: string,
  experimentId: string,
  draftId: string,
  input: { title: string; manuscriptMarkdown: string; expectedRevision: number },
): Promise<ResearchPaperDraft> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/${encodeURIComponent(draftId)}`,
    { method: "PUT", body: JSON.stringify(input) },
  );
}

export function generateResearchPaperDraft(
  projectId: string,
  experimentId: string,
  draftId: string,
  confirmExternalProcessing: boolean,
): Promise<ResearchPaperDraft> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/${encodeURIComponent(draftId)}/generate`,
    { method: "POST", body: JSON.stringify({ confirmExternalProcessing }) },
  );
}

export function getResearchPaperRevisions(
  projectId: string,
  experimentId: string,
  draftId: string,
): Promise<{ revisions: ResearchPaperRevision[] }> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/${encodeURIComponent(draftId)}/revisions`,
  );
}

export function restoreResearchPaperRevision(
  projectId: string,
  experimentId: string,
  draftId: string,
  revisionNumber: number,
  expectedRevision: number,
): Promise<ResearchPaperDraft> {
  return requestJson(
    `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/${encodeURIComponent(draftId)}/revisions/${revisionNumber}/restore`,
    { method: "POST", body: JSON.stringify({ expectedRevision }) },
  );
}

export function researchPaperLatexUrl(
  projectId: string,
  experimentId: string,
  draftId: string,
): string {
  return `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/${encodeURIComponent(draftId)}/latex`;
}

export function researchPaperDocxUrl(
  projectId: string,
  experimentId: string,
  draftId: string,
): string {
  return `/api/projects/${encodeURIComponent(projectId)}/experiments/${encodeURIComponent(experimentId)}/papers/${encodeURIComponent(draftId)}/docx`;
}
