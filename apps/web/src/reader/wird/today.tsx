import { BookOpen, Check, Plus, Sparkles, Star, Undo2 } from "lucide-react";
import { formatNumber } from "@/lib/format";
import { wirdLateOf, wirdPrayerPages, wirdSurahPage } from "@/lib/quran";
import { Lead, Lines } from "../hifz/parts";
import { useHifz } from "../hifz/store";
import { Adjust } from "../plan-preview";
import type { Kind, Late, Progress, Stand, Way } from "./model";
import { DayMark, Halves, icons, keyOf, shareOf } from "./parts";
import { Ring } from "./ring";
import type { Wird } from "./store";
import type { WirdWords } from "./words";

/** Whether [number] is among [runs], as the record writes a set: «1-20,45». */
const among = (runs: string, number: number) =>
  runs.split(",").some((run) => {
    const [from = 0, to = from] = run.split("-").map(Number);
    return number >= from && number <= to;
  });

/**
 * What a stand says under its name: «قرأت ١٠ من ٢٠ صفحة», that it is not begun, done, a day of rest, or what an open
 * one counted.
 */
function detail(stand: Stand, words: WirdWords) {
  const { t, amount } = words;
  if (stand.state === "done") return t("done");
  if (stand.state === "rest") return t("rest");
  if (stand.state === "paused") return t("paused");
  if (!stand.value) return words.notBegun(stand.target > 0 && amount(stand.target, stand.pages));
  if (stand.state === "open")
    return `${t(stand.pages ? "openPages" : "openMinutes")}: ${formatNumber(stand.value)}`;
  return t("pagesRead", { pages: words.progress(stand) });
}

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

/** The large ring of the main wird, with what it counts in the middle. */
function Hero({ stand, words }: { stand: Stand; words: WirdWords }) {
  const { t, amount, amountAfter } = words;
  // In place of a zero (words.ts).
  const none = stand.value === 0;
  const settled = stand.state === "done" || stand.state === "rest";
  const under =
    stand.state === "done"
      ? t("done")
      : stand.state === "rest"
        ? t("rest")
        : stand.state === "open"
          ? t(stand.pages ? "openPages" : "openMinutes")
          : t("of", { amount: amountAfter(stand.target, stand.pages) });
  return (
    <Ring share={shareOf(stand)} size={208} stroke={9} wavy className="wird-hero-ring">
      <span className="text-sm font-semibold text-primary">{words.name(stand)}</span>
      {none ? (
        <>
          <span className="text-2xl font-bold">{settled ? under : t("notBegun")}</span>
          {!settled && (
            <span className="text-sm text-muted-foreground">
              {stand.state === "open" ? t("offer.open") : amount(stand.target, stand.pages)}
            </span>
          )}
        </>
      ) : (
        <>
          <span className="text-6xl leading-none font-bold tabular-nums">
            {formatNumber(stand.value)}
          </span>
          <span className="text-sm text-muted-foreground">{under}</span>
        </>
      )}
    </Ring>
  );
}

/** «حفظي» among the wirds, with its own state: its portion is recited there. */
function HifzRow({ words, open }: { words: WirdWords; open: () => void }) {
  const { view } = useHifz();
  const { t, amount } = words;
  if (!view.started) return null;
  const { paused, done, total, minutes, runs } = view.today;
  const finished = total > 0 && runs.every((run) => run.done);
  const state = paused
    ? t("paused")
    : finished
      ? t("hifzDone")
      : minutes > 0
        ? done
          ? t("hifzLeft", { amount: amount(minutes, false) })
          : words.notBegun(amount(minutes, false))
        : t("hifzOpen");
  return (
    <button type="button" className="wird-row" onClick={open}>
      <Ring share={finished ? 1 : total ? done / total : 0} size={48} stroke={4}>
        <Star aria-hidden className="size-5" />
      </Ring>
      <Lines title={t("kind.hifz")} detail={state} />
      <Lead />
    </button>
  );
}

