import type { MemorizationPassage } from "@tilawa/core";
import {
  ArrowLeft,
  CalendarCheck,
  Headphones,
  History as HistoryIcon,
  ListChecks,
  Shuffle,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState } from "react";
import { readData } from "../data";
import { rowClass } from "../navigation/common";
import { Retry } from "../pages";
import { Sheet } from "../sheet";
import type { Ayah, Catalog, GoTo, ReaderPage } from "../types";
import { Daily } from "./daily";
import { Guided } from "./guided";
import { Listen } from "./listen";
import { dueAyahs } from "./progress";
import { Quiz } from "./quiz";
import { History } from "./results";
import { usePracticeSettings } from "./settings";

const tools = {
  review: ListChecks,
  listen: Headphones,
  quiz: Shuffle,
  daily: CalendarCheck,
  results: HistoryIcon,
};
type Tool = keyof typeof tools | "tools";

export function Tools({
  catalog,
  page,
  goTo,
  onClose,
  start,
}: {
  catalog: Catalog;
  page: ReaderPage;
  goTo: GoTo;
  onClose: () => void;
  start: Tool;
}) {
  const t = useTranslations();
  const [tool, setTool] = useState(start);
  const [rows, setRows] = useState<Ayah[]>();
  const [failed, setFailed] = useState(false);
  const [range, setRange] = useState<MemorizationPassage>();
  const due = dueAyahs(usePracticeSettings());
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
          {tool === "tools" &&
            (Object.keys(tools) as (keyof typeof tools)[]).map((name) => {
              const Icon = tools[name];
              return (
                <button type="button" className={rowClass} key={name} onClick={() => setTool(name)}>
                  <Icon className="text-primary" size={21} aria-hidden />
                  {t(`Training.${name}`)}
                </button>
              );
            })}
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
