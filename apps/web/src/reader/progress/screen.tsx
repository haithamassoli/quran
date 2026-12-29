/**
 * «تقدّمي»: «وردي» and «حفظي» together, how the reader keeps to them over a while, the days of a year and what they
 * finished. A screen of its own over Settings, whose card leads to it (card.tsx); each of the two plans opens over it.
 * It shows what shared/core works out of their records (`progress`), and changes nothing.
 */
import {
  BookMarked,
  BookOpenCheck,
  CalendarCheck,
  CheckCheck,
  FileText,
  type LucideIcon,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useState } from "react";
import { counted, formatNumber } from "@/lib/format";
import { progressBegun, progressFiguresOf, progressMilestones } from "@/lib/quran";
import { Lead, Lines, Rows, Section } from "../hifz/parts";
import { type Hifz, useHifz } from "../hifz/store";
import { wirdSummary } from "../plans";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import { sidewaysQuery, useMedia } from "../window-shape";
import { Figure, Halves } from "../wird/parts";
import { useWird, type Wird } from "../wird/store";
import { Activity } from "./activity";
import type { Figures as FiguresOf, Milestone, ProgressSpan } from "./model";
import { ReportView } from "./report";
import { khatmaUnderWay, type ProgressWords, useProgressWords } from "./words";
import "../plan.css";
import "../wird/wird.css";
import "./progress.css";

/** Where the two parts stand beside each other (`Halves`): the wide sheet, and a phone on its side. */
const wideQuery = `(min-width: 56rem), ${sidewaysQuery}`;
const spans = ["week", "month", "year", "all"] as const satisfies ProgressSpan[];
/** The milestones shown before the reader asks for all of them. */
const LATEST = 5;

interface Records {
  wird: Wird;
  hifz: Hifz;
  words: ProgressWords;
}

export function ProgressScreen({
  onClose,
  onBack,
  onWird,
  onHifz,
}: {
  onClose: () => void;
  onBack: () => void;
  onWird: () => void;
  onHifz: () => void;
}) {
  const wird = useWird();
  const hifz = useHifz();
  const words = useProgressWords();
  const back = useTranslations("Navigation")("back");
  const wide = useMedia(wideQuery);
  // Here, as the parts are made anew when the window turns from one column to two.
  const [span, setSpan] = useState<ProgressSpan>("month");
  const [picked, pick] = useState<number>();
  const [all, showAll] = useState(false);
  const [reporting, report] = useState(false);
  const { t } = words;
  const records = { wird, hifz, words };
  const milestones: Milestone[] = JSON.parse(progressMilestones(wird.book, hifz.book));
  const { shown, any } = figuresOf(records, span);
  // None for who only memorizes and hides the numbers of it: a span would then change nothing. One that has no figure
  // keeps the way to those that have.
  const figures = any && (
    <>
      <Segmented
        label={t("span")}
        className="plan-tabs"
        value={span}
        choices={spans.map((value) => ({
          value,
          label: value === "all" ? t("all") : words.wird.t(`span.${value}`),
        }))}
        onChange={setSpan}
      />
      {shown.length > 0 && (
        <div className="progress-figures">
          {shown.map((figure) => (
            <Figure key={figure.label} {...figure} />
          ))}
        </div>
      )}
    </>
  );
  const activity = (
    <Section title={t("activity")}>
      <Activity {...records} picked={picked} pick={pick} />
    </Section>
  );
  const plans = <Plans {...records} onWird={onWird} onHifz={onHifz} />;
  const finished = milestones.length > 0 && (
    <Milestones
      milestones={milestones}
      today={wird.today}
      words={words}
      all={all}
      showAll={() => showAll(true)}
    />
  );
  const begun = progressBegun(wird.book, hifz.book);
  return (
    <Sheet
      title={t(reporting ? "report.title" : "title")}
      size="full"
      onClose={onClose}
      back={{ label: back, onBack: reporting ? () => report(false) : onBack }}
      actions={
        begun &&
        !reporting && (
          <button
            type="button"
            className="icon-btn"
            aria-label={t("report.title")}
            title={t("report.title")}
            onClick={() => report(true)}
          >
            <FileText aria-hidden />
          </button>
        )
      }
    >
      <div className="wird progress-screen @container">
        {reporting ? (
          <ReportView {...records} />
        ) : !begun ? (
          // From the search of Settings: the card leads elsewhere until there is something to show.
          <>
            <p className="text-muted-foreground">{t("start")}</p>
            {plans}
          </>
        ) : wide ? (
          <Halves
            first={
              <>
                {figures}
                {plans}
              </>
            }
            second={
              <>
                {activity}
                {finished}
              </>
            }
          />
        ) : (
          <>
            {figures}
            {activity}
            {plans}
            {finished}
          </>
        )}
      </div>
    </Sheet>
  );
}

