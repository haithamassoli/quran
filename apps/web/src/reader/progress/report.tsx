/**
 * «التقرير»: a page about the reader for a teacher or a parent, opened from «تقدّمي» (screen.tsx). The browser makes the
 * PDF: printing keeps the text as text, and its dialog saves a file or sends it to a printer. What the page has is worked
 * out by shared/core (`progressReport`); the phones share the same page as a file.
 */
import { Printer } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useState } from "react";
import { createPortal } from "react-dom";
import { counted, formatNumber } from "@/lib/format";
import { listSurahs, progressReportOf } from "@/lib/quran";
import type { Hifz } from "../hifz/store";
import { Segmented } from "../segmented";
import { Halves } from "../wird/parts";
import type { Wird } from "../wird/store";
import type { ProgressSpan, Report } from "./model";
import type { ProgressWords } from "./words";
import "./report.css";

type ReportWords = ReturnType<typeof useTranslations<"Progress.report">>;
const spans = ["week", "month", "year"] as const satisfies ProgressSpan[];
const surahs = listSurahs();

interface Records {
  wird: Wird;
  hifz: Hifz;
  words: ProgressWords;
}

export function ReportView({ wird, hifz, words }: Records) {
  const t = useTranslations("Progress.report");
  // A week: what a teacher who sees the reader each week asks for, and the only one with its days.
  const [span, setSpan] = useState<(typeof spans)[number]>("week");
  const report: Report = JSON.parse(progressReportOf(wird.book, hifz.book, span, wird.today));
  const empty = isEmpty(report);
  const paper = !empty && <Paper report={report} words={words} />;
  return (
    <>
      <Halves
        footFirst
        first={
          <>
            <Segmented
              label={words.t("span")}
              className="plan-tabs"
              value={span}
              choices={spans.map((value) => ({ value, label: words.wird.t(`span.${value}`) }))}
              onChange={setSpan}
            />
            <p className="px-1 text-sm text-muted-foreground">{t(empty ? "nothing" : "hint")}</p>
          </>
        }
        second={paper}
        foot={
          <div className="plan-foot">
            <button
              type="button"
              className="primary-btn wird-main flex-1"
              disabled={empty}
              onClick={() => print(`${t("heading")} ${words.wird.day(report.to)}`)}
            >
              <Printer aria-hidden className="size-5" />
              {t("print")}
            </button>
          </div>
        }
      />
      {/* Another copy, on the body itself: a sheet is a dialog in the top layer, which printers cut at one window. */}
      {createPortal(<div className="report-print">{paper}</div>, document.body)}
    </>
  );
}

/** The browser offers the title of the page as the name of the file. */
function print(name: string) {
  const title = document.title;
  document.title = name;
  // Some browsers go on before their dialog is closed.
  window.addEventListener(
    "afterprint",
    () => {
      document.title = title;
    },
    { once: true },
  );
  window.print();
}

const isEmpty = ({ hifz, figures }: Report) =>
  !(hifz && (hifz.known !== 0 || hifz.goal || hifz.target)) &&
  !figures.read &&
  !figures.recited &&
  !figures.done;

