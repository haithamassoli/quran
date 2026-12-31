import { afterEach, describe, expect, it, vi } from "vitest";
import { GET } from "./route";

const file = "https://audio.ayah.app/shahin/112-1.mp3";
const version = "Fri, 23 Jun 2023 12:03:03 GMT";

/** The answer of the relay for a reciter's surah, with what the host was asked. */
async function relay(headers: Record<string, string>, answer: Response, reciter?: string) {
  const upstream = vi.fn(async (_url: string, _init: RequestInit) => answer);
  vi.stubGlobal("fetch", upstream);
  const context = {
    params: Promise.resolve({ reciter: reciter ?? "ahmed-khalil-shahin", surah: "112" }),
  };
  const response = await GET(new Request("http://localhost/x", { headers }), context);
  const call = upstream.mock.calls[0];
  return { response, url: call?.[0], asked: new Headers(call?.[1].headers) };
}

const audio = (status: number, headers: Record<string, string>) =>
  new Response(status === 416 ? null : "data", {
    status,
    headers: { "Content-Type": "audio/mpeg", "Last-Modified": version, ...headers },
  });

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("the relay of a surah file", () => {
  it("relays the whole file with its version", async () => {
    const { response, url, asked } = await relay({}, audio(200, {}));
    expect(url).toBe(file);
    expect(asked.has("range")).toBe(false);
    expect(response.status).toBe(200);
    expect(response.headers.get("last-modified")).toBe(version);
    expect(await response.text()).toBe("data");
  });

  it("passes on a range with the version it is meant for, and keeps the part out of every cache", async () => {
    const { response, asked } = await relay(
      { Range: "bytes=96-", "If-Range": version, Cookie: "a=b" },
      audio(206, { "Content-Range": "bytes 96-99/100", "Set-Cookie": "c=d" }),
    );
    expect([...asked.keys()].sort()).toEqual(["accept-encoding", "if-range", "range"]);
    expect(asked.get("range")).toBe("bytes=96-");
    expect(asked.get("if-range")).toBe(version);
    expect(response.status).toBe(206);
    expect(response.headers.get("content-range")).toBe("bytes 96-99/100");
    expect(response.headers.get("cache-control")).toBe("no-store");
    expect(response.headers.has("set-cookie")).toBe(false);
  });

  it("asks for the file when the range is none that a browser goes on with", async () => {
    for (const range of ["bytes=0-1,5-6", "bytes=-5", "lines=1-2"]) {
      const { asked } = await relay({ Range: range, "If-Range": version }, audio(200, {}));
      expect(asked.has("range")).toBe(false);
      expect(asked.has("if-range")).toBe(false);
    }
  });

  it("says that a range is past the end of a file that became shorter", async () => {
    const { response } = await relay({ Range: "bytes=96-" }, audio(416, {}));
    expect(response.status).toBe(416);
  });

  it("asks no host for a reciter that the browser can reach itself, or that it does not know", async () => {
    for (const reciter of ["maher-muaiqly", "nobody"]) {
      const { response, url } = await relay({ Range: "bytes=96-" }, audio(206, {}), reciter);
      expect(response.status).toBe(404);
      expect(url).toBeUndefined();
    }
  });

  it("relays no page in the place of a recording", async () => {
    const { response } = await relay({}, audio(200, { "Content-Type": "text/html" }));
    expect(response.status).toBe(502);
  });
});
