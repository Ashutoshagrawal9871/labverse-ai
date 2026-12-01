import { afterEach, describe, expect, it, vi } from "vitest";
import {
  createProject,
  generateSyntheticMeasurements,
  getProfile,
  initializeCsrf,
  register,
  runPopulationGrowth,
  runUniverseSimulation,
} from "./api";

afterEach(() => {
  vi.restoreAllMocks();
});

describe("account API", () => {
  it("treats an unauthenticated profile as a signed-out state", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 401 })));

    await expect(getProfile()).resolves.toBeNull();
  });

  it("sends the CSRF token with account registration", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ token: "csrf-value", headerName: "X-CSRF-TOKEN" }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );
    vi.stubGlobal("fetch", fetchMock);

    await initializeCsrf();
    await register({ email: "person@example.com", displayName: "Person", password: "long-password" });

    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "csrf-value" }),
    });
  });

  it("sends private project writes with the session and CSRF token", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "workspace-token", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(JSON.stringify({
        id: "project-id",
        title: "Climate study",
        description: "",
        status: "ACTIVE",
        createdAt: "2026-01-01T00:00:00Z",
        updatedAt: "2026-01-01T00:00:00Z",
      }), { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);
    await initializeCsrf();

    await createProject({ title: "Climate study", description: "" });

    expect(fetchMock.mock.calls[1][0]).toBe("/api/projects");
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      method: "POST",
      credentials: "include",
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "workspace-token" }),
      body: JSON.stringify({ title: "Climate study", description: "" }),
    });
  });

  it("submits population-growth parameters to the authenticated biology endpoint", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "growth-token", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: "run-id" }), { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);
    await initializeCsrf();

    await runPopulationGrowth("project-id", "experiment-id", {
      initialPopulation: 100,
      carryingCapacity: 1000,
      intrinsicGrowthRatePerDay: 0.2,
      durationDays: 60,
      timeStepDays: 1,
    });

    expect(fetchMock.mock.calls[1][0]).toBe(
      "/api/projects/project-id/experiments/experiment-id/population-growth-runs",
    );
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      method: "POST",
      credentials: "include",
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "growth-token" }),
      body: JSON.stringify({
        parameters: {
          initialPopulation: 100,
          carryingCapacity: 1000,
          intrinsicGrowthRatePerDay: 0.2,
          durationDays: 60,
          timeStepDays: 1,
        },
      }),
    });
  });

  it("submits universe initial conditions to the connected physics experiment", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "universe-token", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: "universe-run-id" }), { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);
    await initializeCsrf();

    await runUniverseSimulation("project-id", "physics-experiment-id", {
      bodies: [
        {
          name: "Primary",
          massSolar: 1,
          positionXAu: 0,
          positionYAu: 0,
          positionZAu: 0,
          velocityXAuPerYear: 0,
          velocityYAuPerYear: 0,
          velocityZAuPerYear: 0,
        },
        {
          name: "Orbiting body",
          massSolar: 0.000003,
          positionXAu: 1,
          positionYAu: 0,
          positionZAu: 0,
          velocityXAuPerYear: 0,
          velocityYAuPerYear: 6.283185307179586,
          velocityZAuPerYear: 0,
        },
      ],
      durationYears: 1,
      timeStepYears: 0.001,
    });

    expect(fetchMock.mock.calls[1][0]).toBe(
      "/api/projects/project-id/experiments/physics-experiment-id/universe-runs",
    );
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      method: "POST",
      credentials: "include",
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "universe-token" }),
    });
  });

  it("submits consent and row count to the synthetic measurement endpoint", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "measurements-token", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: "measurement-run-id" }), { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);
    await initializeCsrf();

    await generateSyntheticMeasurements("project-id", "experiment-id", {
      observationCount: 12,
      confirmExternalProcessing: true,
    });

    expect(fetchMock.mock.calls[1][0]).toBe(
      "/api/projects/project-id/experiments/experiment-id/measurement-runs",
    );
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      method: "POST",
      credentials: "include",
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "measurements-token" }),
      body: JSON.stringify({ observationCount: 12, confirmExternalProcessing: true }),
    });
  });
});
