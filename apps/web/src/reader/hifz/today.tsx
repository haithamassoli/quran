import { CircleCheck, Moon, X } from "lucide-react";
import { type ReactNode, useState } from "react";
import { formatNumber } from "@/lib/format";
import { dayDate } from "../plan-days";
import { Adjust } from "../plan-preview";
import { recall, remember } from "../settings";
import { pairKeys } from "../similar/ids";
import type { Catalog } from "../types";
import type { Part, Plan, Run } from "./model";
import { useKeptPairs } from "./pairs";
import { Lead, Ring, Row, Rows, Section } from "./parts";
import type { Hifz } from "./store";
import { useWords } from "./words";

const parts: Part[] = ["night", "recent", "weak", "round", "new"];
const placementKey = "hifz-placement";
/** After setting up, the reader is asked once whether to check what they said. */
export const offerPlacement = () => remember(placementKey, "1");

function Card({
  title,
  children,
  actions,
  onDismiss,
}: {
  title: string;
  children?: ReactNode;
  actions: ReactNode;
  onDismiss?: { label: string; act: () => void };
}) {
  return (
    <section className="hifz-card">
      <div className="flex items-start gap-2">
        <div className="min-w-0 flex-1">
          <h3 className="font-semibold">{title}</h3>
          {children && <p className="text-sm text-muted-foreground">{children}</p>}
        </div>
        {onDismiss && (
          <button
            type="button"
            className="icon-btn -m-2"
            aria-label={onDismiss.label}
            onClick={onDismiss.act}
          >
            <X aria-hidden />
          </button>
        )}
      </div>
      <div className="mt-3 flex flex-wrap gap-2">{actions}</div>
    </section>
  );
}

