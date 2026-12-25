import {
  CircleCheck,
  Eye,
  EyeOff,
  GitCompareArrows,
  Headphones,
  Mic,
  Undo2,
  X,
} from "lucide-react";
import { useEffect, useRef } from "react";
import { formatNumber } from "@/lib/format";
import { placeName } from "../similar/card";
import type { Catalog } from "../types";
import type { Grade, Recitation } from "./model";
import { GradeChoice, Lead, Row } from "./parts";
import type { Portion } from "./portion";
import { useWords } from "./words";
import "./hifz.css";

/**
 * Takes the focus on arriving, once nothing has it: each step draws the page anew, and the grade that was pressed is
 * gone. A screen reader then says where the reader is.
 */
function useArrival<T extends HTMLElement>() {
  const ref = useRef<T>(null);
  useEffect(() => {
    if (document.activeElement === document.body) ref.current?.focus({ preventScroll: true });
  }, []);
  return ref;
}

/**
 * What stands around the page while today's portion is recited on it (practice/index.tsx draws the page): the bar
 * over it, the four grades under it, and the end. The step itself is worked out in portion.ts.
 */
export function PortionBar({
  catalog,
  portion,
  quiet,
  onExit,
}: {
  catalog: Catalog;
  portion: Portion;
  /** The counts are hidden: the line says as much without them. */
  quiet: boolean;
  onExit: () => void;
}) {
  const words = useWords(catalog);
  const { t } = words;
  const { steps, index, before } = portion;
  const step = steps[index];
  const place = useArrival<HTMLDivElement>();
  if (!step) return null;
  const total = before + steps.length;
  return (
    <div className="hifz-session-bar">
      <div className="flex items-center gap-1">
        <button type="button" className="icon-btn" aria-label={t("session.leave")} onClick={onExit}>
          <X aria-hidden />
        </button>
        <div ref={place} tabIndex={-1} className="min-w-0 flex-1 text-center outline-none">
          <p className="truncate font-semibold">
            {words.run({
              part: step.part,
              surah: step.surah,
              firstPage: step.page,
              lastPage: step.page,
              firstAyah: step.from,
              lastAyah: step.to,
            })}
          </p>
          <p className="truncate text-sm text-muted-foreground">
            {quiet
              ? words.reason(step)
              : t("session.count", {
                  at: formatNumber(before + index + 1),
                  total: formatNumber(total),
                  reason: words.reason(step),
                })}
          </p>
        </div>
        {/* As wide as the button at the other end, so the place stands in the middle. */}
        <span className="icon-btn invisible" aria-hidden />
      </div>
      <div className="hifz-line" aria-hidden>
        <i style={{ width: `${((before + index) / total) * 100}%` }} />
      </div>
    </div>
  );
}

export function PortionPanel({
  catalog,
  portion,
  learning,
  whole,
  ready,
  similar,
  onSimilar,
  onLearned,
  onListen,
  onRecite,
  onShow,
  onGrade,
  onBack,
}: {
  catalog: Catalog;
  portion: Portion;
  /** A lesson is read and repeated before it is recited. */
  learning: boolean;
  whole: boolean;
  /** The page of the step is the one that shows. */
  ready: boolean;
  /** What the reader memorized that the lesson can be mixed with, by the web's numbers. */
  similar: number[];
  onSimilar: () => void;
  onLearned: () => void;
  onListen: () => void;
  onRecite: () => void;
  onShow: () => void;
  onGrade: (grade: Grade) => void;
  /** To the step before, to grade it again. */
  onBack?: () => void;
}) {
  const { t } = useWords(catalog);
  if (learning)
    return (
      <div className="hifz-panel">
        <p className="px-1 font-semibold">{t("session.lesson")}</p>
        {similar.length > 0 && (
          <Row
            title={t("session.similar")}
            detail={`${similar
              .slice(0, 3)
              .map((key) => placeName(catalog, key))
              .join("، ")}${similar.length > 3 ? "…" : ""}`}
            start={<GitCompareArrows className="size-5 shrink-0 text-primary" aria-hidden />}
            end={<Lead />}
            onClick={onSimilar}
          />
        )}
        {/* Side by side the two leave the row its room: the page does not shrink as it comes. */}
        <div className={similar.length ? "flex gap-2 *:flex-1" : "contents"}>
          <button
            type="button"
            className="primary-btn hifz-main"
            disabled={!ready}
            onClick={onLearned}
          >
            {t("session.ready")}
          </button>
          <button type="button" className="pill tonal hifz-main" onClick={onListen}>
            <Headphones aria-hidden />
            {t("session.listen")}
          </button>
        </div>
      </div>
    );
  return (
    <div className="hifz-panel">
      <div className="flex min-h-11 items-center justify-between gap-2">
        <p className="px-1 font-semibold">{t("session.how")}</p>
        {onBack && (
          <button type="button" className="pill plain text-sm" onClick={onBack}>
            <Undo2 aria-hidden />
            {t("session.edit")}
          </button>
        )}
      </div>
      <fieldset disabled={!ready} className="contents">
        <GradeChoice
          hideLabel
          label={t("session.how")}
          name={(grade) => t(`grade.${grade}`)}
          value={portion.given[portion.index]?.grade}
          onChange={onGrade}
        />
      </fieldset>
      <div className="flex gap-2">
        <button
          type="button"
          className="pill tonal hifz-main flex-1"
          disabled={!ready}
          onClick={onRecite}
        >
          <Mic aria-hidden />
          {t("recite")}
        </button>
        <button
          type="button"
          className="pill tonal hifz-main flex-1"
          disabled={!ready}
          onClick={onShow}
        >
          {whole ? <EyeOff aria-hidden /> : <Eye aria-hidden />}
          {t(whole ? "session.hide" : "session.show")}
        </button>
      </div>
    </div>
  );
}

/** The end: that it is done, and the way back. Nothing is counted or compared here. */
export function PortionDone({
  catalog,
  portion,
  onPortion,
  onExit,
}: {
  catalog: Catalog;
  portion: Portion;
  onPortion: (portion: Portion) => void;
  onExit: () => void;
}) {
  const { t } = useWords(catalog);
  const place = useArrival<HTMLHeadingElement>();
  const last = portion.steps.length - 1;
  // A lesson that did not hold is no memorization yet: the record keeps it for the rest of the day.
  const stays = portion.steps.some(
    ({ part }, i) => part === "new" && portion.given[i]?.grade === "lost",
  );
  return (
    <div className="hifz-end">
      <div className="settles flex flex-1 flex-col items-center justify-center text-center">
        <CircleCheck className="hifz-seal" strokeWidth={1.5} aria-hidden />
        <h2 ref={place} tabIndex={-1} className="mt-4 text-3xl font-bold outline-none">
          {t("finished")}
        </h2>
        <p className="mt-1 text-muted-foreground">
          {t(stays ? "session.lessonStays" : "finishedHint")}
        </p>
      </div>
      <button type="button" className="primary-btn hifz-main w-full" onClick={onExit}>
        {t("session.back")}
      </button>
      <button
        type="button"
        className="pill plain hifz-main w-full"
        onClick={() => onPortion({ ...portion, index: last, finished: false })}
      >
        {t("session.edit")}
      </button>
    </div>
  );
}

/** The one of [given] that says [portion]'s step was recited whole, if the take reached it. */
export const answerTo = (portion: Portion, given: Recitation[]) => {
  const step = portion.steps[portion.index];
  return given.find(
    ({ unit, from = 1, to = 999 }) =>
      step && unit === step.unit && from <= step.from && to >= step.to,
  );
};