/** The A4 page, dark on white in every theme. The name, the teacher and the notes are lines to write on. */
function Paper({ report, words }: { report: Report; words: ProgressWords }) {
  const t = useTranslations("Progress.report");
  const { figures, hifz, days } = report;
  const pages = (count: number) => words.wird.amount(count, true);
  const count = (value: number) => words.hifz("days", counted(value));
  const date = (day: number) => words.day(day, report.to);
  const recites = days.some((day) => day.recited);
  return (
    <article className="report-paper" aria-label={t("heading")}>
      <div>
        <header>
          <div>
            <h3>{t("heading")}</h3>
            <p>
              {t("period", {
                from: date(report.from),
                to: `${words.wird.dayMonth(report.to)} ${words.wird.year(report.to)}`,
              })}
            </p>
          </div>
          <b>{t("app")}</b>
        </header>
        <div className="report-blanks">
          <Blank label={t("name")} />
          <Blank label={t("teacher")} />
        </div>
        {hifz && (
          <section>
            <h4>{t("hifz")}</h4>
            <Figures
              shown={[
                [t("known"), hifz.known && pages(hifz.known)],
                [t("learned"), hifz.learned && pages(hifz.learned)],
                [t("recited"), figures.recited && count(figures.recited)],
              ]}
            />
            <Line label={t("places")}>
              {hifz.places.length > 0 &&
                t(hifz.more ? "more" : "list", { list: hifz.places.map(placeText).join("، ") })}
            </Line>
            <Line label={t("goal")}>{goalText(hifz, { t, words, date, pages })}</Line>
            <Line label={t("spots")}>
              {hifz.spots
                .map(({ surah, ayah }) => placeText({ surah, from: ayah, to: ayah }))
                .join("، ")}
            </Line>
          </section>
        )}
        {(figures.pages || figures.minutes || figures.done) && (
          <section>
            <h4>{t("reading")}</h4>
            <Figures
              shown={[
                [t("pages"), figures.pages && pages(figures.pages)],
                [t("time"), figures.minutes && words.wird.time(figures.minutes)],
                // Of how many is left out: it would count the days that were missed.
                [t("done"), figures.done && count(figures.done)],
              ]}
            />
          </section>
        )}
        {days.length > 0 && (
          <section>
            <h4>{t("days")}</h4>
            <table>
              <thead>
                <tr>
                  <th>{t("day")}</th>
                  <th>{t("dayPages")}</th>
                  <th>{t("dayTime")}</th>
                  {recites && <th>{t("dayRecited")}</th>}
                </tr>
              </thead>
              <tbody>
                {days.map((day) => (
                  <tr key={day.day}>
                    <td>{words.weekday(day.day, report.to)}</td>
                    <td>{day.pages > 0 && pages(day.pages)}</td>
                    <td>{day.minutes > 0 && words.wird.time(day.minutes)}</td>
                    {recites && <td>{day.recited && t("dayYes")}</td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )}
        <footer>
          <Blank label={t("notes")} />
          <i />
        </footer>
      </div>
    </article>
  );
}

/** What the reader is on the way to: «الجزء ٣٠، بقي منه ١٦ صفحة، والموعد ٢٠ فبراير». */
function goalText(
  { goal, target, known }: NonNullable<Report["hifz"]>,
  {
    t,
    words,
    date,
    pages,
  }: {
    t: ReportWords;
    words: ProgressWords;
    date: (day: number) => string;
    pages: (count: number) => string;
  },
) {
  if (target) {
    const { juzs, surahs: chosen, pages: ranges } = target.target.scope;
    const names = [
      ...juzs.map((juz) => words.hifz("juz", { number: formatNumber(juz) })),
      ...chosen.map((surah) => words.hifz("surahName", { name: surahName(surah) })),
      ...ranges.map(({ first, last }) => words.hifz("pageRange", { range: range(first, last) })),
    ];
    const what =
      names.length > 2
        ? words.hifz("andMore", { names: names.slice(0, 2).join("، ") })
        : names.join("، ");
    if (!target.pagesLeft) return `${what}، ${t("goalDone")}`;
    const left = known !== null && t("goalLeft", { pages: pages(target.pagesLeft) });
    const by = target.target.by !== null && t("goalBy", { date: date(target.target.by) });
    return [what, left, by].filter(Boolean).join("، ");
  }
  return goal && t(`goalKind.${goal.goal.kind}`, { date: date(goal.goal.day) });
}

const surahName = (surah: number) => surahs[surah - 1]?.nameArabic ?? formatNumber(surah);
const range = (first: number, last: number) =>
  first === last ? formatNumber(first) : `${formatNumber(first)}–${formatNumber(last)}`;
const placeText = ({ surah, from, to }: { surah: number; from: number; to: number }) =>
  from === 1 && to === surahs[surah - 1]?.ayahCount
    ? surahName(surah)
    : `${surahName(surah)} ${range(from, to)}`;

/** Each over what it counts; one of nothing is left out. */
function Figures({ shown }: { shown: [label: string, value: string | number | null][] }) {
  const some = shown.filter(([, value]) => value);
  return (
    some.length > 0 && (
      <dl>
        {some.map(([label, value]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd>{value}</dd>
          </div>
        ))}
      </dl>
    )
  );
}

function Line({ label, children }: { label: string; children: ReactNode }) {
  return (
    children && (
      <p>
        <b>{label}:</b> {children}
      </p>
    )
  );
}

function Blank({ label }: { label: string }) {
  return (
    <p className="report-blank">
      {label}
      <i />
    </p>
  );
}
