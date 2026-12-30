import { Plus, Sparkles } from "lucide-react";
import { useState } from "react";
import { wirdLateOf } from "@/lib/quran";
import { Lead, Lines } from "../hifz/parts";
import { Adjust } from "../plan-preview";
import { Segmented } from "../segmented";
import { recall, remember } from "../settings";
import { Act, DayList, type HifzToday, Row, rowOf, squareLabel, useHifzToday } from "./day";
import type { Board, Late, Later, Square, Way, Which } from "./model";
import { isPending, keyOf } from "./parts";
import { Prayers, stopsOf } from "./prayers";
import { Ring } from "./ring";
import { agendaOf, type Wird } from "./store";
import { type WirdWords, weekdayOf } from "./words";

/** The way to another wird, at the end of a list of those there are. */
export function AddWird({ words, open }: { words: WirdWords; open: () => void }) {
  return (
    <button type="button" className="wird-row" onClick={open}>
      <span className="wird-tile">
        <Plus aria-hidden />
      </span>
      <Lines title={words.t("add")} />
      <Lead />
    </button>
  );
}

/** The week from Saturday, each day with how much of all its wirds was read; one is looked at. */
function Strip({
  days,
  today,
  day,
  words,
  pick,
}: {
  days: Square[];
  today: number;
  day: number;
  words: WirdWords;
  pick: (day: number) => void;
}) {
  return (
    <ol className="wird-strip" aria-label={words.t("weekDays")}>
      {days.map((square) => {
        const { asked, share } = square.whole;
        const now = square.day === today;
        const number = <span>{words.dayNumber(square.day)}</span>;
        return (
          <li key={square.day}>
            <button
              type="button"
              className="wird-strip-day"
              aria-pressed={square.day === day}
              aria-current={now ? "date" : undefined}
              aria-label={squareLabel(square, today, words)}
              onClick={() => pick(square.day)}
            >
              <span>{now ? words.t("tab.today") : words.initial(weekdayOf(square.day))}</span>
              {/* An open wird asks for nothing, so its day has a ring only once it is filled. */}
              {asked || share ? (
                <Ring share={share} size={34} stroke={3.5}>
                  {number}
                </Ring>
              ) : (
                <span className="wird-strip-free">{number}</span>
              )}
            </button>
          </li>
        );
      })}
    </ol>
  );
}

