import { Toggle } from "@ui-sdk/react/toggle";
import { useTranslations } from "next-intl";
import { type ComponentProps, type ReactNode, useState } from "react";
import { formatNumber } from "@/lib/format";
import { ChoiceGroup } from "../choice-group";
import { readData } from "../data";
import type { Catalog } from "../types";
import { useRead } from "../use-read";

export const rowClass =
  "flex min-h-14 w-full items-center gap-3 rounded-xl px-3 py-2.5 text-start hover:bg-accent focus-visible:-outline-offset-2";

/**
 * The list of a reader's marks. With so many [rows] those out of sight are not laid out (index.css). Chrome tells a
 * screen reader of such a row only once it comes near, so the lists of nearly every reader stay whole: 300 notes took
 * half a second to lay out on a slow phone, 1,500 took two and a half.
 *
 * It stays as it was drawn at first: the last note too many, deleted, would lay out every row and move the reader.
 */
export function MarkList({ rows, ...list }: ComponentProps<"div"> & { rows: number }) {
  const [long] = useState(rows > 300);
  return <div data-long={long || undefined} {...list} />;
}

export function reference(catalog: Catalog, key: number) {
  return `${catalog.surahs[Math.floor(key / 1000) - 1]?.name}: ${formatNumber(key % 1000)}`;
}

export function surahNames(catalog: Catalog, page: number) {
  return catalog.surahs
    .filter((surah) => surah.page <= page && (surah.end ?? surah.page) >= page)
    .map((surah) => surah.name)
    .join("، ");
}

export function Choice({
  labels,
  second,
  onChange,
}: {
  labels: [string, string];
  second: boolean;
  onChange: (value: boolean) => void;
}) {
  return (
    <ChoiceGroup
      className="m-3 flex shrink-0 gap-1 rounded-full bg-card p-1"
      value={second ? "1" : "0"}
      onChange={(i) => onChange(i === "1")}
    >
      {labels.map((label, i) => (
        <Toggle
          key={label}
          value={String(i)}
          className="min-h-10 flex-1 rounded-full font-medium transition-colors hover:bg-accent aria-pressed:bg-primary aria-pressed:text-primary-foreground"
        >
          {label}
        </Toggle>
      ))}
    </ChoiceGroup>
  );
}

export function Entry({
  title,
  detail,
  number,
  fraction,
  current,
  onClick,
}: {
  title: ReactNode;
  detail: ReactNode;
  number?: number;
  fraction?: number;
  current?: boolean;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-current={current ? "location" : undefined}
      className={rowClass}
    >
      {fraction ? (
        <span
          aria-hidden="true"
          className="grid size-10 shrink-0 place-items-center rounded-full bg-muted"
        >
          <span
            className="size-7 rounded-full border border-current"
            style={{
              color: current ? "var(--primary)" : "var(--muted-foreground)",
              background: `conic-gradient(currentColor ${fraction * 100}%, transparent 0)`,
            }}
          />
        </span>
      ) : number ? (
        <span
          className={`grid size-10 shrink-0 place-items-center rounded-full font-medium ${current ? "bg-primary text-primary-foreground" : "bg-muted"}`}
        >
          {formatNumber(number)}
        </span>
      ) : null}
      <span className="min-w-0 flex-1">
        <span className="block truncate text-lg font-medium">{title}</span>
        <span className="block text-sm text-muted-foreground">{detail}</span>
      </span>
    </button>
  );
}

export function SurahEntry({
  surah,
  current,
  onClick,
}: {
  surah: Catalog["surahs"][number];
  current?: boolean;
  onClick: () => void;
}) {
  const t = useTranslations();
  return (
    <Entry
      title={surah.name}
      number={surah.surah}
      current={current}
      onClick={onClick}
      detail={t("Navigation.surahDetail", {
        page: formatNumber(surah.page),
        count: formatNumber(surah.count),
        place: t(surah.place ? "Surah.revelation.madinah" : "Surah.revelation.makkah"),
      })}
    />
  );
}

type Quarter = Catalog["quarters"][number];

/**
 * What a quarter begins with. Asked for when the index or the search opens, so that a list which shows it has it: the
 * catalog, which every visit waits for, goes without these 5 KB. That of a mushaf downloaded before still has them.
 */
export function useQuarterTexts({ quarters }: Catalog) {
  const { data: texts } = useRead(
    (signal) => readData<string[]>("texts/quarters", signal),
    !quarters[0]?.text,
  );
  return (quarter?: Quarter) => quarter && (quarter.text ?? texts?.[quarter.quarter - 1]);
}

/**
 * [text] is what it begins with; its name stands there until that is here, or when it does not come. `leading-none`
 * keeps the taller letters of the mushaf from stretching the row: a list of 240 would move when they come.
 */
export function QuarterEntry({
  catalog,
  quarter,
  text,
  current,
  onClick,
}: {
  catalog: Catalog;
  quarter: Quarter;
  text: string | undefined;
  current?: boolean;
  onClick: () => void;
}) {
  const t = useTranslations("Navigation");
  return (
    <Entry
      title={text ? <span className="quran-font leading-none">{text}</span> : quarter.name}
      current={current}
      onClick={onClick}
      number={Math.ceil(quarter.quarter / 4)}
      fraction={((quarter.quarter - 1) % 4) / 4}
      detail={`${quarter.name} · ${reference(catalog, quarter.surah * 1000 + quarter.ayah)} · ${t("page", { page: formatNumber(quarter.page) })}`}
    />
  );
}

export function StorageError() {
  const t = useTranslations("Navigation");
  return (
    <p role="alert" className="p-3 text-destructive">
      {t("storageError")}
    </p>
  );
}
