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
import { useTranslations } from "next-intl";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { nextRamadan, wirdOffers } from "@/lib/quran";
import { AimPreview, GoalForm } from "../hifz/goal";
import type { HifzOffer, Plan } from "../hifz/model";
import { Lead, Lines, Rows, Section } from "../hifz/parts";
import { type Hifz, useHifz } from "../hifz/store";
import { useWords } from "../hifz/words";
import type { Catalog } from "../types";
import { KhatmaDays } from "./khatma";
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
  pickHifz,
  custom,
}: {
  wird: Wird;
  words: WirdWords;
  pick: (offer: Offer) => void;
  edit: (which: Which) => void;
  openHifz: () => void;
  pickHifz: (offer: HifzOffer) => void;
  custom: () => void;
}) {
  const { t } = words;
  const hifz = useHifz();
  const h = useTranslations("Hifz");
  const targets = targetsOf(hifz);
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
                          first: words.date(first, last),
                          last: words.date(last, today),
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
      </Rows>
    </Section>
  ));
  const memorization = (targets.length > 0 || !hifz.view.started) && (
    <Section title={t("group.hifz")}>
      <Rows>
        {targets.map((offer) => {
          const { plan, template, set, end } = offer;
          const name = template === "amma" ? h("amma") : t(`offer.${template}`);
          const detail = [
            !plan.quiet && h("aimDaily", { amount: h("lines", words.n(plan.newLines)) }),
            !set && end != null && t("endsOn", { day: words.date(end, today) }),
          ]
            .filter(Boolean)
            .join("، ");
          return (
            <button
              key={template}
              type="button"
              className="wird-row"
              onClick={() => pickHifz(offer)}
            >
              <Tile>
                <Star aria-hidden />
              </Tile>
              <Lines title={h("aimName", { name })} detail={detail || undefined} />
              {set ? (
                <Check role="img" aria-label={t("isSet")} className="size-5 text-primary" />
              ) : (
                <Plus aria-hidden className="size-5 text-primary" />
              )}
            </button>
          );
        })}
        {!hifz.view.started && (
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
  );
  return (
    <Halves
      first={
        <div className="wird-gallery">
          {memorization}
          {sections.slice(0, memorization ? 1 : 2)}
        </div>
      }
      second={<div className="wird-gallery">{sections.slice(memorization ? 1 : 2)}</div>}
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
    from !== today && ["starts", words.day(from, today)],
    end !== null && ["ends", words.date(end, today)],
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
          {command.type !== "surah" && command.type !== "goal" && (
            <KhatmaDays book={book} command={command} today={today} words={words} />
          )}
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

const targetsOf = ({ book, today }: Hifz) => JSON.parse(book.offers(today)) as HifzOffer[];

/** Re-read the offer while it is open. Another tab can have set a goal, or finished memorizing it. */
export function HifzPreview({
  template,
  catalog,
  words: { t },
  customize,
  done,
  missing,
}: {
  template: HifzOffer["template"];
  catalog: Catalog;
  words: WirdWords;
  customize: (plan?: Plan) => void;
  done: () => void;
  missing: ReactNode;
}) {
  const hifz = useHifz();
  const words = useWords(catalog);
  const offer = targetsOf(hifz).find((one) => one.template === template);
  if (!offer) return missing;
  const { plan, replaces, set } = offer;
  const name = template === "amma" ? words.t("amma") : t(`offer.${template}`);
  return (
    <Halves
      form
      footFirst
      first={
        <div className="flex flex-col items-center gap-3 py-4 text-center">
          <span className="wird-tile large">
            <Star aria-hidden />
          </span>
          <h3 className="text-2xl font-bold">{words.t("aimName", { name })}</h3>
        </div>
      }
      second={
        <>
          <AimPreview hifz={hifz} words={words} plan={set ? hifz.record.plan : plan} />
          {replaces && (
            <p className="px-1 text-center text-muted-foreground">{t("replacesGoal")}</p>
          )}
        </>
      }
      foot={
        <div className="plan-foot">
          {!set && (
            <button
              className="primary-btn wird-main flex-1"
              type="button"
              onClick={() => {
                if (hifz.send(JSON.parse(hifz.book.planning(JSON.stringify(plan))))) done();
              }}
            >
              {t("begin")}
            </button>
          )}
          <button
            className="pill tonal wird-main flex-1"
            type="button"
            onClick={() => customize(set ? undefined : plan)}
          >
            {t("customize")}
          </button>
        </div>
      }
    />
  );
}

/** Stay in the gallery's history until a plan is saved, so Back returns to the preview. */
export function GalleryGoal({
  catalog,
  start,
  done,
}: {
  catalog: Catalog;
  start?: Plan;
  done: () => void;
}) {
  const hifz = useHifz();
  const words = useWords(catalog);
  return <GoalForm hifz={hifz} words={words} start={start} done={done} />;
}