/** Marks a surah as read elsewhere, and takes that back. One read here needs no mark. */
function useSurahMark({ on, today, send }: Wird, words: WirdWords) {
  const { t } = words;
  return (stand: Stand) => {
    const surah = stand.surah ?? 0;
    const marked = among(on.read.handSurahs, surah);
    return {
      marked,
      read: stand.state === "done" && !marked,
      label: t(marked ? "surahTakeBack" : "surahRead"),
      name: t("surahReadOf", { wird: words.name(stand) }),
      toggle: () => send({ type: "add", day: today, surahs: [marked ? -surah : surah] }),
    };
  };
}

export function Today({
  wird,
  sideways,
  week,
  words,
  add,
  addWird,
  openHifz,
  again,
  readOn,
  byHand,
}: {
  wird: Wird;
  /** A low window: the week goes beside the ring, which then fits the height. */
  sideways: boolean;
  /** The main wird over this week. */
  week: Progress | null;
  words: WirdWords;
  /** Adds by hand to [kind]. */
  add: (kind: Kind) => void;
  /** To the wirds there are to begin. */
  addWird: () => void;
  openHifz: () => void;
  /** Another khatma after a finished one. */
  again: () => void;
  /** «تابع القراءة»: to the page the khatma goes on from while it is the main wird, else to where the reader is. */
  readOn: (page?: number, tafsir?: boolean) => void;
  byHand: () => void;
}) {
  const { t } = words;
  const { book, on, khatma, today, send, next } = wird;
  const late = JSON.parse(wirdLateOf(book, today) ?? "null") as Late | null;
  const adopt =
    ({ command }: Way) =>
    () =>
      send({ ...command, type: "plan" });
  const markOf = useSurahMark(wird, words);
  const [main, ...others] = on.stands;
  const waiting = khatma && khatma.finished === null && khatma.from > today;
  const finished = khatma?.finished != null && !on.stands.some((s) => s.kind === "khatma");
  /** To the page the wird goes on from, for those that have one. */
  const goOn = (stand: Stand | undefined) =>
    readOn(
      stand?.surah
        ? wirdSurahPage(book, stand.surah, today)
        : stand?.kind === "khatma" && khatma?.finished === null
          ? khatma.next
          : undefined,
      stand?.kind === "tafsir",
    );
  // «الكهف» is read at once more often than after each prayer.
  const prayer =
    main?.state === "due" && main.pages && !main.surah ? wirdPrayerPages(main.target) : null;
  const mark = main?.surah ? markOf(main) : null;
  const days = week && !on.paused && (
    <ol className="wird-week">
      {week.bars.map((bar) => (
        <DayMark key={bar.day} bar={bar} today={today} words={words} />
      ))}
    </ol>
  );
  return (
    <Halves
      first={
        <section className="wird-hero">
          {on.paused ? (
            <div className="py-6 text-center">
              <h3 className="text-2xl font-bold">{t("paused")}</h3>
              <p className="mt-1 text-muted-foreground">
                {on.until === null
                  ? t("pausedOpen")
                  : t("pausedUntil", { day: words.day(on.until, today) })}
              </p>
              <button
                type="button"
                className="primary-btn wird-main mt-4 px-8"
                onClick={() => send({ type: "resume" })}
              >
                {t("resume")}
              </button>
            </div>
          ) : main ? (
            <div className="flex flex-col items-center gap-3">
              <Hero stand={main} words={words} />
              {prayer != null && (
                <p className="text-center text-sm text-muted-foreground">
                  {t("perPrayer", { pages: words.amountAfter(prayer, true) })}
                </p>
              )}
            </div>
          ) : waiting ? (
            <div className="py-6 text-center">
              <h3 className="text-2xl font-bold">{t("kind.khatma")}</h3>
              <p className="mt-1 text-muted-foreground">
                {t("khatmaStarts", { day: words.day(khatma.from, today) })}
              </p>
            </div>
          ) : next ? (
            <div className="py-6 text-center">
              <h3 className="text-2xl font-bold">
                {words.name({ kind: "surah", surah: next.surah })}
              </h3>
              <p className="mt-1 text-muted-foreground">
                {t("surahNext", { day: words.day(next.day, today) })}
              </p>
            </div>
          ) : null}
          {!sideways && days}
        </section>
      }
      second={
        <div className="flex flex-col gap-2">
          {sideways && days && <div className="wird-card">{days}</div>}
          {late && (
            <section className="wird-card space-y-3">
              <h3 className="font-semibold">{t("lateTitle")}</h3>
              <p className="text-sm text-muted-foreground">
                {t("lateBy", {
                  amount: words.amountAfter(late.rate, true),
                  day: words.date(late.move.end, today),
                  days: t("lateDays", words.n(late.move.end - late.end)),
                })}
              </p>
              <Adjust
                title={t("adjustKhatma")}
                note={t("keepsReading")}
                today={today}
                rate={late.rate}
                end={late.end}
                amount={(value) => words.amountAfter(value, true)}
                raise={
                  late.raise && {
                    to: late.raise.rate,
                    adopt: adopt(late.raise),
                  }
                }
                move={{ to: late.move.end, rate: late.move.rate, adopt: adopt(late.move) }}
              />
            </section>
          )}
          {finished && (
            <section className="wird-card flex items-center gap-3">
              <Sparkles className="size-6 shrink-0 text-primary" aria-hidden />
              <p className="min-w-0 flex-1 font-semibold">
                {t(khatma.first === 1 && khatma.last === 604 ? "khatmaDone" : "khatmaPartDone")}
              </p>
              <button type="button" className="pill tonal" onClick={again}>
                {t("khatmaAgain")}
              </button>
            </section>
          )}
          {others.map((stand) => {
            const Icon = icons[stand.kind];
            const name = words.name(stand);
            const surah = stand.surah ? markOf(stand) : null;
            return (
              <div key={keyOf(stand)} className="wird-row">
                <button type="button" className="wird-go" onClick={() => goOn(stand)}>
                  <Ring share={shareOf(stand)} size={48} stroke={4}>
                    <Icon aria-hidden className="size-5" />
                  </Ring>
                  <Lines title={name} detail={detail(stand, words)} />
                </button>
                {on.paused ? null : surah ? (
                  <button
                    type="button"
                    className="wird-plus wird-mark"
                    aria-label={surah.name}
                    aria-pressed={surah.marked || surah.read}
                    // Read here, there is no mark to take back.
                    disabled={surah.read}
                    onClick={surah.toggle}
                  >
                    <Check aria-hidden />
                  </button>
                ) : (
                  <button
                    type="button"
                    className="wird-plus"
                    aria-label={t("addTo", { wird: name })}
                    onClick={() => add(stand.kind)}
                  >
                    <Plus aria-hidden />
                  </button>
                )}
              </div>
            );
          })}
          <HifzRow words={words} open={openHifz} />
          {/* In words: a + alone already stands beside each wird, for adding what was read. */}
          {!on.paused && <AddWird words={words} open={addWird} />}
        </div>
      }
      foot={
        <div className="plan-foot">
          <button type="button" className="primary-btn wird-main flex-1" onClick={() => goOn(main)}>
            <BookOpen aria-hidden className="size-5" />
            {t("continue")}
          </button>
          {mark
            ? !mark.read && (
                <button type="button" className="pill tonal wird-main flex-1" onClick={mark.toggle}>
                  {mark.marked ? (
                    <Undo2 aria-hidden className="size-5" />
                  ) : (
                    <Check aria-hidden className="size-5" />
                  )}
                  {mark.label}
                </button>
              )
            : // A surah has no amount to add to.
              (main || !next) && (
                <button type="button" className="pill tonal wird-main flex-1" onClick={byHand}>
                  <Plus aria-hidden className="size-5" />
                  {t(main?.kind === "tafsir" ? "handAdd" : "byHand")}
                </button>
              )}
        </div>
      }
    />
  );
}
