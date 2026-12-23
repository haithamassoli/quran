import type { MemorizationPassage } from "@tilawa/core";
import {
  ArrowLeft,
  BookOpen,
  CalendarCheck,
  Grid3x3,
  Headphones,
  Highlighter,
  History as HistoryIcon,
  ListChecks,
  LogOut,
  Settings,
  Shuffle,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";
import { dailyPages } from "@/lib/quran";
import { readData } from "../data";
import { Retry } from "../pages";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import { ReaderSwitch } from "../switch";
import type { Ayah, Catalog, GoTo, ReaderPage } from "../types";
import { Daily, dayNumber } from "./daily";
import { Guided } from "./guided";
import { Listen } from "./listen";
import { PageMap } from "./map";
import { dueAyahs } from "./progress";
import { Quiz } from "./quiz";
import { History } from "./results";
import { type Preferences, usePracticeSettings } from "./settings";

/**
 * «أدوات الحفظ», the one door of the mode to everything its bars leave out, as on Android and iOS: today's plan in a
 * row, the exercises as tiles («تدرّب»), what was kept for review as a list («راجع»), the step of ＋ and −, and at the
 * foot the settings and the way out. A tool opens in this sheet, with a way back to the list; the marked words, the
 * similar passages and the settings are sheets of their own, which replace it.
 */
const training = { review: ListChecks, quiz: Shuffle, listen: Headphones };
type Tool = keyof typeof training | "daily" | "map" | "results" | "tools";

/** How many of today's pages are done, or nothing before a plan or after its last page. */
function today(plan: Preferences["plan"]) {
  if (!plan) return undefined;
  const day = dayNumber();
  const sections = dailyPages(
    plan.start,
    plan.fresh,
    plan.near,
    plan.far,
    Math.max(0, day - plan.since),
  );
  const pages = [...sections.fresh, ...sections.near, ...sections.far];
  const done = new Set(plan.day === day ? plan.done : []);
  return pages.length
    ? { done: pages.filter((n) => done.has(n)).length, total: pages.length }
    : undefined;
}

const rowClass =
  "flex min-h-11.5 w-full items-center gap-3 px-3 py-2 text-start hover:bg-accent focus-visible:-outline-offset-2";

function Row({
  icon: Icon,
  label,
  detail,
  onClick,
}: {
  icon: typeof ListChecks;
  label: string;
  detail?: ReactNode;
  onClick: () => void;
}) {
  return (
    <button type="button" className={rowClass} onClick={onClick}>
      <Icon className="shrink-0 text-primary" size={20} aria-hidden />
      <span className="min-w-0 flex-1">{label}</span>
      {detail !== undefined && <span className="text-sm text-muted-foreground">{detail}</span>}
    </button>
  );
}

export function Tools({
  catalog,
  page,
  goTo,
  onClose,
  start,
  onMarks,
  onSimilar,
  onSettings,
  onExit,
  onTest,
}: {
  catalog: Catalog;
  page: ReaderPage;
  goTo: GoTo;
  onClose: () => void;
  start: Tool;
  onMarks: () => void;
  onSimilar: () => void;
  onSettings: () => void;
  onExit: () => void;
  /** Recite a whole page from memory, wherever the reader is now. */
  onTest: (page: number) => void;
}) {
  const t = useTranslations();
  const [tool, setTool] = useState(start);
  const [rows, setRows] = useState<Ayah[]>();
  const [failed, setFailed] = useState(false);
  const [range, setRange] = useState<MemorizationPassage>();
  const settings = usePracticeSettings();
  const due = dueAyahs(settings);
  const plan = today(settings.plan);
  const marked = Object.keys(settings.marks).length;
  const tested = Object.keys(settings.pages ?? {}).length;
  const lookup = tool === "quiz" || tool === "review" || tool === "listen";
  useEffect(() => {
    if (!lookup || failed || rows) return;
    const controller = new AbortController();
    readData<Ayah[]>("lookup", controller.signal).then(
      (data) => {
        if (!controller.signal.aborted) setRows(data);
      },
      () => {
        if (!controller.signal.aborted) setFailed(true);
      },
    );
    return () => controller.abort();
  }, [lookup, failed, rows]);
  return (
    <>
      <Sheet
        title={t(`Training.${tool}`)}
        onClose={onClose}
        actions={
          tool !== "tools" && (
            <button
              className="icon-btn"
              type="button"
              onClick={() => setTool("tools")}
              aria-label={t("Navigation.back")}
            >
              <ArrowLeft className="rtl:rotate-180" />
            </button>
          )
        }
      >
        <div className="p-4">
          {tool === "tools" && (
            <div className="space-y-5">
              <div className="overflow-hidden rounded-2xl bg-card">
                <Row
                  icon={CalendarCheck}
                  label={t("Training.daily")}
                  detail={
                    plan &&
                    t("Training.progress", {
                      done: formatNumber(plan.done),
                      total: formatNumber(plan.total),
                    })
                  }
                  onClick={() => setTool("daily")}
                />
              </div>
              <section>
                <h3 className="mb-2 px-1 text-sm font-medium text-muted-foreground">
                  {t("Training.train")}
                </h3>
                <div className="grid grid-cols-2 gap-2">
                  {(Object.keys(training) as (keyof typeof training)[]).map((name) => {
                    const Icon = training[name];
                    return (
                      <button
                        type="button"
                        key={name}
                        className="flex min-h-13 items-center gap-2 rounded-2xl bg-card px-3 py-2 text-start text-sm leading-snug hover:bg-accent"
                        onClick={() => setTool(name)}
                      >
                        <Icon className="shrink-0 text-primary" size={20} aria-hidden />
                        {t(`Training.${name}`)}
                      </button>
                    );
                  })}
                </div>
              </section>
              <section>
                <h3 className="mb-2 px-1 text-sm font-medium text-muted-foreground">
                  {t("Training.revise")}
                </h3>
                <div className="divide-y overflow-hidden rounded-2xl bg-card">
                  <Row
                    icon={Grid3x3}
                    label={t("Training.map")}
                    detail={
                      tested
                        ? t("Training.pageCount", {
                            count: tested,
                            formatted: formatNumber(tested),
                          })
                        : undefined
                    }
                    onClick={() => setTool("map")}
                  />
                  <Row
                    icon={Highlighter}
                    label={t("Practice.marks")}
                    detail={marked ? formatNumber(marked) : undefined}
                    onClick={onMarks}
                  />
                  <Row icon={BookOpen} label={t("Similar.title")} onClick={onSimilar} />
                  <Row
                    icon={HistoryIcon}
                    label={t("Training.results")}
                    onClick={() => setTool("results")}
                  />
                </div>
              </section>
              <div className="flex items-center justify-between gap-3 rounded-2xl bg-card py-1.5 ps-3 pe-1.5">
                {t("Practice.step")}
                <Segmented
                  label={t("Practice.step")}
                  className="w-40"
                  value={settings.byWord ? "word" : "ayah"}
                  choices={[
                    { value: "ayah", label: t("Practice.ayah") },
                    { value: "word", label: t("Practice.word") },
                  ]}
                  onChange={(unit) => settings.update({ byWord: unit === "word" })}
                />
              </div>
              {/* Also in the settings: chosen for one recitation and not for the next, so it is close to «سمّع». */}
              <label className="flex cursor-pointer items-center justify-between gap-3 rounded-2xl bg-card px-3 py-2">
                {t("Practice.teacher")}
                <ReaderSwitch
                  checked={settings.teacher === true}
                  onChange={(teacher) => settings.update({ teacher })}
                />
              </label>
              <div className="grid grid-cols-2 gap-2">
                <button type="button" className="pill bg-card text-sm" onClick={onSettings}>
                  <Settings aria-hidden />
                  {t("Practice.settings")}
                </button>
                <button
                  type="button"
                  className="pill bg-card text-sm text-destructive"
                  onClick={onExit}
                >
                  <LogOut className="rtl:rotate-180" aria-hidden />
                  {t("Practice.exit")}
                </button>
              </div>
            </div>
          )}
          {tool === "daily" && (
            <Daily
              page={page.page}
              goTo={(n) => {
                onClose();
                goTo(n);
              }}
              weak={due.size}
              review={() => setTool("review")}
            />
          )}
          {tool === "map" && <PageMap catalog={catalog} page={page.page} recite={onTest} />}
          {tool === "results" && <History catalog={catalog} />}
          {lookup &&
            (!rows ? (
              failed ? (
                <Retry retry={() => setFailed(false)} />
              ) : (
                <p role="status">{t("Study.loading")}</p>
              )
            ) : tool === "listen" ? (
              <Listen page={page} catalog={catalog} rows={rows} recite={setRange} />
            ) : (
              <Quiz
                catalog={catalog}
                rows={rows}
                page={page.page}
                due={due}
                review={tool === "review"}
                recite={setRange}
                close={onClose}
              />
            ))}
        </div>
      </Sheet>
      {range && rows && (
        <Guided rows={rows} range={range} catalog={catalog} close={() => setRange(undefined)} />
      )}
    </>
  );
}
