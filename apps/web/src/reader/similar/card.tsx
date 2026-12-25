import { ChevronRight } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useState } from "react";
import { formatNumber } from "@/lib/format";
import { rowClass } from "../navigation/common";
import type { Catalog } from "../types";
import type { SimilarCard, SimilarPlace } from "./table";
import "./card.css";

/** «البقرة ٥٨». */
export const placeName = (catalog: Catalog, key: number) =>
  `${catalog.surahs[Math.floor(key / 1000) - 1]?.name} ${formatNumber(key % 1000)}`;

/** The words of a place: those around it muted, and what tells it apart on a tint with a line under it. */
export function Excerpt({
  place: { words, cutBefore, cutAfter },
  plain,
}: {
  place: SimilarPlace;
  /** A question asks for the difference: nothing points at it. */
  plain?: boolean;
}) {
  return (
    <>
      {cutBefore && "…\u00a0"}
      {words.map(({ text, inside, different }, i) => (
        // biome-ignore lint/suspicious/noArrayIndexKey: the words are their places, and never move
        <span key={i}>
          {i > 0 && " "}
          {plain ? (
            text
          ) : different ? (
            <mark className="similar-different">{text}</mark>
          ) : (
            <span className={inside ? undefined : "text-muted-foreground"}>{text}</span>
          )}
        </span>
      ))}
      {cutAfter && "\u00a0…"}
    </>
  );
}

/** «المصدر: …», under whatever comes from the table. */
export function Source() {
  const t = useTranslations("Similar");
  return <p className="px-1 text-sm text-muted-foreground">{t("source")}</p>;
}

/** «الضابط» with the [rules]; nothing without any. */
export function Rules({ rules }: { rules: string[] }) {
  const t = useTranslations("Similar");
  const said = rules.filter(Boolean);
  if (!said.length) return null;
  return (
    <div className="space-y-1.5">
      <h3 className="font-semibold text-primary">{t("rule")}</h3>
      {said.map((rule) => (
        <p key={rule} className="leading-relaxed">
          {rule}
        </p>
      ))}
    </div>
  );
}

const FIRST = 4;
/** The first few of a long list, [few] of them or less, and the button that shows the rest. */
export function FirstFew<T>({
  items,
  few = FIRST,
  children,
}: {
  items: T[];
  few?: number;
  children: (item: T) => ReactNode;
}) {
  const t = useTranslations("Similar");
  const first = Math.min(few, FIRST);
  const [all, setAll] = useState(items.length <= first);
  return (
    <>
      {(all ? items : items.slice(0, first)).map(children)}
      {!all && (
        <button
          type="button"
          className={`${rowClass} font-medium text-primary`}
          onClick={() => setAll(true)}
        >
          {t("allPlaces", { count: formatNumber(items.length) })}
        </button>
      )}
    </>
  );
}

/** A place that leads to the comparison with the ayah the sheet is about. */
export function PlaceRow({
  catalog,
  place,
  onClick,
  children,
}: {
  catalog: Catalog;
  place: number;
  onClick: () => void;
  children: ReactNode;
}) {
  return (
    <button type="button" className={rowClass} onClick={onClick}>
      <span className="min-w-0 flex-1">
        <span className="block text-sm text-primary">{placeName(catalog, place)}</span>
        {children}
      </span>
      <ChevronRight
        aria-hidden="true"
        className="size-5 shrink-0 text-muted-foreground rtl:rotate-180"
      />
    </button>
  );
}

/** A card of the table: its places, the ayah [here] first, then what the scholars say of them. */
export function CardOfTable({
  catalog,
  card: { places, notes },
  here,
  few,
  onCompare,
}: {
  catalog: Catalog;
  card: SimilarCard;
  here: number;
  /** How many of its places are in sight at first, where fewer than usual are. */
  few?: number;
  onCompare: (key: number) => void;
}) {
  const t = useTranslations("Similar");
  return (
    <article className="rounded-2xl bg-card p-1">
      <FirstFew items={places} few={few}>
        {(place) => {
          const text = (
            <span className="quran-font block text-2xl leading-[1.9]">
              <Excerpt place={place} />
            </span>
          );
          return place.key === here ? (
            <div key={place.key} className="px-3 py-2.5">
              <span className="block text-sm text-primary">{placeName(catalog, place.key)}</span>
              {text}
            </div>
          ) : (
            <PlaceRow
              key={place.key}
              catalog={catalog}
              place={place.key}
              onClick={() => onCompare(place.key)}
            >
              {text}
            </PlaceRow>
          );
        }}
      </FirstFew>
      {notes.map(({ rule, reason, reference }) => (
        <div key={rule + reason} className="mx-3 border-t pt-3 pb-2 last:pb-3">
          <Rules rules={[rule]} />
          {reason && (
            <details className="similar-reason">
              <summary>{t("reason")}</summary>
              <p className="leading-relaxed">{reason}</p>
              {reference && <p className="pt-1 text-sm text-muted-foreground">{reference}</p>}
            </details>
          )}
        </div>
      ))}
    </article>
  );
}
