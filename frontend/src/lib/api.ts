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
