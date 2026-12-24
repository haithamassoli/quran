import type { MemorizationPassage } from "@tilawa/core";
import { Mic } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { quizOrder } from "@/lib/quran";
import { reference, StorageError } from "../navigation/common";
import type { Ayah, Catalog } from "../types";
import { usePracticeSettings } from "./settings";

/** «راجع مواضع ضعفي»: each ayah due for review, recalled and then judged. */
export function WeakSpots({
  catalog,
  rows,
  due,
  recite,
  close,
}: {
  catalog: Catalog;
  rows: Ayah[];
  due: Set<number>;
  recite: (passage: MemorizationPassage) => void;
  close: () => void;
}) {
  const t = useTranslations();
  const { track } = usePracticeSettings();
  // Drawn once: judging an ayah takes it out of what is due.
  const [order] = useState(() =>
    quizOrder(
      "weak",
      rows.map((row) => row.text),
      rows.map((row) => row.page),
      rows.flatMap((row, i) => (due.has(row.key) ? [i] : [])),
    ),
  );
  const [index, setIndex] = useState(0);
  const [score, setScore] = useState(0);
  const [failed, setFailed] = useState(false);
  const [reveal, setReveal] = useState(false);
  const row = rows[order[index] ?? -1];
  if (!order.length) return <p>{t("Training.noSpots")}</p>;
  if (!row)
    return (
      <div className="settles space-y-4">
        <h3 className="font-semibold">{t("Training.graded")}</h3>
        <p>
          {t("Training.summary", { done: formatNumber(score), total: formatNumber(order.length) })}
        </p>
        {failed && <StorageError />}
        <button className="pill w-full" type="button" onClick={close}>
          {t("Practice.done")}
        </button>
      </div>
    );
  const { key, surah, ayah, text } = row;
  function grade(mastered: boolean) {
    if (!track(mastered ? "master" : "confirm", key * 1000)) setFailed(true);
    if (mastered) setScore(score + 1);
    setIndex(index + 1);
    setReveal(false);
  }
  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between gap-2" aria-live="polite">
        {t("Training.prompt")}
        <span className="shrink-0 text-sm text-muted-foreground">
          {t("Similar.count", {
            current: formatNumber(index + 1),
            total: formatNumber(order.length),
          })}
        </span>
      </div>
      <div key={index} className="settles rounded-2xl bg-card p-4">
        <p className="text-primary">{reference(catalog, key)}</p>
        <p className="quran-font appears text-2xl leading-[2]" key={String(reveal)}>
          {reveal ? text : "…"}
        </p>
      </div>
      {failed && <StorageError />}
      <div className="flex flex-wrap gap-2">
        {reveal ? (
          <>
            <button className="primary-btn flex-1" type="button" onClick={() => grade(true)}>
              {t("Training.master")}
            </button>
            <button className="pill flex-1" type="button" onClick={() => grade(false)}>
              {t("Training.again")}
            </button>
          </>
        ) : (
          <>
            <button type="button" className="primary-btn flex-1" onClick={() => setReveal(true)}>
              {t("Similar.reveal")}
            </button>
            <button
              type="button"
              className="pill flex-1"
              onClick={() => recite({ surah, fromAyah: ayah, toAyah: ayah })}
            >
              <Mic />
              {t("Training.recite")}
            </button>
          </>
        )}
      </div>
    </div>
  );
}
