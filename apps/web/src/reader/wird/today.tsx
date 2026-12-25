import { BookMarked, BookOpen, FileText, Plus, Sparkles, Star } from "lucide-react";
import { formatNumber } from "@/lib/format";
import { useHifz } from "../hifz/store";
import type { Kind, Progress, Stand } from "./model";
import { DayMark, Lead, shareOf } from "./parts";
import { Ring } from "./ring";
import type { Wird } from "./store";
import type { WirdWords } from "./words";

const icons = { khatma: BookMarked, reading: BookOpen, tafsir: FileText } as const;

/** What a stand says under its name: «قرأت ١٠ من ٢٠ صفحة», done, a day of rest, or what an open one counted. */
function detail(stand: Stand, words: WirdWords) {
  const { t, amountAfter } = words;
  if (stand.state === "done") return t("done");
  if (stand.state === "rest") return t("rest");
  if (stand.state === "paused") return t("paused");
  if (stand.state === "open")
    return `${t(stand.pages ? "openPages" : "openMinutes")}: ${formatNumber(stand.value)}`;
  return t("pagesRead", {
    pages: t("progressOf", {
      value: formatNumber(stand.value),
      target: amountAfter(stand.target, stand.pages),
    }),
  });
}

/** The large ring of the main wird, with what it counts in the middle. */
function Hero({ stand, words }: { stand: Stand; words: WirdWords }) {
  const { t, amountAfter } = words;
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
      <span className="text-sm font-semibold text-primary">{t(`kind.${stand.kind}`)}</span>
      <span className="text-6xl leading-none font-bold tabular-nums">
        {formatNumber(stand.value)}
      </span>
      <span className="text-sm text-muted-foreground">{under}</span>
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
        ? t("hifzLeft", { amount: amount(minutes, false) })
        : t("hifzOpen");
  return (
    <button type="button" className="wird-row" onClick={open}>
      <Ring share={finished ? 1 : total ? done / total : 0} size={48} stroke={4}>
        <Star aria-hidden className="size-5" />
      </Ring>
      <span className="min-w-0 flex-1">
        <span className="block font-semibold">{t("kind.hifz")}</span>
        <span className="block text-sm text-muted-foreground">{state}</span>
      </span>
      <Lead />
    </button>
  );
}

export function Today({
  wird: { on, khatma, today, send },
  week,
  words,
  add,
  openHifz,
  readOn,
  byHand,
}: {
  wird: Wird;
  /** The main wird over this week. */
  week: Progress | null;
  words: WirdWords;
  /** Adds by hand to [kind]. */
  add: (kind: Kind) => void;
  openHifz: () => void;
  /** «تابع القراءة»: to the page the khatma goes on from while it is the main wird, else to where the reader is. */
  readOn: (page?: number, tafsir?: boolean) => void;
  byHand: () => void;
}) {
  const { t } = words;
  const [main, ...others] = on.stands;
  const waiting = khatma && khatma.finished === null && khatma.from > today;
  const finished = khatma?.finished != null && !on.stands.some((s) => s.kind === "khatma");
  const goOn = main?.kind === "khatma" && khatma?.finished === null ? khatma.next : undefined;
  return (
    <>
      <div className="grid items-start gap-3 @3xl:grid-cols-2 @3xl:gap-4">
        <section className="wird-hero">
          {on.paused ? (
            <div className="py-6 text-center">
              <h3 className="text-2xl font-bold">{t("paused")}</h3>
              <p className="mt-1 text-muted-foreground">
                {on.until === null
                  ? t("pausedOpen")
                  : t("pausedUntil", { day: words.day(on.until) })}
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
            <Hero stand={main} words={words} />
          ) : waiting ? (
            <div className="py-6 text-center">
              <h3 className="text-2xl font-bold">{t("kind.khatma")}</h3>
              <p className="mt-1 text-muted-foreground">
                {t("khatmaStarts", { day: words.day(khatma.from) })}
              </p>
            </div>
          ) : null}
          {week && !on.paused && (
            <ol className="wird-week">
              {week.bars.map((bar) => (
                <DayMark key={bar.day} bar={bar} today={today} words={words} />
              ))}
            </ol>
          )}
        </section>
        <div className="flex flex-col gap-2">
          {finished && (
            <section className="wird-card flex items-center gap-3">
              <Sparkles className="size-6 shrink-0 text-primary" aria-hidden />
              <p className="min-w-0 flex-1 font-semibold">{t("khatmaDone")}</p>
              <button
                type="button"
                className="pill tonal"
                onClick={() =>
                  send({ type: "khatma", plan: { end: today + 29 }, from: today, at: 1 })
                }
              >
                {t("khatmaAgain")}
              </button>
            </section>
          )}
          {others.map((stand) => {
            const Icon = icons[stand.kind];
            const name = t(`kind.${stand.kind}`);
            return (
              <div key={stand.kind} className="wird-row">
                <Ring share={shareOf(stand)} size={48} stroke={4}>
                  <Icon aria-hidden className="size-5" />
                </Ring>
                <span className="min-w-0 flex-1">
                  <span className="block font-semibold">{name}</span>
                  <span className="block text-sm text-muted-foreground">
                    {detail(stand, words)}
                  </span>
                </span>
                {!on.paused && (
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
        </div>
      </div>
      <div className="wird-foot">
        <button
          type="button"
          className="primary-btn wird-main flex-1"
          onClick={() => readOn(goOn, main?.kind === "tafsir")}
        >
          <BookOpen aria-hidden className="size-5" />
          {t("continue")}
        </button>
        <button type="button" className="pill tonal wird-main flex-1" onClick={byHand}>
          <Plus aria-hidden className="size-5" />
          {t(main?.kind === "tafsir" ? "handAdd" : "byHand")}
        </button>
      </div>
    </>
  );
}
