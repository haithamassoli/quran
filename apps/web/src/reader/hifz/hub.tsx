import type { MemorizationPassage } from "@tilawa/core";
import { SlidersHorizontal } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { loadPage } from "../pages";
import { Guided } from "../practice/guided";
import { dueAyahs } from "../practice/progress";
import { usePracticeSettings } from "../practice/settings";
import { SimilarSheet } from "../practice/similar";
import { WeakSpots } from "../practice/weak";
import { remindersOffered } from "../reminders/present";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import { ReaderSwitch } from "../switch";
import type { Catalog, GoTo, ReaderPage } from "../types";
import { Builder } from "./builder";
import { GoalForm } from "./goal";
import { changes, type Draft, draftOf, everything, KnownPicker, pagesIn } from "./known";
import type { Path, Plan, Request, Run, SavedTest, Test } from "./model";
import { pairsRequest } from "./pairs";
import { Lead, Row, Rows } from "./parts";
import { PlanFields } from "./plan";
import { type Step, stepsOf } from "./portion";
import { JuzPages, Progress } from "./progress";
import { Result } from "./result";
import { Placement, TestRun, WithAyahs } from "./run";
import { juzTest, type Setup } from "./setup";
import { MySimilar } from "./similar";
import { Start } from "./start";
import { allUnits, pageOfAyah, useHifz } from "./store";
import { Tests } from "./tests";
import { offerPlacement, Today } from "./today";
import { useWords } from "./words";
import "./hifz.css";

const tabs = ["today", "progress", "tests"] as const;
type Tab = (typeof tabs)[number];

/** What the sheet shows; `home` is the three sections, and the way back leads to it but where [parent] says. */
type Screen =
  | { at: "home" }
  | { at: "start" }
  | { at: "known"; path?: Path }
  | { at: "time"; path: Path }
  | { at: "plan" }
  /** [from]: where it was opened, and leads back to. */
  | { at: "goal"; from?: Screen }
  | { at: "restart" }
  | { at: "juz"; juz: number }
  /** The builder, for an exam or any other test, or to change one that is kept. */
  | { at: "build"; exam: boolean; test?: SavedTest }
  | { at: "similar"; surah?: number }
  /** [from]: where it was started, and leads back to; [over]: its result is shown. */
  | { at: "test"; setup: Setup; from?: Screen; over?: boolean }
  | { at: "result"; test: Test }
  | { at: "weak" }
  | { at: "place" };

function parent(screen: Screen, started: boolean): Screen | undefined {
  switch (screen.at) {
    case "home":
      return undefined;
    case "start":
      return started ? { at: "plan" } : undefined;
    case "known":
      return screen.path ? { at: "start" } : { at: "plan" };
    case "time":
      return screen.path === "begin" ? { at: "start" } : { at: "known", path: screen.path };
    case "goal":
      return screen.from ?? { at: "plan" };
    case "restart":
      return { at: "plan" };
    case "similar":
      return screen.surah ? { at: "similar" } : { at: "home" };
    case "test":
      return screen.from ?? { at: "home" };
    default:
      return { at: "home" };
  }
}

/** The pages the plan of before the record had reached by the calendar. The reader may not have kept up with it. */
function planned(
  plan: ReturnType<typeof usePracticeSettings>["plan"],
  today: number,
): [number, number] | undefined {
  if (!plan) return undefined;
  const last = Math.min(604, plan.start + plan.fresh * (today - plan.since) - 1);
  return last < plan.start ? undefined : [plan.start, last];
}

/**
 * «حفظي»: today's portion, what is known and the tests, in one sheet over the reader. Until the reader has said where
 * they stand it asks that instead. It shows the view shared/core works out of the record and sends commands (store.ts);
 * the portion itself is recited on the mushaf (session.tsx).
 */