/** Each figure of the span and what it is of, and whether any span has some. */
function figuresOf({ wird, hifz, words }: Records, span: ProgressSpan) {
  const { t } = words;
  const { record } = hifz;
  const { minutes, pages, read, done, asked, commitment, recited }: FiguresOf = JSON.parse(
    progressFiguresOf(wird.book, hifz.book, span, wird.today),
  );
  const days = (count: number) => (count ? words.hifz("days", counted(count)) : t("noDay"));
  const recites =
    (record.started || record.units.length > 0 || record.active.length > 0) && !record.plan.quiet;
  const shown: { value: string; label: string }[] = [];
  // Left out at zero when something was read all the same, less than a minute or without a page.
  if (minutes || (minutes === 0 && !read))
    shown.push({ value: minutes ? words.wird.time(minutes) : t("nothing"), label: t("time") });
  if (pages || (pages === 0 && !read))
    shown.push({ value: pages ? formatNumber(pages) : t("nothing"), label: t("pages") });
  if (asked > 0)
    shown.push(
      done && commitment
        ? {
            value: words.wird.t("percent", { value: formatNumber(commitment) }),
            label: t("commitmentDays", { done: days(done), asked: formatNumber(asked) }),
          }
        : {
            // A share that rounds to nothing is told by its days too.
            value: done
              ? words.wird.t("progressOf", {
                  value: formatNumber(done),
                  target: formatNumber(asked),
                })
              : t("noDay"),
            label: t("commitment"),
          },
    );
  if (recites && recited !== null) shown.push({ value: days(recited), label: t("recited") });
  return { shown, any: minutes !== null || recites };
}

function Row({
  icon: Icon,
  title,
  detail,
  onClick,
}: {
  icon: LucideIcon;
  title: string;
  detail: ReactNode;
  onClick: () => void;
}) {
  return (
    <button type="button" className="wird-row" onClick={onClick}>
      <Icon aria-hidden className="size-6 shrink-0 text-primary" />
      <Lines title={title} detail={detail} />
      <Lead />
    </button>
  );
}

/** «القراءة والحفظ»: the way to each of the two, with how far it is. */
function Plans({
  wird,
  hifz,
  words,
  onWird,
  onHifz,
}: Records & { onWird: () => void; onHifz: () => void }) {
  const t = useTranslations();
  const khatma = khatmaUnderWay(wird);
  const { known } = hifz.view.totals;
  const { started, plan } = hifz.record;
  return (
    <Section title={words.t("plans")}>
      <Rows>
        <Row
          icon={BookOpenCheck}
          title={t("Wird.title")}
          detail={
            khatma
              ? `${words.khatma(khatma)}، ${words.t("left", {
                  pages: words.wird.amount(khatma.left, true),
                })}`
              : (wirdSummary(wird, words.wird) ?? words.t("wirdStart"))
          }
          onClick={onWird}
        />
        <Row
          icon={CalendarCheck}
          title={t("Hifz.title")}
          detail={
            known
              ? plan.quiet
                ? undefined
                : words.t("knownPages", counted(known))
              : started
                ? words.t("nothingKnown")
                : t("Settings.hifzStart")
          }
          onClick={onHifz}
        />
      </Rows>
    </Section>
  );
}

/** «محطات»: only what the reader finished, never what is still to come. */
function Milestones({
  milestones,
  today,
  words,
  all,
  showAll,
}: {
  milestones: Milestone[];
  today: number;
  words: ProgressWords;
  all: boolean;
  showAll: () => void;
}) {
  const { t } = words;
  const more = !all && milestones.length > LATEST;
  return (
    <Section title={t("milestones")}>
      <ol className="plan-rows">
        {(more ? milestones.slice(0, LATEST) : milestones).map(({ kind, day, number }) => {
          const Icon = kind === "khatma" ? BookMarked : CheckCheck;
          const date = words.day(day, today);
          return (
            <li key={`${kind}-${number}`} className="wird-row">
              <span className="wird-tile">
                <Icon aria-hidden />
              </span>
              <Lines
                title={
                  kind === "khatma"
                    ? t("finishedKhatma")
                    : kind === "juz"
                      ? t("finishedJuz", { number: formatNumber(number) })
                      : t("finishedQuran")
                }
                // The number of a khatma is in words: between two numbers the dot after it reads as an Arabic zero.
                detail={kind === "khatma" ? t("khatmaOn", { ...counted(number), day: date }) : date}
              />
            </li>
          );
        })}
      </ol>
      {more && (
        <button type="button" className="pill tonal mt-2" onClick={showAll}>
          {t("showAll")}
        </button>
      )}
    </Section>
  );
}
