import {
  BookMarked,
  Bookmark,
  BookOpen,
  CalendarDays,
  Check,
  Clock,
  Infinity as Endless,
  FileText,
  Moon,
  Mountain,
  Plus,
  Star,
  Sun,
} from "lucide-react";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { nextRamadan, wirdOffers } from "@/lib/quran";
import { Lead, Lines, Rows, Section } from "../hifz/parts";
import { useHifz } from "../hifz/store";
import type { Kind, Offer, Which } from "./model";
import { Halves } from "./parts";
import { outlookOf, type Wird } from "./store";
import type { WirdWords } from "./words";

const groups: Kind[] = ["reading", "khatma", "surah", "tafsir"];
const icons = {
  quarter: Clock,
  pages: BookOpen,
  open: Endless,
  month: CalendarDays,
  prayers: Sun,
  year: BookMarked,
  ramadan: Moon,
  kahf: Mountain,
  mulk: Moon,
  baqarah: Bookmark,
  tafsir: FileText,
} as const;

const Tile = ({ children }: { children: ReactNode }) => (
  <span className="wird-tile">{children}</span>
);

export const offersOf = (book: Wird["book"], today: number) =>
  JSON.parse(wirdOffers(book, today)) as Offer[];

/**
 * The wirds to begin with one choice, in groups. shared/core has them (`WirdTemplate`) and says which the reader has
 * already; one of those opens to be changed, as beginning it again would do nothing.
 */
export function Gallery({
  wird: { book, today },
  words,
  pick,
  edit,
  openHifz,
  custom,
}: {
  wird: Wird;
  words: WirdWords;
  pick: (offer: Offer) => void;
  edit: (which: Which) => void;
  openHifz: () => void;
  custom: () => void;
}) {
  const { t } = words;
  const { view } = useHifz();
  const offers = offersOf(book, today);
  const [first, last] = nextRamadan(today) as [number, number];
  const sections = groups.map((group) => (
    <Section key={group} title={t(`group.${group}`)}>
      <Rows>
        {offers
          .filter(({ kind }) => kind === group)
          .map((offer) => {
            const { template, kind, surah, set } = offer;
            const Icon = icons[template];
            return (
              <button
                key={template}
                type="button"
                className="wird-row"
                onClick={() => (set ? edit({ kind, surah }) : pick(offer))}
              >
                <Tile>
                  <Icon aria-hidden />
                </Tile>
                <Lines
                  title={t(`offer.${template}`)}
                  detail={
                    template === "ramadan"
                      ? t("offerLine.ramadan", {
                          first: words.dayMonth(first),
                          last: words.dayMonth(last),
                        })
                      : t(`offerLine.${template}`)
                  }
                />
                {set ? (
                  <Check role="img" aria-label={t("isSet")} className="size-5 text-primary" />
                ) : (
                  <Plus aria-hidden className="size-5 text-primary" />
                )}
              </button>
            );
          })}
        {group === "tafsir" && !view.started && (
          <button type="button" className="wird-row" onClick={openHifz}>
            <Tile>
              <Star aria-hidden />
            </Tile>
            <Lines title={t("kind.hifz")} detail={t("offerLine.hifz")} />
            <Lead />
          </button>
        )}
      </Rows>
    </Section>
  ));
  return (
    <Halves
      first={<div className="wird-gallery">{sections.slice(0, 2)}</div>}
      second={<div className="wird-gallery">{sections.slice(2)}</div>}
      foot={
        <div className="plan-foot">
          <button type="button" className="pill tonal wird-main flex-1" onClick={custom}>
            <Plus aria-hidden className="size-5" />
            {t("custom")}
          </button>
        </div>
      }
    />
  );
}

/** What an offer comes to for this reader, before it is theirs. */
export function Preview({
  offer: { template, command },
  wird: { book, today },
  words,
  page,
  startAt,
  begin,
  customize,
}: {
  offer: Offer;
  wird: Wird;
  words: WirdWords;
  /** The page being read. */
  page: number;
  /** Has the khatma of the offer start at a page. */
  startAt: (page: number) => void;
  begin: () => void;
  customize: () => void;
}) {
  const { t, amount } = words;
  const outlook = outlookOf(book, command, today);
  if (!outlook) return null;
  const { kind, target, pages, prayer, from, end, days, at, changes, drops, paused } = outlook;
  const Icon = icons[template];
  const facts = [
    [
      "amount",
      target === 0
        ? t("noAmount")
        : kind === "surah"
          ? amount(target, pages)
          : t("aDay", { amount: amount(target, pages) }),
    ],
    command.type === "surah" && ["days", words.days(command.weekdays)],
    prayer !== null && ["prayer", amount(prayer, true)],
    from !== today && ["starts", words.day(from)],
    end !== null && ["ends", words.dayMonth(end)],
    days !== null && ["length", t("daysCount", words.n(days))],
  ].filter((fact) => fact !== false) as [Parameters<typeof factName>[0], string][];
  const factName = (name: "amount" | "days" | "prayer" | "starts" | "ends" | "length") =>
    t(`fact.${name}`);
  const note = drops
    ? t("dropsPlace")
    : !changes
      ? null
      : at === null
        ? t("replaces")
        : t("keepsPage", { page: formatNumber(at) });
  return (
    <Halves
      form
      footFirst
      first={
        <>
          <div className="flex flex-col items-center gap-3 py-4 text-center">
            <span className="wird-tile large">
              <Icon aria-hidden />
            </span>
            <h3 className="text-2xl font-bold">{t(`offer.${template}`)}</h3>
          </div>
          {/* One under way goes on from its own page. */}
          {command.type === "khatma" && page > 1 && (
            <fieldset className="wird-starts">
              <legend>{t("startsAt")}</legend>
              {[1, page].map((start) => (
                <label key={start}>
                  <input
                    type="radio"
                    name="starts"
                    className="sr-only"
                    checked={(command.at ?? 1) === start}
                    onChange={() => startAt(start)}
                  />
                  <span>{t("startsPage", { page: formatNumber(start) })}</span>
                  <small>
                    {start === 1 ? words.name({ kind: "surah", surah: 1 }) : t("startsHere")}
                  </small>
                </label>
              ))}
            </fieldset>
          )}
        </>
      }
      second={
        <>
          <dl className="wird-card wird-facts">
            {facts.map(([name, value]) => (
              <div key={name}>
                <dt>{factName(name)}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
          {note && <p className="px-1 text-center text-muted-foreground">{note}</p>}
          {paused && <p className="px-1 text-center text-muted-foreground">{t("whilePaused")}</p>}
        </>
      }
      foot={
        <div className="plan-foot">
          <button type="button" className="primary-btn wird-main flex-1" onClick={begin}>
            {t("begin")}
          </button>
          <button type="button" className="pill tonal wird-main flex-1" onClick={customize}>
            {t("customize")}
          </button>
        </div>
      }
    />
  );
}
