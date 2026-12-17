import { useEffect, useRef, useState } from "react";
import type { RecitationState } from "./player";

interface Options {
  /** The player's snapshot, which the reader already holds; undefined before the first recitation. */
  recitation: RecitationState | undefined;
  /** The dock shows: a recitation runs in the mushaf. */
  docked: boolean;
  /** The first page on screen: a change the reader made, or the turn this hook asked for. */
  page: number;
  /** Whether a page is on screen, either of two facing pages included. */
  shown: (page: number) => boolean;
  /** False where the reader studies at their own pace (tafsir, the text mushaf): the ayah is marked, never turned to. */
  follow: boolean;
  /**
   * How the pages show (the mode, one page or two facing ones). A change counts as a turn: what is on screen is
   * asked again.
   */
  view: string;
  /** Turns to a page; false once it could not be loaded (offline), the reader staying where they are. */
  goTo: (page: number) => Promise<boolean>;
}

/**
 * The page follows the recitation while the reader stays on the page being recited (native ReaderListening.kt).
 * Turning away never stops the voice and it never pulls the reader back: the dock offers the way back instead
 * (`away`). Wherever the voice and the reader meet again, on the page the reader opened or the one the voice reached,
 * the page follows once more. A paused recitation that the voice moved (a sleep timer back to the start of a surah)
 * leaves the page; one the reader stepped turns it. Where the page never follows (tafsir, the text mushaf), a voice
 * that goes on past the page leaves the reader away from it, and the dock offers the way back.
 *
 * Kept apart from the player and the dock, which load on first use, so the reader can call it from the start.
 */
export function useFollowRecitation({
  recitation,
  docked,
  page,
  shown,
  follow,
  view,
  goTo,
}: Options) {
  const [following, setFollowing] = useState(false);
  const recited = docked ? recitation?.page : undefined;
  const latest = useRef({ following, shown, goTo, follow, recited });
  latest.current = { following, shown, goTo, follow, recited };
  // A page that did not load leaves the reader on another page than the voice: they are away from it, and the dock
  // offers the way back, which retries the page, instead of a following that turns nothing. Unless the voice is on
  // screen by the time the turn failed (the reader went back to it themselves): they follow it there.
  const turnTo = (n: number) =>
    void latest.current.goTo(n).then((loaded) => {
      const now = latest.current;
      if (!loaded && (now.recited === undefined || !now.shown(now.recited))) setFollowing(false);
    });
  const phase = recitation?.phase;
  const moved = recitation?.moved;
  const ayah = recitation && recitation.surah * 1000 + recitation.ayah;

  // The voice moved: follow it if the reader was following and the move was heard or asked for.
  // biome-ignore lint/correctness/useExhaustiveDependencies: each ayah reached counts, even on the same page.
  useEffect(() => {
    if (recited === undefined) return;
    const now = latest.current;
    const moves = phase === "playing" || phase === "loading" || moved === "reader";
    const onScreen = now.shown(recited);
    const keeps = onScreen || (now.following && moves && now.follow);
    setFollowing(keeps);
    if (keeps && now.follow && !onScreen) turnTo(recited);
  }, [recited, ayah, phase, moved]);

  // The reader turned, or the pages show another way: following again only where the recited ayah is on screen.
  // biome-ignore lint/correctness/useExhaustiveDependencies: only a turn or a new view counts, not the recitation.
  useEffect(() => {
    if (recited !== undefined) setFollowing(latest.current.shown(recited));
  }, [page, view]);

  return {
    /** The reader is on another page than the voice. */
    away: recited !== undefined && !following,
    /** Back to the recited page, following from there. */
    returnTo() {
      setFollowing(true);
      if (recited !== undefined && !latest.current.shown(recited)) turnTo(recited);
    },
    /** A recitation the reader starts here is followed from its first ayah. */
    start() {
      setFollowing(true);
      latest.current = { ...latest.current, following: true };
    },
  };
}
