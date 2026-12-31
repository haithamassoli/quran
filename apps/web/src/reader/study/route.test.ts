import { afterEach, describe, expect, it, vi } from "vitest";
import { GET } from "@/app/api/tafsir/[source]/[surah]/route";

function request(source: string, surah: string) {
  return GET(new Request("https://quran.test", { headers: { cookie: "visitor=example" } }), {
    params: Promise.resolve({ source, surah }),
  });
}

describe("Wahy forwarding", () => {
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });
  it.each([
    ["1", "1"],
    ["10346", "1"],
    ["49", "115"],
    ["49", "002"],
    ["49", "0"],
    ["049", "1"],
    ["49", "../1"],
  ])("rejects %s/%s before fetching", async (source, surah) => {
    const fetch = vi.fn();
    vi.stubGlobal("fetch", fetch);
    expect((await request(source, surah)).status).toBe(404);
    expect(fetch).not.toHaveBeenCalled();
  });
  it("forwards only the catalog source and chapter, never cookies", async () => {
    const fetch = vi.fn<typeof globalThis.fetch>().mockResolvedValue(Response.json({}));
    vi.stubGlobal("fetch", fetch);
    const response = await request("49", "114");
    expect(response.status).toBe(200);
    expect(await response.json()).toEqual({});
    expect(fetch.mock.calls[0]?.[0]).toBe("https://web.wahy.net/api/source/49/114");
    expect(fetch.mock.calls[0]?.[1]?.headers).toBeUndefined();
  });
  it("rejects HTML and network failures", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValueOnce(new Response("error")).mockRejectedValueOnce(new Error()),
    );
    expect((await request("49", "1")).status).toBe(502);
    expect((await request("49", "1")).status).toBe(502);
  });
  it("passes on for how long Wahy wants to be left alone", async () => {
    const answer = new Response(null, { status: 429, headers: { "Retry-After": "30" } });
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(answer));
    const response = await request("49", "1");
    expect(response.ok).toBe(false);
    expect(response.headers.get("retry-after")).toBe("30");
  });
  it.each([
    ["seven minutes behind", -7],
    ["right", 0],
    ["seven minutes ahead", 7],
  ])("counts a date from Wahy's clock when that is %s", async (_, minutes) => {
    const wahy = Date.now() + minutes * 60_000;
    const headers = {
      Date: new Date(wahy).toUTCString(),
      "Retry-After": new Date(wahy + 20_000).toUTCString(),
    };
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 503, headers })));
    const response = await request("49", "1");
    expect(response.status).toBe(503);
    expect(response.headers.get("retry-after")).toBe("20");
  });
  it("never asks for less than Wahy did when only our clock is there to count from", async () => {
    vi.useFakeTimers({ now: Date.UTC(2026, 0, 1, 10, 0, 0, 400), toFake: ["Date"] });
    const headers = { "Retry-After": "Thu, 01 Jan 2026 10:00:20 GMT" };
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 503, headers })));
    expect((await request("49", "1")).headers.get("retry-after")).toBe("20");
  });
  it("answers a refusal without a readable wait like any other failure", async () => {
    const headers = { "Retry-After": "soon" };
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 503, headers })));
    const response = await request("49", "1");
    expect(response.status).toBe(502);
    expect(response.headers.has("retry-after")).toBe(false);
  });
});
