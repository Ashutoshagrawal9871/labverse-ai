import { afterEach, describe, expect, it, vi } from "vitest";
import { createProject, getProfile, initializeCsrf, register } from "./api";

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
});
