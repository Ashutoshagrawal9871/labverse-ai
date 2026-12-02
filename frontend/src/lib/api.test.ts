import { afterEach, describe, expect, it, vi } from "vitest";
import {
  createProject,
  createRobotDesign,
  generateSyntheticMeasurements,
  getProfile,
  initializeCsrf,
  login,
  logout,
  register,
  runPopulationGrowth,
  runUniverseSimulation,
  simulateRobotArm,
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

  it("refreshes the CSRF token after login before private project writes", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "before-login", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "after-login", headerName: "X-CSRF-TOKEN" })))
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
    await login("person@example.com", "long-password");
    await createProject({ title: "Climate study", description: "" });

    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "before-login" }),
    });
    expect(fetchMock.mock.calls[2][0]).toBe("/api/csrf");
    expect(fetchMock.mock.calls[3][1]).toMatchObject({
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "after-login" }),
    });
  });

  it("refreshes the CSRF token after logout before another login", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "before-logout", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "after-logout", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "after-login", headerName: "X-CSRF-TOKEN" })));
    vi.stubGlobal("fetch", fetchMock);

    await initializeCsrf();
    await logout();
    await login("person@example.com", "long-password");

    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "before-logout" }),
    });
    expect(fetchMock.mock.calls[3][1]).toMatchObject({
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "after-logout" }),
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

  it("submits robot designs with their natural-language brief and open-source provenance", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "robot-token", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ designId: "design-id", revisionNumber: 1 }), { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);
    await initializeCsrf();

    await createRobotDesign("project-id", {
      title: "Lab arm",
      naturalLanguageSpecification: "A compact arm for handling small containers.",
      parameters: {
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
      },
      sourceRepositoryUrl: "https://github.com/example/arm",
      sourceLicense: "CERN-OHL-S-2.0",
    });

    expect(fetchMock.mock.calls[1][0]).toBe("/api/projects/project-id/robot-designs");
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      method: "POST",
      credentials: "include",
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "robot-token" }),
    });
  });

  it("submits pick-and-place trajectories against a specific design revision", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ token: "robot-sim-token", headerName: "X-CSRF-TOKEN" })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: "robot-run-id" }), { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);
    await initializeCsrf();

    await simulateRobotArm("project-id", "design-id", 2, {
      start: { xMm: 350, zMm: 150 },
      end: { xMm: 450, zMm: 100 },
      payloadKg: 0.2,
      durationSeconds: 4,
      sampleCount: 21,
    });

    expect(fetchMock.mock.calls[1][0]).toBe(
      "/api/projects/project-id/robot-designs/design-id/revisions/2/simulations",
    );
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      method: "POST",
      credentials: "include",
      headers: expect.objectContaining({ "X-CSRF-TOKEN": "robot-sim-token" }),
      body: JSON.stringify({
        parameters: {
          start: { xMm: 350, zMm: 150 },
          end: { xMm: 450, zMm: 100 },
          payloadKg: 0.2,
          durationSeconds: 4,
          sampleCount: 21,
        },
      }),
    });
  });
});
