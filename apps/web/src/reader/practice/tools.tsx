import type { MemorizationPassage } from "@tilawa/core";
import {
  ArrowLeft,
  BookOpen,
  CalendarCheck,
  ClipboardCheck,
  Headphones,
  Highlighter,
  History as HistoryIcon,
  ListChecks,
  LogOut,
  Settings,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useId, useState } from "react";
import { formatNumber } from "@/lib/format";
import { readData } from "../data";
import { useHifz } from "../hifz/store";
import { Retry } from "../pages";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import { ReaderSwitch } from "../switch";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { Guided } from "./guided";
import { Listen } from "./listen";
import { dueAyahs } from "./progress";
import { History } from "./results";
import { usePracticeSettings } from "./settings";
import { WeakSpots } from "./weak";

/**
 * «أدوات الحفظ», the one door of the mode to everything its bars leave out, as on Android and iOS: «حفظي» in a row,
 * the exercises («تدرّب»), the weak spots over the others as tiles, what was kept for review as a list («راجع»), the
 * step of ＋ and −, and at the foot the settings and the way out. A tool opens in this sheet, with a way back to the
 * list; the marked words, the similar passages and the settings are sheets of their own, which replace it.
 */
type Tool = "review" | "listen" | "results" | "tools";

const doorClass = "bg-card rounded-2xl hover:bg-accent";
// The name under the icon: side by side, a name in half a narrow phone would break over three lines.
const tileClass = `${doorClass} flex min-h-18 flex-col items-center justify-center gap-1 px-2 py-2.5 text-center text-sm leading-snug`;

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
  onClose,
  start,
  onMarks,
  onSimilar,
  onSettings,
  onExit,
  onHifz,
  onTests,
  passage,
  onRecite,
}: {
  catalog: Catalog;
  page: ReaderPage;
  onClose: () => void;
  start: Tool;
  onMarks: () => void;
  onSimilar: () => void;
  onSettings: () => void;
  onExit: () => void;
  onHifz: () => void;
  /** «اختبارات» of «حفظي». */
  onTests: () => void;
  /** Today's lesson, for [start] on «استمع وردّد»; the sheet is then only that. */
  passage?: MemorizationPassage;
  /** Recites it on the page instead of over it. */
  onRecite?: () => void;
}) {
  const teacher = useId();
  const t = useTranslations();
  const [tool, setTool] = useState(start);
  const [rows, setRows] = useState<Ayah[]>();
  const [failed, setFailed] = useState(false);
  const [range, setRange] = useState<MemorizationPassage>();
  const settings = usePracticeSettings();
  const due = dueAyahs(settings);
  const { record, view } = useHifz();
  const { done, total } = view.today;
  const marked = Object.keys(settings.marks).length;
  const lookup = tool === "review" || tool === "listen";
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
          tool !== "tools" &&
          !passage && (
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
                  label={t("Hifz.title")}
                  detail={
                    total > 0 && !record.plan.quiet && !record.plan.paused
                      ? t("Hifz.doneOf", { done: formatNumber(done), total: formatNumber(total) })
                      : undefined
                  }
                  onClick={onHifz}
                />
              </div>
              <section>
                <h3 className="mb-2 px-1 text-sm font-medium text-muted-foreground">
                  {t("Training.train")}
                </h3>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    className={`${doorClass} col-span-full flex min-h-13 items-center gap-3 px-3 py-2 text-start`}
                    onClick={() => setTool("review")}
                  >
                    <ListChecks className="shrink-0 text-primary" size={20} aria-hidden />
                    {t("Training.review")}
                  </button>
                  <button type="button" className={tileClass} onClick={() => setTool("listen")}>
                    <Headphones className="shrink-0 text-primary" size={20} aria-hidden />
                    {t("Training.listen")}
                  </button>
                  <button type="button" className={tileClass} onClick={onTests}>
                    <ClipboardCheck className="shrink-0 text-primary" size={20} aria-hidden />
                    {t("Training.test")}
                  </button>
                </div>
              </section>
              <section>
                <h3 className="mb-2 px-1 text-sm font-medium text-muted-foreground">
                  {t("Training.revise")}
                </h3>
                <div className="divide-y overflow-hidden rounded-2xl bg-card">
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
              {/* Also in the settings: chosen for one recitation and not for the next, so it is close to «سمّع».
                  Its name alone does not say what it does, so a line under it does. */}
              <label className="flex cursor-pointer items-center justify-between gap-3 rounded-2xl bg-card px-3 py-2">
                <span>
                  <span id={`${teacher}-title`} className="block">
                    {t("Practice.teacher")}
                  </span>
                  <span
                    id={`${teacher}-brief`}
                    className="block text-sm leading-normal text-muted-foreground"
                  >
                    {t("Practice.teacherBrief")}
                  </span>
                </span>
                <ReaderSwitch
                  aria-labelledby={`${teacher}-title`}
                  aria-describedby={`${teacher}-brief`}
                  checked={settings.teacher === true}
                  onChange={(on) => settings.update({ teacher: on })}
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
          {tool === "results" && <History catalog={catalog} />}
          {lookup &&
            (!rows ? (
              failed ? (
                <Retry retry={() => setFailed(false)} />
              ) : (
                <p role="status">{t("Study.loading")}</p>
              )
            ) : tool === "listen" ? (
              <Listen
                page={page}
                catalog={catalog}
                rows={rows}
                passage={passage}
                recite={onRecite ?? setRange}
              />
            ) : (
              <WeakSpots
                catalog={catalog}
                rows={rows}
                due={due}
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
