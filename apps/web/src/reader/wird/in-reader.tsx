import { useTranslations } from "next-intl";
import { type ReactNode, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { notify } from "../notice";
import { type Doing, useWirdCount, waitingSeconds } from "./count";
import { shareOf } from "./parts";
import { Ring } from "./ring";
import { useWird } from "./store";
import { useWirdWords } from "./words";
import "./wird.css";

/**
 * What «وردي» puts in the reader, loaded only for a reader who has a record (reader.tsx): the count of the reading and
 * the chip in its bar.
 */

/** Counts while the reader reads (count.ts), and says once a day when the day's wird is done. */
export function WirdCount(props: { doing: Doing; pages: number[]; moving: boolean }) {
  const t = useTranslations("Wird");
  useWirdCount({ ...props, onDone: () => notify(t("doneThanks")) });
  return null;
}

/**
 * The main wird as a small ring and what it counted, «١٠ د», in the toolbar; in a rail ([rail]) the ring alone with
 * the number in it. It opens «وردي». The minutes move between two writes, as the clock counts them.
 */
export function WirdChip({
  rail,
  instead = null,
  onOpen,
}: {
  rail: boolean;
  /** What stands in its place on a day without a wird to show. */
  instead?: ReactNode;
  onOpen: () => void;
}) {
  const { on } = useWird();
  const words = useWirdWords();
  const { t } = words;
  const waiting = useSyncExternalStore(waitingSeconds.subscribe, waitingSeconds.get, () => 0);
  const main = on.stands[0];
  if (!main || on.paused) return instead;
  const live = main.kind === "reading" && !main.pages ? Math.floor(waiting / 60) : 0;
  const stand = { ...main, value: main.value + live };
  const done = stand.state === "done" || (stand.target > 0 && stand.value >= stand.target);
  const label = done
    ? t("chipDone")
    : t("chip", {
        amount: stand.target
          ? t("progressOf", {
              value: formatNumber(stand.value),
              target: words.amount(stand.target, stand.pages),
            })
          : words.amount(stand.value, stand.pages),
      });
  const share = done ? 1 : shareOf(stand);
  return rail ? (
    <button
      type="button"
      className="icon-btn plain wird-rail-chip"
      aria-label={label}
      title={label}
      onClick={onOpen}
    >
      <Ring share={share} size={34} stroke={3}>
        <span className="text-[0.7rem] leading-none font-bold">{formatNumber(stand.value)}</span>
      </Ring>
    </button>
  ) : (
    <button type="button" className="wird-chip" aria-label={label} title={label} onClick={onOpen}>
      <Ring share={share} size={22} stroke={3} />
      <span>{words.short(stand.value, stand.pages)}</span>
    </button>
  );
}
