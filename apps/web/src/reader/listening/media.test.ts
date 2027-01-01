import { beforeEach, expect, it, vi } from "vitest";
import type { Catalog } from "../types";
import type { Player, RecitationState } from "./player";

/** The covers asked for, each drawn or given up when a test says so. */
const covers = new Map<number, { draw: () => void; fail: () => void }>();
vi.mock("./artwork", () => ({
  artworkImage: (_catalog: Catalog, surah: number) =>
    new Promise((resolve, reject) => {
      covers.set(surah, { draw: () => resolve(`cover ${surah}`), fail: () => reject(new Error()) });
    }),
}));

const { connectMediaSession } = await import("./media");

const catalog = {
  surahs: [1, 2, 3].map((surah) => ({ surah, name: `${surah}`, title: 0xfc41 + surah })),
} as unknown as Catalog;
const settle = () => new Promise((resolve) => setTimeout(resolve));
const session = { metadata: undefined as MediaMetadataInit | undefined, setActionHandler() {} };
const shown = () => ({
  title: session.metadata?.title,
  cover: session.metadata?.artwork?.[0]?.src,
});
/** Whether the title font is in the page. */
let font = false;

/** A player at the first surah, as a tap on «استماع» leaves it, and what moves it. */
function recitation() {
  let state = { surah: 1, ayah: 1, reader: "husary", phase: "loading" } as RecitationState;
  let tell = () => {};
  const player = {
    snapshot: () => state,
    subscribe: (listener: () => void) => {
      tell = listener;
      return () => {};
    },
  };
  connectMediaSession(player as unknown as Player, catalog, (name) => `سورة ${name}`);
  return (patch: Partial<RecitationState>) => {
    state = { ...state, ...patch };
    tell();
  };
}

beforeEach(() => {
  covers.clear();
  font = false;
  vi.stubGlobal("navigator", { mediaSession: session });
  vi.stubGlobal("document", { fonts: { check: () => font } });
  vi.stubGlobal(
    "MediaMetadata",
    class {
      constructor(init: MediaMetadataInit) {
        Object.assign(this, init);
      }
    },
  );
});

it("names the recitation at once, and asks for the font of its cover once it sounds", async () => {
  const go = recitation();
  expect(shown()).toEqual({ title: "سورة 1", cover: undefined });
  expect(session.metadata?.artist).toBeTruthy();
  expect(covers.size).toBe(0);
  go({ phase: "playing" });
  const first = covers.get(1);
  // The next ayah, and a wait for more of it, ask for nothing again.
  go({ ayah: 2 });
  go({ phase: "loading" });
  go({ phase: "playing" });
  expect(covers.get(1)).toBe(first);
  first?.draw();
  await settle();
  expect(shown()).toEqual({ title: "سورة 1", cover: "cover 1" });
});

it("never shows the cover of the surah before, drawn late or already there", async () => {
  const go = recitation();
  go({ phase: "playing" });
  go({ surah: 2, phase: "loading" });
  covers.get(1)?.draw();
  await settle();
  expect(shown()).toEqual({ title: "سورة 2", cover: undefined });
  go({ phase: "playing" });
  covers.get(2)?.draw();
  await settle();
  expect(shown()).toEqual({ title: "سورة 2", cover: "cover 2" });
  go({ surah: 3, phase: "loading" });
  expect(shown()).toEqual({ title: "سورة 3", cover: undefined });
});

it("draws the cover before the sound when the font is here", async () => {
  font = true;
  recitation();
  covers.get(1)?.draw();
  await settle();
  expect(shown().cover).toBe("cover 1");
});

it("keeps the title when the cover cannot be drawn, and does not ask at every ayah", async () => {
  const go = recitation();
  go({ phase: "playing" });
  covers.get(1)?.fail();
  await settle();
  covers.clear();
  go({ ayah: 2 });
  expect(covers.size).toBe(0);
  expect(shown()).toEqual({ title: "سورة 1", cover: undefined });
});