export function Hifz({
  catalog,
  onClose,
  onRead,
  onPortion,
  onRecite,
  first,
  onBack,
  onReminders,
}: {
  catalog: Catalog;
  onClose: () => void;
  /** Opens a page to read, its words showing. */
  onRead: GoTo;
  onPortion: (steps: Step[], done: number) => void;
  /** Recites a page of the map with the microphone. */
  onRecite: (page: number) => void;
  /** The section it opens on. */
  first?: Tab;
  /**
   * Opened from its row in Settings, on the settings of the plan: the way back there. With a [first] section it is
   * «حفظي» itself from the start, and this leads out of it at any time.
   */
  onBack?: () => void;
  onReminders: () => void;
}) {
  const hifz = useHifz();
  const { record, view, today, send } = hifz;
  /** The end of the sheet's head, which a test fills. */
  const [head, setHead] = useState<HTMLDivElement | null>(null);
  const words = useWords(catalog);
  const { t, n } = words;
  const back = useTranslations("Navigation")("back");
  const reminders = useTranslations("Reminders");
  const settings = usePracticeSettings();
  const due = dueAyahs(settings);
  const [tab, setTab] = useState<Tab>(
    // A map of nothing is no place to begin.
    first === "progress" && hifz.book.nothingMemorized ? "today" : (first ?? "today"),
  );
  const [screen, go] = useState<Screen>({
    at: !view.started ? "start" : onBack && !first ? "plan" : "home",
  });
  // Until «حفظي» itself was shown, a plan begun from Settings for one: from then on it is the hub as always.
  const [editing, setEditing] = useState(onBack !== undefined && !first);
  const [draft, setDraft] = useState<Draft>(new Map());
  const [plan, setPlan] = useState<Plan>(record.plan);
  const [range, setRange] = useState<MemorizationPassage>();
  const [compared, setCompared] = useState<{
    page: ReaderPage;
    key: number;
    first?: number[];
    against?: number;
  }>();
  // Each section and each screen begins at its top, in the one body they share.
  const body = useRef<HTMLDivElement>(null);
  const place = `${screen.at}-${tab}-${screen.at === "similar" ? screen.surah : screen.at === "test" ? screen.over : ""}`;
  // biome-ignore lint/correctness/useExhaustiveDependencies: the place is what changed, not what is read.
  useEffect(() => {
    body.current?.scrollTo(0, 0);
  }, [place]);
  const previous = planned(settings.plan, today);
  const home = () => {
    setEditing(false);
    go({ at: "home" });
  };
  const up = parent(screen, view.started);
  const leave =
    up && !(editing && screen.at === "plan") ? () => go(up) : editing || first ? onBack : undefined;
  const pages = pagesIn(draft);

  function choose(path: Path) {
    setPlan(JSON.parse(hifz.book.startingPlan(path)));
    // What was recited before there was a record is known already; a hafiz knows the rest too.
    const had = draftOf(record);
    setDraft(path === "maintain" ? new Map([...everything(), ...had]) : had);
    go(path === "begin" ? { at: "time", path } : { at: "known", path });
  }
  function begin(path: Path) {
    // A beginner said nothing of what they know, so nothing of it is taken away.
    const had = draftOf(record);
    const chosen = path === "begin" ? had : draft;
    const { gone, known } = changes(had, chosen);
    send({ type: "forget", units: gone }, { type: "begin", plan, known });
    const unsure = [...chosen.values()].some(({ strength }) => strength === "untested");
    if ((path === "continue" || path === "restore") && unsure) offerPlacement();
    setTab("today");
    home();
  }
  const openKnown = () => {
    setDraft(draftOf(record));
    go({ at: "known" });
  };
  const recite = (run?: Run) =>
    onPortion(
      stepsOf(view.today.runs, (unit) => allUnits()[unit]?.page ?? 1, run),
      view.today.done,
    );
  const compare = (number: number, key: number, first?: number[], against?: number) =>
    void loadPage(number).then(
      (page) => setCompared({ page, key, first, against }),
      () => onRead(number, key),
    );
  /** «المتشابهات» and nothing else, back to where it was asked for. */
  const testSimilar = (request: Request, from?: Screen) =>
    go({
      at: "test",
      setup: { kind: "practice", title: t("kind.similar"), request },
      from,
    });

  // The first screen has its question as large as a title.
  const title =
    screen.at === "home" || screen.at === "start"
      ? t("title")
      : screen.at === "weak"
        ? t("test.weak")
        : screen.at === "juz"
          ? t("juz", { number: formatNumber(screen.juz) })
          : screen.at === "build"
            ? t(screen.test ? "screen.edit" : screen.exam ? "test.exam" : "screen.build")
            : screen.at === "test"
              ? screen.over
                ? t("screen.result")
                : screen.setup.title
              : screen.at === "similar" && screen.surah
                ? words.surah(screen.surah)
                : t(`screen.${screen.at}`);

  return (
    <>
      <Sheet
        title={title}
        size="full"
        bodyRef={body}
        onClose={onClose}
        back={leave && { label: back, onBack: leave }}
        actions={
          screen.at === "test" || screen.at === "place" ? (
            <div ref={setHead} className="hifz-head" />
          ) : (
            screen.at === "home" && (
              <button
                type="button"
                className="icon-btn"
                aria-label={t("screen.plan")}
                onClick={() => go({ at: "plan" })}
              >
                <SlidersHorizontal aria-hidden />
              </button>
            )
          )
        }
      >
        <div className="hifz @container" data-screen={screen.at}>
          {screen.at === "home" && (
            <>
              <Segmented
                label={t("title")}
                className="plan-tabs"
                value={tab}
                choices={tabs.map((value) => ({ value, label: t(`tab.${value}`) }))}
                onChange={setTab}
              />
              {tab === "today" ? (
                <Today
                  catalog={catalog}
                  hifz={hifz}
                  begin={recite}
                  add={openKnown}
                  place={() => go({ at: "place" })}
                  testJuz={(juz) => go({ at: "test", setup: juzTest(juz, words) })}
                  testPairs={(pairs) => testSimilar(pairsRequest(pairs))}
                  open={onRead}
                  openGoal={() => go({ at: "goal", from: screen })}
                />
              ) : tab === "progress" ? (
                <Progress
                  catalog={catalog}
                  hifz={hifz}
                  openJuz={(juz) => go({ at: "juz", juz })}
                  open={onRead}
                  compare={compare}
                />
              ) : (
                <Tests
                  catalog={catalog}
                  hifz={hifz}
                  weak={due.size}
                  start={(setup) => go({ at: "test", setup })}
                  build={(exam = false) => go({ at: "build", exam })}
                  edit={(test) => go({ at: "build", exam: !!test.marking, test })}
                  review={() => go({ at: "weak" })}
                  add={openKnown}
                  similar={hifz.book.nothingMemorized ? undefined : () => go({ at: "similar" })}
                  show={(test) => go({ at: "result", test })}
                />
              )}
            </>
          )}
          {screen.at === "start" && <Start choose={choose} />}
          {screen.at === "known" && (
            <>
              <KnownPicker
                catalog={catalog}
                draft={draft}
                onChange={setDraft}
                previous={previous}
              />
              <div className="plan-foot">
                <button
                  type="button"
                  className="primary-btn hifz-main flex-1"
                  disabled={!!screen.path && !draft.size}
                  onClick={() => {
                    if (screen.path) return go({ at: "time", path: screen.path });
                    const { gone, known } = changes(draftOf(record), draft);
                    send({ type: "forget", units: gone }, { type: "know", known });
                    if (editing) go({ at: "plan" });
                    else home();
                  }}
                >
                  {/* No dot before a number: it would read as an Arabic zero. */}
                  {screen.path ? t("nextStep") : t("save")}
                  {pages > 0 && ` (${t("pages", n(pages))})`}
                </button>
              </div>
            </>
          )}
          {screen.at === "time" && (
            <div className="hifz-form">
              <PlanFields catalog={catalog} plan={plan} onChange={setPlan} />
              <div className="plan-foot">
                <button
                  type="button"
                  className="primary-btn hifz-main flex-1"
                  onClick={() => begin(screen.path)}
                >
                  {t("startPlan")}
                </button>
              </div>
            </div>
          )}
          {screen.at === "plan" && (
            <div className="hifz-form">
              <Rows>
                <Row
                  title={t("whatIKnow")}
                  detail={record.plan.quiet ? undefined : t("pages", n(view.totals.known))}
                  end={<Lead />}
                  onClick={openKnown}
                />
                <Row
                  title={t("goal")}
                  detail={
                    record.plan.target
                      ? words.targetName(record.plan.target.scope)
                      : record.plan.goal
                        ? `${t(`goalKind.${record.plan.goal.kind}`)}، ${words.day(record.plan.goal.day, today)}`
                        : t("goalNone")
                  }
                  end={<Lead />}
                  onClick={() => go({ at: "goal" })}
                />
              </Rows>
              <PlanFields
                catalog={catalog}
                plan={record.plan}
                onChange={(plan) => send({ type: "plan", plan })}
              />
              <Rows>
                {(["paused", "quiet"] as const).map((name) => (
                  <label key={name} className="hifz-row cursor-pointer">
                    <span className="min-w-0 flex-1">
                      <span className="block font-medium">{t(`option.${name}`)}</span>
                      <span className="block text-sm text-muted-foreground">
                        {t(`optionHint.${name}`)}
                      </span>
                    </span>
                    <ReaderSwitch
                      checked={record.plan[name]}
                      onChange={(on) =>
                        send({ type: "plan", plan: { ...record.plan, [name]: on } })
                      }
                    />
                  </label>
                ))}
                {remindersOffered && (
                  <Row
                    title={reminders("portion")}
                    detail={reminders("portionHint")}
                    end={<Lead />}
                    onClick={onReminders}
                  />
                )}
              </Rows>
              <button
                type="button"
                className="pill hifz-main w-full text-destructive"
                onClick={() => go({ at: "restart" })}
              >
                {t("screen.restart")}
              </button>
            </div>
          )}
          {screen.at === "goal" && (
            <GoalForm words={words} hifz={hifz} done={() => go(screen.from ?? { at: "plan" })} />
          )}
          {screen.at === "restart" && (
            <div className="hifz-form">
              <p>{t("restartHint")}</p>
              <button
                type="button"
                className="primary-btn hifz-main w-full"
                onClick={() => go({ at: "start" })}
              >
                {t("restartConfirm")}
              </button>
            </div>
          )}
          {screen.at === "juz" && (
            <JuzPages
              catalog={catalog}
              hifz={hifz}
              juz={screen.juz}
              open={onRead}
              recite={onRecite}
            />
          )}
          {screen.at === "similar" && (
            <div className="hifz-form flex-1">
              <MySimilar
                catalog={catalog}
                hifz={hifz}
                surah={screen.surah}
                openSurah={(surah) => go({ at: "similar", surah })}
                compare={(key, others, at) =>
                  compare(pageOfAyah(key), key, [key, ...others], at ? others[0] : undefined)
                }
                test={(request) => testSimilar(request, screen)}
              />
            </div>
          )}
          {screen.at === "build" && (
            <Builder
              catalog={catalog}
              hifz={hifz}
              exam={screen.exam}
              test={screen.test}
              start={(setup) => go({ at: "test", setup })}
              close={home}
            />
          )}
          {(screen.at === "test" || screen.at === "place" || screen.at === "weak") && (
            <div className={`hifz-form flex-1 ${screen.at === "weak" ? "" : "hifz-wide"}`}>
              <WithAyahs
                similar={screen.at === "test" && screen.setup.request.kinds.includes("similar")}
              >
                {(rows, table) =>
                  screen.at === "test" ? (
                    <TestRun
                      catalog={catalog}
                      rows={rows}
                      table={table}
                      setup={screen.setup}
                      hifz={hifz}
                      head={head}
                      ended={(over) => go({ ...screen, over })}
                      open={onRead}
                      close={() => go(up ?? { at: "home" })}
                    />
                  ) : screen.at === "place" ? (
                    <Placement catalog={catalog} rows={rows} hifz={hifz} head={head} close={home} />
                  ) : (
                    <WeakSpots
                      catalog={catalog}
                      rows={rows}
                      due={due}
                      recite={setRange}
                      close={home}
                    />
                  )
                }
              </WithAyahs>
            </div>
          )}
          {screen.at === "result" && (
            <div className="hifz-form hifz-wide">
              <Result
                catalog={catalog}
                test={screen.test}
                before={hifz.testBefore(screen.test)}
                quiet={record.plan.quiet}
                open={onRead}
              />
            </div>
          )}
        </div>
      </Sheet>
      {range && (
        <WithAyahs>
          {(rows) => (
            <Guided rows={rows} range={range} catalog={catalog} close={() => setRange(undefined)} />
          )}
        </WithAyahs>
      )}
      {compared && (
        <SimilarSheet
          catalog={catalog}
          page={compared.page}
          start={compared.key}
          first={compared.first}
          against={compared.against}
          alone={screen.at === "similar"}
          onClose={() => setCompared(undefined)}
        />
      )}
    </>
  );
}
