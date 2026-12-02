import { afterEach, describe, expect, it, vi } from "vitest";
import { generateEvolutionRecommendations, getEvolutionHistory } from "./evolution";

describe("experiment evolution API", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("loads project history with the authenticated session", async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(
      new Response(JSON.stringify({ experiments: [], branches: [], truncated: false }), { status: 200 }),
    );
    vi.stubGlobal("fetch", fetchMock);

    await expect(getEvolutionHistory("project-1")).resolves.toEqual({
      experiments: [],
      branches: [],
      truncated: false,
    });

    expect(fetchMock).toHaveBeenCalledWith(
      "/api/projects/project-1/evolution/history",
      expect.objectContaining({ credentials: "include" }),
    );
  });

  it("sends explicit external-processing consent and the returned CSRF header", async () => {
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(new Response(
        JSON.stringify({ token: "csrf-value", headerName: "X-CSRF-TOKEN" }),
        { status: 200 },
      ))
      .mockResolvedValueOnce(new Response(JSON.stringify({ recommendations: [] }), { status: 200 }));
    vi.stubGlobal("fetch", fetchMock);

    await expect(generateEvolutionRecommendations("project-1")).resolves.toEqual([]);

    const [, request] = fetchMock.mock.calls[1];
    expect(request?.method).toBe("POST");
    expect(new Headers(request?.headers).get("X-CSRF-TOKEN")).toBe("csrf-value");
    expect(request?.body).toBe(JSON.stringify({ confirmExternalProcessing: true }));
  });
});
