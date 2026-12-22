import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { reference, StorageError } from "../navigation/common";
import type { Catalog, Word } from "../types";
import type { Result } from "./progress";
import { usePracticeSettings } from "./settings";

const detailedWarnings = [
  "short_vowel",
  "long_vowel",
  "vowel_length",
  "consonant_qaf_kaf",
  "consonant_sad_sin",
  "consonant_dad_dal",
  "consonant_ta_ta",
  "consonant_h_ha",
  "consonant_ain_hamza",
  "consonant_dhal_zay",
  "consonant_tha_sin",
  "consonant_zha_dhal",
  "consonant_kha_ha",
  "consonant_shin_sin",
  "missing_shadda",
  "madd_natural",
  "tafkheem",
  "ghunna",
  "qalqalah",
] as const;

/** The message that names a note: its own class where it has one, else one of the four reasons. */
export const noteLabel = ({ reason, kind }: Result["notes"][number]) =>
  detailedWarnings.find((label) => label === kind) ?? reason;

function Stats({ result }: { result: Result }) {
  const t = useTranslations("Training");
  const entries = [
    [
      t("duration"),
      t("elapsed", {
        minutes: formatNumber(Math.floor(result.seconds / 60)),
        seconds: formatNumber(result.seconds % 60),
      }),
    ],
    [t("verses"), formatNumber(result.verses)],
    [t("hints"), formatNumber(result.hints)],
    [t("notes"), formatNumber(result.notes.length)],
    [t("similarCount"), formatNumber(result.similar.length)],
  ];
  return (
    <dl className="rounded-2xl bg-card px-4 py-2">
      {entries.map(([label, value]) => (
        <div key={label} className="flex items-center justify-between gap-2 py-1.5">
          <dt>{label}</dt>
          <dd className="font-medium text-primary">{value}</dd>
        </div>
      ))}
    </dl>
  );
}

function Confirm({ id }: { id: number }) {
  const { items, track } = usePracticeSettings();
  const t = useTranslations("Training");
  const confirmed = items?.[Math.floor(id / 1000)]?.confirmed?.includes(id % 1000);
  return (
    <button
      type="button"
      className="min-h-11 text-primary"
      disabled={confirmed}
      onClick={() => track("confirm", id)}
    >
      {t(confirmed ? "confirmed" : id % 1000 ? "confirm" : "mistake")}
    </button>
  );
}

export function Review({
  catalog,
  result,
  words,
  retry,
}: {
  catalog: Catalog;
  result: Result;
  words?: Word[];
  retry?: () => void;
}) {
  const t = useTranslations();
  const { reports = [], update } = usePracticeSettings();
  const [failed, setFailed] = useState(false);
  const saved = reports.some((r) => r.date === result.date);
  return (
    <div className="space-y-4">
      <Stats result={result} />
      {!result.verses && <p>{t("Practice.unheard")}</p>}
      {result.notes.length || result.similar.length ? (
        <details className="rounded-2xl bg-card px-4">
          <summary className="cursor-pointer py-3 text-primary">{t("Training.details")}</summary>
          {result.notes.map(({ key, reason, kind }) => (
            <div key={`${key}-${kind ?? reason}`} className="border-t py-2">
              <p className="quran-font text-2xl">{words?.find((w) => w.key === key)?.text}</p>
              <p>
                {t("Practice.note", {
                  ayah: formatNumber(Math.floor(key / 1000) % 1000),
                  word: formatNumber(key % 1000),
                  reason: t(`Practice.${noteLabel({ key, reason, kind })}`),
                })}
              </p>
              <Confirm id={key} />
            </div>
          ))}
          {result.similar.length > 0 && (
            <p className="py-2 text-muted-foreground">{t("Training.ambiguous")}</p>
          )}
          {result.similar.map((key) => (
            <div key={key} className="flex flex-wrap items-center justify-between gap-2 border-t">
              {reference(catalog, key)}
              <Confirm id={key * 1000} />
            </div>
          ))}
        </details>
      ) : (
        result.verses > 0 && <p>{t("Practice.noNotes")}</p>
      )}
      {failed && <StorageError />}
      {retry && (
        <div className="flex flex-wrap gap-2">
          <button className="primary-btn" type="button" onClick={retry}>
            {t("Training.retry")}
          </button>
          <button
            className="pill"
            type="button"
            disabled={saved}
            onClick={() => setFailed(!update({ reports: [result, ...reports].slice(0, 50) }))}
          >
            {t(saved && !failed ? "Training.saved" : "Training.save")}
          </button>
        </div>
      )}
    </div>
  );
}

export function History({ catalog }: { catalog: Catalog }) {
  const { reports = [] } = usePracticeSettings();
  const t = useTranslations("Training");
  return (
    <div className="space-y-3">
      <p className="text-sm text-muted-foreground">{t(reports.length ? "history" : "empty")}</p>
      {reports.map((result) => (
        <details key={result.date} className="border-b pb-3">
          <summary className="cursor-pointer py-2">
            {result.surah && result.fromAyah && result.toAyah ? (
              <>
                {reference(catalog, result.surah * 1000 + result.fromAyah)} –{" "}
                {formatNumber(result.toAyah)}
              </>
            ) : result.first ? (
              reference(catalog, result.first)
            ) : null}
            <span className="ms-3 text-sm text-muted-foreground">
              {new Date(result.date).toLocaleString("ar-u-nu-arab", {
                dateStyle: "medium",
                timeStyle: "short",
              })}
            </span>
          </summary>
          <Review result={result} catalog={catalog} />
        </details>
      ))}
    </div>
  );
}
