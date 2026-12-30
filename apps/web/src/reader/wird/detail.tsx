import { BookOpen, Check, Plus, SlidersHorizontal, Undo2 } from "lucide-react";
import { wirdPrayerPages } from "@/lib/quran";
import { Lead, Lines } from "../hifz/parts";
import { khatmaSummary } from "./khatma";
import type { Item, Kind, Later, Which } from "./model";
import { Halves, isPending, keyOf, Line, shareOf } from "./parts";
import { KhatmaCard } from "./progress";
import { agendaOf, type Wird } from "./store";
import { daysOf, goalOf, goalSummary, type WirdWords } from "./words";

/** Whether [number] is among [runs], as the record writes a set: «1-20,45». */
const among = (runs: string, number: number) =>
  runs.split(",").some((run) => {
    const [from = 0, to = from] = run.split("-").map(Number);
    return number >= from && number <= to;
  });

/** How a wird stands today: what was read of it, that it is not begun, done, or when it comes. */
function standing(
  { item, later, khatma, today }: Pick<Wird, "khatma" | "today"> & { item?: Item; later?: Later },
  words: WirdWords,
) {
  const { t, amount } = words;
  if (!item) {
    if (!later) return t("nothingToday");
    const day = words.day(later.day, today);
    if (later.kind === "khatma" && khatma && khatma.from > today) return t("khatmaStarts", { day });
    return later.surah ? t("surahNext", { day }) : t("rest");
  }
  const { stand } = item;
  if (stand.state === "done") return t("done");
  if (stand.state === "paused") return t("paused");
  if (!stand.value) return words.notBegun(stand.target > 0 && amount(stand.target, stand.pages));
  return t("pagesRead", {
    pages: stand.target ? words.progress(stand) : words.amountAfter(stand.value, stand.pages),
  });
}

/** Marks a surah as read elsewhere, and takes that back. One read here needs no mark. */
function SurahMark({ item, wird, words }: { item: Item; wird: Wird; words: WirdWords }) {
  const { t } = words;
  const surah = item.stand.surah ?? 0;
  const marked = among(wird.on.read.handSurahs, surah);
  if (item.stand.state === "done" && !marked) return null;
  const Icon = marked ? Undo2 : Check;
  return (
    <button
      type="button"
      className="pill tonal wird-main flex-1"
      onClick={() => wird.send({ type: "add", day: wird.today, surahs: [marked ? -surah : surah] })}
    >
      <Icon aria-hidden className="size-5" />
      {t(marked ? "surahTakeBack" : "surahRead")}
    </button>
  );
}

/** All about one wird: how today stands, its plan, and what is done with it. */
export function Detail({
  which,
  wird,
  words,
  goOn,
  add,
  edit,
}: {
  which: Which;
  wird: Wird;
  words: WirdWords;
  goOn: (which: Which) => void;
  /** Adds by hand to its kind. */
  add: (kind: Kind) => void;
  edit: () => void;
}) {
  const { t } = words;
  const { book, record, khatma, today } = wird;
  const { items, later } = agendaOf(book, today, today);
  const item = items.find(({ stand }) => keyOf(stand) === keyOf(which));
  const waits = later.find((one) => keyOf(one) === keyOf(which));
  // What a surah comes to is known of a day that asks for it.
  const then = waits
    ? agendaOf(book, waits.day, today).items.find(({ stand }) => keyOf(stand) === keyOf(which))
    : undefined;
  const stand = item?.stand;
  const surah = which.kind === "surah";
  const rests = waits && !surah && !(which.kind === "khatma" && khatma && khatma.from > today);
  const asks = item ?? then;
  const done = stand?.state === "done";
  // «الكهف» is read at once more often than after each prayer.
  const prayer =
    stand && isPending(stand) && stand.pages && !surah ? wirdPrayerPages(stand.target) : null;
  const facts = [
    [
      t("fact.amount"),
      surah
        ? asks && words.amount(asks.stand.target, true)
        : which.kind === "khatma"
          ? record.khatma && khatmaSummary(record.khatma, words)
          : goalSummary(record, which, words),
    ],
    [t("fact.days"), words.days(daysOf(goalOf(record, which)))],
    [t("fact.prayer"), prayer != null && words.amount(prayer, true)],
    // The others say above when they come.
    [t("fact.next"), rests && words.day(waits.day, today)],
  ];
  return (
    <Halves
      form
      first={
        <>
          <section className="wird-card">
            <h3 className="text-lg font-semibold">
              {standing({ item, later: waits, khatma, today }, words)}
            </h3>
            {asks && !done && words.where(asks) && (
              <p className="text-muted-foreground">{words.where(asks)}</p>
            )}
            {stand && stand.target > 0 && <Line share={shareOf(stand)} />}
          </section>
          <dl className="wird-card wird-facts">
            {facts.map(
              ([name, value]) =>
                value && (
                  <div key={name as string}>
                    <dt>{name}</dt>
                    <dd>{value}</dd>
                  </div>
                ),
            )}
          </dl>
        </>
      }
      second={
        <>
          {which.kind === "khatma" && khatma && (
            <KhatmaCard {...wird} khatma={khatma} words={words} />
          )}
          <button type="button" className="wird-row wird-item" onClick={edit}>
            <span className="wird-tile">
              <SlidersHorizontal aria-hidden />
            </span>
            <Lines title={t("editOne")} />
            <Lead />
          </button>
        </>
      }
      foot={
        <div className="plan-foot">
          <button
            type="button"
            className="primary-btn wird-main flex-1"
            onClick={() => goOn(which)}
          >
            <BookOpen aria-hidden className="size-5" />
            {t("continue")}
          </button>
          {surah ? (
            item && <SurahMark item={item} wird={wird} words={words} />
          ) : (
            <button
              type="button"
              className="pill tonal wird-main flex-1"
              onClick={() => add(which.kind)}
            >
              <Plus aria-hidden className="size-5" />
              {t(which.kind === "tafsir" ? "handAdd" : "byHand")}
            </button>
          )}
        </div>
      }
    />
  );
}
