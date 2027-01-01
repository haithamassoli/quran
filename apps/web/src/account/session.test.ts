import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { signOut } from "./actions";
import { accountKey } from "./present";
import { keepAccount, reachSlowly } from "./session";
import * as sync from "./sync";

// A line that is slow, silent or cut, by the clock of the test: a server on this machine would take as long as the reader's.

const second = 1000;
const minute = 60 * second;
const reader = { token: "session", user: { id: "reader", name: "", email: "" } };
let line: ReadableStreamDefaultController<Uint8Array>;
let headers: () => void;

beforeEach(() => {
  vi.useFakeTimers();
  vi.stubGlobal("window", new EventTarget());
  const local = new Map([[accountKey, JSON.stringify(reader)]]);
  vi.stubGlobal("localStorage", {
    getItem: (key: string) => local.get(key) ?? null,
    setItem: (key: string, value: string) => local.set(key, value),
    removeItem: (key: string) => local.delete(key),
  });
  // As a browser does it: an abort ends the request before its headers, and the body after them.
  vi.stubGlobal("fetch", (_: string, { signal }: { signal: AbortSignal }) => {
    let own: typeof line;
    const body = new ReadableStream<Uint8Array>({
      start(controller) {
        own = controller;
        line = controller;
      },
    });
    return new Promise<Response>((resolve, reject) => {
      if (signal.aborted) return reject(signal.reason);
      headers = () => resolve(new Response(body));
      signal.addEventListener("abort", () => {
        reject(signal.reason);
        own.error(signal.reason);
      });
    });
  });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

/** What became of a request, `undefined` while it goes on. */
function asking(body = "") {
  const asked: { ended?: string } = {};
  reachSlowly("https://server.test", { body }, reader.token).then(
    ({ text }) => {
      asked.ended = text;
    },
    ({ trouble }) => {
      asked.ended = trouble;
    },
  );
  return asked;
}
const part = (text: string) => line.enqueue(new TextEncoder().encode(text));

it("waits for an answer as long as it comes, and not for a line that is silent", async () => {
  const slow = asking();
  headers();
  for (let i = 0; i < 9; i++) {
    await vi.advanceTimersByTimeAsync(20 * second);
    part(`${i}`);
  }
  await vi.advanceTimersByTimeAsync(0);
  line.close();
  await vi.advanceTimersByTimeAsync(0);
  expect(slow.ended).toBe("012345678");

  const silent = asking();
  headers();
  part("0");
  await vi.advanceTimersByTimeAsync(minute);
  expect(silent.ended).toBe("offline");
});

it("ends a line that never falls silent", async () => {
  const dripping = asking();
  headers();
  for (let i = 0; i < 40 && !dripping.ended; i++) {
    part("0");
    await vi.advanceTimersByTimeAsync(20 * second);
  }
  expect(dripping.ended).toBe("offline");
});

it("gives a long push the time to leave, and ends when nothing answers it", async () => {
  const [short, long] = [asking("{}"), asking("ن".repeat(150_000))];
  await vi.advanceTimersByTimeAsync(minute);
  expect([short.ended, long.ended]).toEqual(["offline", undefined]);
  await vi.advanceTimersByTimeAsync(5 * minute);
  expect(long.ended).toBe("offline");
});

it("takes a cut in the middle of an answer for a lost connection", async () => {
  const cut = asking();
  headers();
  part("0");
  line.error(new TypeError("network error"));
  await vi.advanceTimersByTimeAsync(0);
  expect(cut.ended).toBe("offline");
});

it("asks no further for a reader who signed out", async () => {
  const left = asking();
  headers();
  part("0");
  await vi.advanceTimersByTimeAsync(0);
  keepAccount(undefined);
  await vi.advanceTimersByTimeAsync(0);
  expect(left.ended).toBe("offline");

  // Gone before it was asked, while the token for it was.
  const late = asking();
  await vi.advanceTimersByTimeAsync(0);
  expect(late.ended).toBe("offline");
});

it("erases nothing when a sync does not end while the reader waits to leave", async () => {
  vi.stubGlobal("navigator", {});
  vi.spyOn(sync, "exchange").mockReturnValue(new Promise(() => {}));
  const leaving = signOut("sent");
  await vi.advanceTimersByTimeAsync(5 * minute);
  expect(await leaving).toBe(false);
  expect(localStorage.getItem(accountKey)).not.toBeNull();
});

it("never takes a kept token, and asks no leave of its own for each push", async () => {
  const asked: Record<string, RequestCache | undefined> = {};
  const claims = btoa(JSON.stringify({ iat: 0, exp: 3600 }));
  vi.stubGlobal("fetch", async (url: string, { cache }: RequestInit) => {
    asked[new URL(url).pathname] = cache;
    return Response.json({ token: `h.${claims}.s`, status: "success", value: "[]" });
  });
  vi.stubEnv("NEXT_PUBLIC_CONVEX_URL", "https://cloud.test");
  vi.stubEnv("NEXT_PUBLIC_CONVEX_SITE_URL", "https://site.test");
  vi.resetModules();
  const { sender } = await import("./sync");
  await sender(reader.token)([]);
  expect(asked).toEqual({ "/api/auth/convex/token": "no-store", "/api/mutation": "default" });
});
