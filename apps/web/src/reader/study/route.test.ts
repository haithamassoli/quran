import { afterEach, describe, expect, it, vi } from "vitest";
import { GET } from "@/app/api/tafsir/[source]/[surah]/route";

function request(source: string, surah: string) {
  return GET(new Request("https://quran.test", { headers: { cookie: "visitor=example" } }), {
    params: Promise.resolve({ source, surah }),
  });
}

describe("Wahy forwarding", () => {
  afterEach(() => {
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
});
