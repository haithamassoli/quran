import { useEffect, useRef, useState } from "react";
import { aside, type Deed, type Happening, type Sight, step } from "./lead";
import type { RecitationState } from "./player";

/** What the text mushaf tells of itself and is told (study/recited.ts). */
export interface TextLink {
  tell: (happening: Extract<Happening, { type: "took" | "rested" | "rows" | "gone" }>) => void;
  /** Takes the text to an ayah whose row it has. */
  reveal: { current?: (ayah: number) => void };
}

interface Options {
  /** The player's snapshot, which the reader already holds; undefined before the first recitation. */
  recitation: RecitationState | undefined;
  /** The dock shows: a recitation runs in the mushaf. */
  docked: boolean;
  /** The first page on screen. */
  page: number;
  /** Whether a page is on screen, either of two facing pages included. */
  shown: (page: number) => boolean;
  /**
   * False where the reader studies at their own pace (the tafsir), and while something else moves the page (the
   * automatic scroll, the reader's own voice): the ayah is marked, never turned to.
   */
  follow: boolean;
  /** The text mushaf, whose pages are longer than the window: whether an ayah is in it, and whether it has its row. */
  text?: Pick<Sight, "sees" | "holds">;
  /** How the pages show: the mode, one page or two facing ones, the direction. */
  view: string;
  /** Counts the pages asked for that arrived, failed or were called off, whoever asked. */
  settled: number;
  /** Whether a page the reader asked for or scrolled to is still on its way. */
  going: () => boolean;
  /** Drops the page on its way: the reader would rather be where they are. */
  stay: () => void;
  /**
   * Turns to a page, unless called off while it loads; false once it could not be loaded, the reader staying where they
   * are. One the reader [asked] for is not replaced by a scroll that comes to rest meanwhile.
   */
  goTo: (page: number, signal: AbortSignal, asked: boolean) => Promise<boolean>;
}

/**
 * The page follows the recitation while the reader stays on the page being recited (native ReaderListening.kt).
 * Turning away never stops the voice and it never pulls the reader back: the dock offers the way back instead
 * (`away`). Wherever the voice and the reader meet again, on the page the reader opened or the one the voice reached,
 * the page follows once more. A paused recitation that the voice moved (a sleep timer back to the start of a surah)
 * leaves the page; one the reader stepped turns it. Where the page never follows (the tafsir), a voice that goes on
 * past the page leaves the reader away from it, and the dock offers the way back.
 *
 * Whether it follows is decided in lead.ts alone: this tells it what happens, at once and not from the next drawing on,
 * and does what it says.
 *
 * Kept apart from the player and the dock, which load on first use, so the reader can call it from the start.
 */
export function useFollowRecitation({
  recitation,
  docked,
  page,
  shown,
  follow,
  text,
  view,
  settled,
  going,
  stay,
  goTo,
}: Options) {
  const recited = docked ? recitation?.page : undefined;
  const latest = useRef({ shown, text, stay, goTo });
  latest.current = { shown, text, stay, goTo };
  const lead = useRef(aside(!follow));
  const [along, draw] = useState(false);
  const turn = useRef<AbortController>(undefined);
  const link = useRef<TextLink["reveal"]>({}).current;

  const act = (deed: Deed) => {
    const now = latest.current;
    if (deed.type === "reveal") link.current?.(deed.ayah);
    else if (deed.type === "stay") now.stay();
    else if (deed.type === "abort") turn.current?.abort();
    else {
      // The request before it gives way to this one by itself (reader.tsx `openPage`).
      const asked = new AbortController();
      turn.current = asked;
      void now.goTo(deed.page, asked.signal, deed.asked).then((loaded) => {
        if (!loaded && turn.current === asked && !asked.signal.aborted) tell({ type: "failed" });
      });
    }
  };
  // One after the other: what is done may make something else happen, a scroll that waited for the page called off.
  const queue = useRef<Happening[]>([]);
  const busy = useRef(false);
  const tell = (happening: Happening) => {
    queue.current.push(happening);
    if (busy.current) return;
    busy.current = true;
    try {
      for (let next = queue.current.shift(); next; next = queue.current.shift()) {
        const { shown, text } = latest.current;
        const [after, deeds] = step(lead.current, next, {
          text: text !== undefined,
          shown,
          sees: (ayah) => text?.sees(ayah) ?? false,
          holds: (ayah) => text?.holds(ayah) ?? false,
        });
        lead.current = after;
        deeds.forEach(act);
      }
    } finally {
      busy.current = false;
    }
    draw(lead.current.along);
  };

  // In this order: what is on screen now, and then where the voice is.
  const seen = useRef({ view, follow });
  // biome-ignore lint/correctness/useExhaustiveDependencies: told when these change.
  useEffect(() => {
    const before = seen.current;
    seen.current = { view, follow };
    if (before.view !== view) tell({ type: "laid", on: !follow });
    else if (before.follow !== follow) tell({ type: "session", on: !follow });
  }, [view, follow]);
  // biome-ignore lint/correctness/useExhaustiveDependencies: told when these change.
  useEffect(() => {
    if (!going()) tell({ type: "settled", page });
  }, [page, settled]);
  const [started, begin] = useState(0);
  const { surah = 0, ayah = 0, phase, moved } = recitation ?? {};
  // biome-ignore lint/correctness/useExhaustiveDependencies: told when these change, and when a recitation starts anew.
  useEffect(() => {
    if (recited === undefined) return tell({ type: "ended" });
    const takes = phase === "playing" || phase === "loading" || moved === "reader";
    tell({ type: "voice", page: recited, ayah: surah * 1000 + ayah, takes });
  }, [recited, surah, ayah, phase, moved, started]);

  return {
    /** The reader is on another page than the voice, or in the text far from its ayah. */
    away: recited !== undefined && !along,
    text: { tell, reveal: link } satisfies TextLink,
    /** The reader asks for a place of their own, or has scrolled to one: before the request takes the place of another. */
    leave: (by: "jump" | "scroll") => tell({ type: "asked", by }),
    /** Back to the recited page, following from there. */
    returnTo: () => tell({ type: "returned" }),
    /** A recitation the reader starts here is followed from its first ayah. */
    start() {
      tell({ type: "started" });
      begin((count) => count + 1);
    },
  };
}
