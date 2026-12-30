import { useTranslations } from "next-intl";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { celebrate } from "../notice";
import { type Shown, useWirdCount } from "./count";
import { icons, mainOf, shareOf } from "./parts";
import { Ring } from "./ring";
import { useWirdToday } from "./store";
import { useWirdWords } from "./words";
import "./wird.css";

/**
 * What «وردي» puts in the reader, loaded only for a reader who has a record (reader.tsx): the count of the reading and
 * the chip in its bar.
 */

/** Counts while the reader reads (count.ts), and says once a day when the day's wird is done. */
export function WirdCount(props: Shown) {
  const t = useTranslations("Wird");
  useWirdCount({ ...props, onDone: () => celebrate(t("doneToday"), t("doneThanks")) });
  return null;
}

/**
 * The main wird as a small ring and what it counted, «١٠ د», in the toolbar; in a rail ([rail]) the ring alone with
 * the number in it. Until there is something to count the ring holds the icon of its kind. It opens «وردي».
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
  const on = useWirdToday();
  const words = useWirdWords();
  const { t } = words;
  const stand = mainOf(on);
  if (!stand || on.paused) return instead;
  const label =
    stand.state === "done"
      ? t("chipDone")
      : t("chip", {
          amount:
            stand.state === "rest"
              ? t("rest")
              : !stand.value
                ? words.notBegun(stand.target > 0 && words.amount(stand.target, stand.pages))
                : stand.target
                  ? words.progress(stand)
                  : words.amount(stand.value, stand.pages),
        });
  const share = shareOf(stand);
  const Icon = icons[stand.kind];
  return rail ? (
    <button
      type="button"
      className="icon-btn plain wird-rail-chip"
      aria-label={label}
      title={label}
      onClick={onOpen}
    >
      <Ring share={share} size={34} stroke={3}>
        {stand.value ? (
          <span className="text-[0.7rem] leading-none font-bold">{formatNumber(stand.value)}</span>
        ) : (
          <Icon aria-hidden className="size-4" />
        )}
      </Ring>
    </button>
  ) : (
    <button type="button" className="wird-chip" aria-label={label} title={label} onClick={onOpen}>
      {stand.value ? (
        <>
          <Ring share={share} size={22} stroke={3} />
          <span>{words.short(stand.value, stand.pages)}</span>
        </>
      ) : (
        <Ring share={share} size={32} stroke={3}>
          <Icon aria-hidden className="size-4" />
        </Ring>
      )}
    </button>
  );
}