/** The wirds that today does not ask for: when each comes, and the way to its day or to all about it. */
function Others({
  later,
  starts,
  today,
  week,
  words,
  pick,
  open,
}: {
  later: Later[];
  /** The first day of a khatma that waits for it. */
  starts: number | null;
  today: number;
  week: Square[];
  words: WirdWords;
  pick: (day: number) => void;
  open: (which: Which) => void;
}) {
  const { t, n } = words;
  if (!later.length) return null;
  return (
    <section>
      <h4 className="mb-1.5 px-1 text-sm font-medium text-muted-foreground">{t("otherDays")}</h4>
      <ul className="flex flex-col gap-2">
        {later.map((one) => (
          <li key={keyOf(one)}>
            <button
              type="button"
              className="wird-row wird-item later"
              onClick={() => (week.some(({ day }) => day === one.day) ? pick(one.day) : open(one))}
            >
              <Lines
                title={words.name(one)}
                detail={
                  // One that has not begun says when it does.
                  one.kind === "khatma" && starts !== null
                    ? t("khatmaStarts", { day: words.day(starts, today) })
                    : words.often(one.weekdays)
                }
              />
              <span className="wird-said">{t("inDays", n(one.day - today))}</span>
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}

const layoutKey = "wird-layout";
type Layout = "list" | "prayers";

export function Today({
  wird,
  beside,
  words,
  day: chosen,
  pick,
  open,
  goOn,
  addWird,
  byHand,
  openHifz,
  again,
}: {
  wird: Wird;
  /** The window has room for two columns: what is not of the day itself goes under the week. */
  beside: boolean;
  words: WirdWords;
  /** The day looked at. */
  day: number;
  pick: (day: number) => void;
  /** To all about one of them. */
  open: (which: Which) => void;
  /** To the page or the tafsir it goes on from. */
  goOn: (which: Which) => void;
  /** To the wirds there are to begin. */
  addWird: () => void;
  byHand: () => void;
  openHifz: () => void;
  /** Another khatma after a finished one. */
  again: () => void;
}) {
  const { t, n } = words;
  const { book, on, khatma, today, send } = wird;
  const [layout, setLayout] = useState<Layout>(() =>
    recall(layoutKey) === "prayers" ? "prayers" : "list",
  );
  const hifz = useHifzToday(words);
  const week = (JSON.parse(book.board("week", 0, today)) as Board).days;
  // Left on a day of a week that has ended since.
  const day = week.some((square) => square.day === chosen) ? chosen : today;
  const now = day === today;
  const agenda = agendaOf(book, day, today);
  const stops = now ? stopsOf(wird) : [];
  const late = JSON.parse(wirdLateOf(book, today) ?? "null") as Late | null;
  const adopt =
    ({ command }: Way) =>
    () =>
      send({ ...command, type: "plan" });
  const finished = khatma?.finished != null && !on.stands.some((s) => s.kind === "khatma");
  const asked = agenda.whole.asked + (hifz && (hifz.due || hifz.done) ? 1 : 0);
  const left = agenda.items.filter(({ stand }) => isPending(stand)).length + (hifz?.due ? 1 : 0);
  const heading = !now
    ? words.dayName(day, today)
    : on.paused
      ? t("paused")
      : !asked
        ? t("nothingToday")
        : left
          ? t("left", n(left))
          : t(asked === 1 ? "doneToday" : "allDone");
  const rest = now && (
    <>
      <Others
        later={agenda.later}
        starts={khatma && khatma.from > today ? khatma.from : null}
        today={today}
        week={week}
        words={words}
        pick={pick}
        open={open}
      />
      <div className="wird-more">
        {!on.paused && (
          <button type="button" className="pill tonal flex-1" onClick={addWird}>
            <Plus aria-hidden className="size-5" />
            {t("add")}
          </button>
        )}
        <button type="button" className="pill tonal flex-1" onClick={byHand}>
          {t("byHand")}
        </button>
      </div>
    </>
  );
  const back = (
    <button type="button" className="pill tonal wird-main w-full" onClick={() => pick(today)}>
      {t("backToday")}
    </button>
  );
  return (
    <div className="wird-split">
      <div className="wird-halves">
        <div className="wird-half">
          <Strip days={week} today={today} day={day} words={words} pick={pick} />
          <div className="wird-title">
            <div aria-live="polite">
              <h3>{heading}</h3>
              {now && on.paused && (
                <p>
                  {on.until === null
                    ? t("pausedOpen")
                    : t("pausedUntil", { day: words.day(on.until, today) })}
                </p>
              )}
              {!now && <p>{words.dayLine(agenda, today)}</p>}
            </div>
            {now && on.paused ? (
              <button
                type="button"
                className="primary-btn px-6"
                onClick={() => send({ type: "resume" })}
              >
                {t("resume")}
              </button>
            ) : (
              stops.length > 0 && (
                <Segmented
                  label={t("layout")}
                  className="plan-tabs"
                  value={layout}
                  choices={(["list", "prayers"] as const).map((value) => ({
                    value,
                    label: t(`layoutOf.${value}`),
                  }))}
                  onChange={(value) => {
                    remember(layoutKey, value);
                    setLayout(value);
                  }}
                />
              )
            )}
          </div>
          {now && late && (
            <section className="wird-card space-y-3">
              <h4 className="font-semibold">{t("lateTitle")}</h4>
              <p className="text-sm text-muted-foreground">
                {t("lateBy", {
                  amount: words.amountAfter(late.rate, true),
                  day: words.date(late.move.end, today),
                  days: t("lateDays", n(late.move.end - late.end)),
                })}
              </p>
              <Adjust
                title={t("adjustKhatma")}
                note={t("keepsReading")}
                today={today}
                rate={late.rate}
                end={late.end}
                amount={(value) => words.amountAfter(value, true)}
                raise={late.raise && { to: late.raise.rate, adopt: adopt(late.raise) }}
                move={{ to: late.move.end, rate: late.move.rate, adopt: adopt(late.move) }}
              />
            </section>
          )}
          {now && finished && (
            <section className="wird-card flex flex-wrap items-center gap-3">
              <Sparkles className="size-6 shrink-0 text-primary" aria-hidden />
              <p className="min-w-0 flex-1 font-semibold">
                {t(khatma.first === 1 && khatma.last === 604 ? "khatmaDone" : "khatmaPartDone")}
              </p>
              <button type="button" className="pill tonal" onClick={again}>
                {t("khatmaAgain")}
              </button>
            </section>
          )}
          {beside && (rest || back)}
        </div>
        <div className="wird-half">
          {!now ? (
            <>
              <DayList wird={wird} agenda={agenda} words={words} open={open} />
              {!beside && back}
            </>
          ) : layout === "prayers" && stops.length > 0 ? (
            <>
              <Prayers stops={stops} hifz={hifz} words={words} goOn={goOn} openHifz={openHifz} />
              {/* Without an amount there are no parts to lay out: those are for any hour. */}
              <List
                agenda={{
                  ...agenda,
                  items: agenda.items.filter(({ stand }) => stand.state === "open"),
                }}
                hifz={null}
                words={words}
                open={open}
                goOn={goOn}
                openHifz={openHifz}
              />
            </>
          ) : (
            <List
              agenda={agenda}
              hifz={hifz}
              words={words}
              open={open}
              goOn={goOn}
              openHifz={openHifz}
            />
          )}
          {!beside && rest}
        </div>
      </div>
    </div>
  );
}

/** «قائمة»: the wirds of today one under the other, all alike, what is left first. */
function List({
  agenda: { items },
  hifz,
  words,
  open,
  goOn,
  openHifz,
}: {
  agenda: ReturnType<typeof agendaOf>;
  hifz: HifzToday;
  words: WirdWords;
  open: (which: Which) => void;
  goOn: (which: Which) => void;
  openHifz: () => void;
}) {
  const { t } = words;
  const pending = items.filter(({ stand }) => isPending(stand));
  const [lead] = pending;
  const others = items.filter(({ stand }) => !isPending(stand));
  const row = (item: (typeof items)[number]) => {
    const { stand } = item;
    const { name, begun, ...said } = rowOf(item, words);
    return (
      <Row key={keyOf(stand)} {...said} name={name} begun={begun} open={() => open(stand)}>
        {stand.state === "paused" ? (
          <span className="wird-said">{t("state.paused")}</span>
        ) : (
          <Act
            name={name}
            done={stand.state === "done"}
            begun={begun !== undefined}
            main={item === lead}
            words={words}
            act={() => goOn(stand)}
          />
        )}
      </Row>
    );
  };
  const recited = hifz && (
    <Row
      icon="hifz"
      name={hifz.name}
      what={hifz.what}
      share={hifz.share}
      begun={hifz.begun}
      open={openHifz}
    >
      {hifz.paused ? (
        <span className="wird-said">{t("state.paused")}</span>
      ) : hifz.due || hifz.done ? (
        <Act
          name={hifz.name}
          done={hifz.done}
          begun={hifz.begun !== undefined}
          start
          main={!lead}
          words={words}
          act={openHifz}
        />
      ) : (
        <Lead />
      )}
    </Row>
  );
  if (!items.length && !recited) return null;
  return (
    <ul className="wird-list">
      {pending.map(row)}
      {hifz?.due && recited}
      {others.map(row)}
      {!hifz?.due && recited}
    </ul>
  );
}