export function Today({
  catalog,
  hifz: { book, view, record, today, send },
  begin,
  add,
  place,
  testJuz,
  testPairs,
  open,
  openGoal,
}: {
  catalog: Catalog;
  hifz: Hifz;
  /** Recites what is left of the portion, from a run of it. */
  begin: (run?: Run) => void;
  add: () => void;
  place: () => void;
  testJuz: (juz: number) => void;
  /** Asks about similar ayahs the reader mixed. */
  testPairs: (pairs: string[]) => void;
  open: (page: number) => void;
  openGoal: () => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const { plan } = record;
  const halved = book.halvedPlan();
  const { mode, paused, done, total, minutes, runs } = view.today;
  const [placing, setPlacing] = useState(() => recall(placementKey) === "1");
  const kept = useKeptPairs();
  // Beside the portion, never of it, and not on a day the reader asked to be let be or is only coming back.
  const usual = !paused && mode === "normal" && (view.away === null || done > 0);
  const pairs = usual ? book.duePairs(today, kept) : [];
  const left = runs.filter((run) => !run.done);
  const [next] = left;
  const resting = mode === "rest" && !left.length;
  const finished = total > 0 && !left.length;
  const empty = !record.units.length && !total;
  const pill = (label: string, act: () => void) => (
    <button key={label} type="button" className="pill tonal" onClick={act}>
      {label}
    </button>
  );
  const light = () => send({ type: "day", mode: mode === "light" ? "normal" : "light" });

  // One thing at a time beside the portion: what matters most now.
  let card: ReactNode;
  if (!paused && view.away !== null)
    card = (
      <Card
        title={t("welcomeBack")}
        actions={
          <>
            {mode !== "light" && pill(t("light"), light)}
            {pill(t("place"), place)}
          </>
        }
      >
        {t("welcomeBackHint")}
      </Card>
    );
  else if (!paused && view.advice)
    card = (
      <Card
        title={t(`advice.${view.advice.kind}`, {
          needed: formatNumber(view.advice.minutes),
          minutes: formatNumber(plan.minutes),
        })}
        actions={
          <>
            {pill(t("stopNew"), () =>
              send({ type: "plan", plan: { ...plan, newFrom: today + 7 } }),
            )}
            {/* Half of three lines is no lesson: then stopping it is the lighter choice. */}
            {halved &&
              pill(t("halveNew"), () => send({ type: "plan", plan: JSON.parse(halved) as Plan }))}
            {pill(t("goOn"), () =>
              send({ type: "plan", plan: { ...plan, adviceFrom: today + 14 } }),
            )}
          </>
        }
      >
        {t("adviceHint")}
      </Card>
    );
  else if (placing && record.units.length > 0) {
    const dismiss = () => {
      remember(placementKey, "0");
      setPlacing(false);
    };
    card = (
      <Card
        title={t("placeOffer")}
        onDismiss={{ label: t("notNow"), act: dismiss }}
        actions={pill(t("placeStart"), () => {
          dismiss();
          place();
        })}
      >
        {t("placeHint")}
      </Card>
    );
  } else if (view.juzToTest) {
    const juz = view.juzToTest;
    card = (
      <Card
        title={t("juzDone", { juz: formatNumber(juz) })}
        actions={pill(t("testIt"), () => testJuz(juz))}
      />
    );
  }

  const [headline, under] = paused
    ? [t("paused"), t("pausedHint")]
    : empty
      ? [t("nothingYet"), t("nothingYetHint")]
      : finished
        ? [t("finished"), t("finishedHint")]
        : resting
          ? [t("rest"), t("restHint")]
          : next
            ? [
                minutes === 0 ? t("lessonLeft") : t("minutesLeft", n(minutes)),
                t("next", { run: words.run(next) }),
              ]
            : [t("nothingDue"), t("nothingDueHint")];
  const { goal, target } = view;
  const raise = goal?.raise ?? target?.raise;
  const move = target?.move;
  const end = goal?.goal.day ?? target?.target.by;
  const finish =
    target?.end != null ? dayDate(target.end, { day: "numeric", month: "long" }) : null;
  const adjust = end != null && !paused && (raise || move) && (
    <Adjust
      title={t("aimAdjust")}
      note={t("aimKeep")}
      rate={plan.newLines}
      end={end}
      amount={(lines) => t("lines", n(lines))}
      raise={raise && { to: raise.newLines, adopt: () => send({ type: "plan", plan: raise }) }}
      move={
        move?.target?.by != null
          ? { to: move.target.by, adopt: () => send({ type: "plan", plan: move }) }
          : null
      }
    />
  );
  return (
    <>
      <div className="grid items-start gap-4 @3xl:grid-cols-2">
        <div className="space-y-4">
          <section className="hifz-hero flex items-center gap-4">
            {total > 0 && !paused ? (
              <Ring
                done={done}
                total={total}
                hidden={plan.quiet}
                label={
                  plan.quiet
                    ? t("portion")
                    : t("doneOf", { done: formatNumber(done), total: formatNumber(total) })
                }
              />
            ) : null}
            <div className="min-w-0 flex-1">
              <h3 className="text-xl leading-snug font-bold">{headline}</h3>
              <p className="opacity-85">{under}</p>
              {mode === "light" && !finished && !paused && (
                <p className="mt-1 flex items-center gap-1.5 text-sm">
                  <Moon className="size-4" aria-hidden />
                  {t("lightDay")}
                </p>
              )}
            </div>
          </section>
          {card}
          {target && (
            <section className="hifz-card space-y-2">
              <p className="text-sm text-muted-foreground">{t("goal")}</p>
              <h3 className="text-xl font-bold">
                <button
                  type="button"
                  className="flex w-full items-center gap-2 text-start"
                  onClick={openGoal}
                >
                  <span className="min-w-0 flex-1">
                    {t("aimName", { name: words.targetName(target.target.scope) })}
                  </span>
                  <Lead />
                </button>
              </h3>
              <p className="text-muted-foreground">
                {!target.pagesLeft
                  ? t("goalKnown")
                  : !plan.quiet && t("aimLeft", { pages: t("goalLeft", n(target.pagesLeft)) })}{" "}
                {finish !== null &&
                  target.end !== null &&
                  (target.onTime || end == null
                    ? t("aimBy", { day: finish })
                    : plan.quiet
                      ? t("aimSlow")
                      : t("aimLate", {
                          day: finish,
                          days: t("lateDays", n(target.end - end)),
                        }))}
              </p>
              {adjust}
            </section>
          )}
          {goal && (
            <Rows>
              <Row
                title={t(
                  goal.daysLeft > 0
                    ? `goalIn.${goal.goal.kind}`
                    : goal.goal.kind === "taraweeh"
                      ? "nightsRunning"
                      : "goalToday",
                  n(Math.max(0, goal.daysLeft)),
                )}
                // No days are left to spread the pages over once it has come: a pace would only frighten.
                detail={
                  plan.quiet || goal.daysLeft <= 0
                    ? undefined
                    : goal.pagesLeft
                      ? `${t("goalLeft", n(goal.pagesLeft))}${
                          goal.onTime ? "" : ` · ${t("goalPace", n(goal.linesADay))}`
                        }`
                      : t("goalKnown")
                }
                end={<Lead />}
                onClick={openGoal}
              />
              {adjust && <div className="bg-card px-4 py-2">{adjust}</div>}
              {goal.tonight.length > 0 && (
                <Row
                  title={t("tonight")}
                  detail={words.pages(goal.tonight[0] ?? 1, goal.tonight.at(-1))}
                  end={<Lead />}
                  onClick={() => open(goal.tonight[0] ?? 1)}
                />
              )}
            </Rows>
          )}
        </div>
        <div className="space-y-4">
          {parts.map((part) => {
            const own = runs.filter((run) => run.part === part);
            return (
              own.length > 0 && (
                <Section key={part} title={t(`part.${part}`)}>
                  <Rows>
                    {own.map((run) => (
                      <Row
                        key={`${run.firstPage}-${run.surah}-${run.firstAyah}`}
                        title={words.run(run)}
                        detail={run.done ? t("done") : words.reason(run)}
                        end={
                          run.done ? (
                            <CircleCheck className="size-6 shrink-0 text-primary" aria-hidden />
                          ) : (
                            <Lead />
                          )
                        }
                        onClick={run.done || paused ? undefined : () => begin(run)}
                      />
                    ))}
                  </Rows>
                </Section>
              )
            );
          })}
          {pairs[0] && (
            <Section title={t("ifYouLike")}>
              <Rows>
                <Row
                  title={t("settlePairs")}
                  detail={words.pair(...pairKeys(pairs[0]))}
                  end={<Lead />}
                  onClick={() => testPairs(pairs)}
                />
              </Rows>
            </Section>
          )}
        </div>
      </div>
      <div className="plan-foot">
        {paused ? (
          <button
            type="button"
            className="primary-btn hifz-main flex-1"
            onClick={() => send({ type: "plan", plan: { ...plan, paused: false } })}
          >
            {t("resume")}
          </button>
        ) : empty ? (
          <button type="button" className="primary-btn hifz-main flex-1" onClick={add}>
            {t("addKnown")}
          </button>
        ) : left.length ? (
          <>
            <button type="button" className="primary-btn hifz-main flex-1" onClick={() => begin()}>
              {t(done ? "continue" : "begin")}
            </button>
            <button
              type="button"
              className="pill tonal hifz-main"
              aria-pressed={mode === "light"}
              onClick={light}
            >
              {t("light")}
            </button>
          </>
        ) : resting ? (
          <button
            type="button"
            className="pill tonal hifz-main flex-1"
            onClick={() => send({ type: "day", mode: "normal" })}
          >
            {t("reciteAnyway")}
          </button>
        ) : finished && mode === "light" ? (
          // Five minutes are done, and there may be time for the rest after all.
          <button type="button" className="pill tonal hifz-main flex-1" onClick={light}>
            {t("restOfPortion")}
          </button>
        ) : null}
      </div>
    </>
  );
}
