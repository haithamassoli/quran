import { useTranslations } from "next-intl";
import { useEffect, useRef, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import type { RepeatInfo } from "@/lib/quran";
import { notify, underSheet } from "../notice";
import type { Player, RecitationState } from "./player";
import "./repeat.css";

/** The most times that beads can still be counted at a glance; more are written as numbers. */
const mostBeads = 5;

/** How far a repeat is: a short text for a tile, and what a screen reader says in full. */
export function useRound() {
  const t = useTranslations("Repeat");
  return ({ round, times }: RepeatInfo) => {
    const numbers = { round: formatNumber(round), times: formatNumber(times) };
    return times
      ? { shown: t("roundOf", numbers), spoken: t("roundSpoken", numbers) }
      : { shown: t("round", numbers), spoken: t("round", numbers) };
  };
}

/**
 * How far a repeat is, small enough for a bar: a bead for each time, those heard filled, the one under way longer and
 * the others hollow. What it is beside says it to a screen reader ([useRound]).
 */
export function RepeatProgress({ repeat }: { repeat: RepeatInfo }) {
  const said = useRound();
  const { times, round } = repeat;
  return (
    <span className="repeat-progress" aria-hidden="true">
      {!times || times > mostBeads
        ? said(repeat).shown
        : Array.from({ length: times }, (_, i) => i + 1).map((bead) => (
            <span key={bead} data-bead={bead < round ? "done" : bead > round ? "left" : "now"} />
          ))}
    </span>
  );
}

/** Where a recitation stands, as far as a repeat that ended there can be offered again. */
const standing = ({ surah, ayah, reader, excerpt, phase, repeat }: RecitationState) =>
  [surah, ayah, reader, excerpt?.info.id, phase, Boolean(repeat)].join();

/**
 * Says that a repeat is complete, once the reader can see it: the voice may have stopped behind another tab, on the
 * lock screen or under a sheet, which would keep the press from the message. In the mushaf from the dock and in the listening screen from itself: whichever is shown.
 */
export function useRepeatNotice(player: Player) {
  const t = useTranslations("Repeat");
  const state = useSyncExternalStore(player.subscribe, player.snapshot, player.snapshot);
  const { repeated } = state;
  const offer = useRef<{ at: string; withdraw: () => void }>(undefined);
  useEffect(() => {
    if (!repeated) return;
    const tell = () => {
      if (document.visibilityState === "hidden" || underSheet()) return;
      const withdraw = notify(t("complete"), {
        label: t("again"),
        act: () => player.repeatAgain(repeated),
      });
      offer.current = { at: standing(player.snapshot()), withdraw };
      player.repeatedTold();
    };
    tell();
    document.addEventListener("visibilitychange", tell);
    // A sheet leaves the page without an event that reaches it here.
    const sheets = new MutationObserver(tell);
    sheets.observe(document.body, { childList: true });
    return () => {
      document.removeEventListener("visibilitychange", tell);
      sheets.disconnect();
    };
  }, [player, repeated, t]);
  // It offers what no longer fits once something else is heard or chosen, or the recitation has left the screen.
  const at = standing(state);
  useEffect(() => {
    if (offer.current && offer.current.at !== at) offer.current.withdraw();
  }, [at]);
  useEffect(() => () => offer.current?.withdraw(), []);
}
