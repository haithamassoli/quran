import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { fetchUntilStall } from "./stall";

const minute = 60_000;

/** A host that sends a byte, then another after each of [waits], and then nothing more unless it [closes]. */
function host(waits: number[], closes = true) {
  const asked: AbortSignal[] = [];
  vi.stubGlobal("fetch", async (_url: string, { signal }: { signal: AbortSignal }) => {
    asked.push(signal);
    const body = new ReadableStream<Uint8Array>({
      async start(stream) {
        signal.addEventListener("abort", () => stream.error(signal.reason));
        stream.enqueue(new Uint8Array(1));
        for (const wait of waits) {
          await new Promise((resolve) => setTimeout(resolve, wait));
          if (signal.aborted) return;
          stream.enqueue(new Uint8Array(1));
        }
        if (closes) stream.close();
      },
    });
    return new Response(body, { status: 206, headers: { "Content-Range": "bytes 0-1/2" } });
  });
  return asked;
}

beforeEach(() => {
  vi.useFakeTimers();
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("fetchUntilStall", () => {
  it("lets a slow file take longer than ten minutes, and keeps its status and headers", async () => {
    host(Array.from({ length: 60 }, () => 20_000));
    const response = await fetchUntilStall("/file", new AbortController().signal);
    expect(response.status).toBe(206);
    expect(response.headers.get("content-range")).toBe("bytes 0-1/2");
    const file = response.arrayBuffer();
    await vi.advanceTimersByTimeAsync(20 * minute);
    expect((await file).byteLength).toBe(61);
  });

  it("fails, and ends the request, once nothing arrives", async () => {
    const asked = host([], false);
    const response = await fetchUntilStall("/file", new AbortController().signal);
    const file = expect(response.arrayBuffer()).rejects.toThrow("Nothing arrives");
    await vi.advanceTimersByTimeAsync(29_000);
    expect(asked[0]?.aborted).toBe(false);
    await vi.advanceTimersByTimeAsync(2_000);
    await file;
    expect(asked[0]?.aborted).toBe(true);
  });

  it("fails when no answer comes at all", async () => {
    vi.stubGlobal(
      "fetch",
      (_url: string, { signal }: { signal: AbortSignal }) =>
        new Promise((_resolve, reject) => {
          signal.addEventListener("abort", () => reject(signal.reason));
        }),
    );
    const answer = expect(fetchUntilStall("/file", new AbortController().signal)).rejects.toThrow();
    await vi.advanceTimersByTimeAsync(31_000);
    await answer;
  });

  it("does not take a slow reader for a lost connection", async () => {
    const asked = host([1_000]);
    const response = await fetchUntilStall("/file", new AbortController().signal);
    const reader = response.body?.getReader();
    await reader?.read();
    await vi.advanceTimersByTimeAsync(5 * minute);
    expect(asked[0]?.aborted).toBe(false);
    expect((await reader?.read())?.value?.byteLength).toBe(1);
    expect((await reader?.read())?.done).toBe(true);
  });

  it("stops with the reader", async () => {
    host([minute], false);
    const stop = new AbortController();
    const response = await fetchUntilStall("/file", stop.signal);
    const file = expect(response.arrayBuffer()).rejects.toThrow("cancelled");
    stop.abort(new Error("cancelled"));
    await file;
    // Nor does it begin after that.
    await expect(fetchUntilStall("/file", stop.signal)).rejects.toThrow("cancelled");
  });
});
