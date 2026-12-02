import type { Experiment, ExperimentSpecification } from "./api";

export type EvolutionAvailability = {
  available: boolean;
  requiresExternalProcessingConsent: boolean;
  message: string;
};

export type MeasurementSummary = {
  runId: string;
  experimentRevision: number;
  createdAt: string;
  observationCount: number;
  numericMeans: { name: string; unit: string; mean: number }[];
};

export type ExperimentSummary = {
  id: string;
  title: string;
  currentRevision: number;
  specification: ExperimentSpecification;
  updatedAt: string;
  recentMeasurements: MeasurementSummary[];
};

export type ExperimentBranch = {
  sourceExperimentId: string;
  sourceRevisionNumber: number;
  branchExperimentId: string;
  createdAt: string;
};

export type EvolutionHistory = {
  experiments: ExperimentSummary[];
  branches: ExperimentBranch[];
  truncated: boolean;
};

export type EvolutionRecommendation = {
  id: string;
  sourceExperimentId: string;
  sourceRevisionNumber: number;
  title: string;
  rationale: string;
  providerKey: string;
  modelKey: string;
  proposedSpecification: ExperimentSpecification;
  status: "PENDING" | "APPROVED" | "DISMISSED";
  branchExperimentId: string | null;
  createdAt: string;
  handledAt: string | null;
};

export type EvolutionComparison = {
  leftRunId: string;
  rightRunId: string;
  leftExperimentRevision: number;
  rightExperimentRevision: number;
  leftObservationCount: number;
  rightObservationCount: number;
  variables: {
    name: string;
    unit: string;
    leftMean: number;
    rightMean: number;
    meanDifference: number;
    percentDifference: number | null;
  }[];
  synthetic: boolean;
  warning: string;
};

type CsrfResponse = { token?: string; headerName?: string };
type ApiError = { message?: string; detail?: string; error?: string };

async function request<T>(path: string, method = "GET", body?: unknown): Promise<T> {
  const headers = new Headers({ Accept: "application/json" });
  let csrfToken: CsrfResponse | undefined;
  if (method !== "GET") {
    const csrfResponse = await fetch("/api/csrf", { credentials: "include" });
    if (!csrfResponse.ok) {
      throw new Error(`Couldn't refresh the security token (HTTP ${csrfResponse.status}).`);
    }
    csrfToken = (await csrfResponse.json()) as CsrfResponse;
    if (!csrfToken.token) {
      throw new Error("The API did not return a security token.");
    }
    headers.set(csrfToken.headerName || "X-XSRF-TOKEN", csrfToken.token);
    headers.set("Content-Type", "application/json");
  }

  const response = await fetch(path, {
    method,
    credentials: "include",
    headers,
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  });
  if (!response.ok) {
    const raw = await response.text();
    let message = `Request failed (HTTP ${response.status}).`;
    if (raw) {
      try {
        const parsed = JSON.parse(raw) as ApiError;
        message = parsed.message || parsed.detail || parsed.error || message;
      } catch {
        message = raw.slice(0, 300);
      }
    }
    throw new Error(message);
  }
  return (await response.json()) as T;
}

function projectPath(projectId: string): string {
  return `/api/projects/${encodeURIComponent(projectId)}/evolution`;
}

export function getEvolutionAvailability(projectId: string): Promise<EvolutionAvailability> {
  return request(`${projectPath(projectId)}/availability`);
}

export function getEvolutionHistory(projectId: string): Promise<EvolutionHistory> {
  return request(`${projectPath(projectId)}/history`);
}

export async function getEvolutionRecommendations(projectId: string): Promise<EvolutionRecommendation[]> {
  const result = await request<{ recommendations: EvolutionRecommendation[] }>(
    `${projectPath(projectId)}/recommendations`,
  );
  return result.recommendations;
}

export async function generateEvolutionRecommendations(
  projectId: string,
): Promise<EvolutionRecommendation[]> {
  const result = await request<{ recommendations: EvolutionRecommendation[] }>(
    `${projectPath(projectId)}/recommendations`,
    "POST",
    { confirmExternalProcessing: true },
  );
  return result.recommendations;
}

export function approveEvolutionRecommendation(
  projectId: string,
  recommendationId: string,
): Promise<EvolutionRecommendation> {
  return request(
    `${projectPath(projectId)}/recommendations/${encodeURIComponent(recommendationId)}/approve`,
    "POST",
    {},
  );
}

export function dismissEvolutionRecommendation(
  projectId: string,
  recommendationId: string,
): Promise<EvolutionRecommendation> {
  return request(
    `${projectPath(projectId)}/recommendations/${encodeURIComponent(recommendationId)}/dismiss`,
    "POST",
    {},
  );
}

export function branchExperiment(
  projectId: string,
  sourceExperimentId: string,
  sourceRevisionNumber: number,
  title: string,
): Promise<{ experiment: Experiment; lineage: ExperimentBranch }> {
  return request(`${projectPath(projectId)}/branches`, "POST", {
    sourceExperimentId,
    sourceRevisionNumber,
    title,
  });
}

export function compareMeasurementRuns(
  projectId: string,
  leftRunId: string,
  rightRunId: string,
): Promise<EvolutionComparison> {
  return request(`${projectPath(projectId)}/comparisons`, "POST", { leftRunId, rightRunId });
}
