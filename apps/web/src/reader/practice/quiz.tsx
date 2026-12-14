import type { MemorizationPassage } from "@tilawa/core";
import { Mic } from "lucide-react";
import { useTranslations } from "next-intl";
import { useMemo, useState } from "react";
import { formatNumber } from "@/lib/format";
import { passageDifferences, quizOrder, quizSimilar } from "@/lib/quran";
import { reference, StorageError } from "../navigation/common";
import type { Ayah, Catalog } from "../types";
import { NumberField } from "./fields";
import { usePracticeSettings } from "./settings";

const kinds = ["complete", "next", "random", "bridge", "similar", "weak"] as const;
type Kind = (typeof kinds)[number];

function questions(kind: Kind, rows: Ayah[], due: Set<number>) {
  const texts = rows.map((r) => r.text);
  const order = quizOrder(
    kind,
    texts,
    rows.map((r) => r.page),
    rows.flatMap((r, i) => (due.has(r.key) ? [i] : [])),
  );
  return { kind, rows, order, texts };
}

export function Quiz({
  catalog,
  rows,
  page,
  due,
  review,
  recite,
  close,
}: {
  catalog: Catalog;
  rows: Ayah[];
  page: number;
  due: Set<number>;
  review: boolean;
  recite: (passage: MemorizationPassage) => void;
  close: () => void;
}) {
  const t = useTranslations();
  const [from, setFrom] = useState(page);
  const [to, setTo] = useState(Math.min(page + 1, 604));
  const [kind, setKind] = useState<Kind>("complete");
  const [test, setTest] = useState(() => (review ? questions("weak", rows, due) : undefined));
  if (test?.order.length)
    return (
      <Session
        catalog={catalog}
        test={test}
        recite={recite}
        close={close}
        reset={review ? undefined : () => setTest(undefined)}
      />
    );
  if (review) return <p>{t("Training.noSpots")}</p>;
  return (
    <div className="space-y-4">
      <div className="flex flex-wrap justify-between gap-2">
        <NumberField
          label={t("Training.first")}
          min={1}
          max={604}
          value={from}
          onChange={(n) => {
            setFrom(n);
            setTo(Math.max(n, to));
            setTest(undefined);
          }}
        />
        <NumberField
          label={t("Training.last")}
          min={from}
          max={604}
          value={to}
          onChange={(n) => {
            setTo(n);
            setTest(undefined);
          }}
        />
      </div>
      <fieldset className="rounded-2xl bg-card px-3">
        <legend className="sr-only">{t("Training.kind")}</legend>
        {kinds.map((id) => (
          <label className="flex min-h-12 cursor-pointer items-center gap-3 py-2" key={id}>
            <input
              type="radio"
              name="kind"
              className="size-5 shrink-0 accent-primary"
              checked={id === kind}
              onChange={() => {
                setKind(id);
                setTest(undefined);
              }}
            />
            {t(`Training.${id}`)}
          </label>
        ))}
      </fieldset>
      {test && <p role="status">{t("Training.noQuestions")}</p>}
      <button
        type="button"
        className="primary-btn w-full"
        onClick={() =>
          setTest(
            questions(
              kind,
              rows.filter((r) => r.page >= from && r.page <= to),
              due,
            ),
          )
        }
      >
        {t("Training.begin")}
      </button>
    </div>
  );
}

function Session({
  catalog,
  test,
  recite,
  close,
  reset,
}: {
  catalog: Catalog;
  test: ReturnType<typeof questions>;
  recite: (passage: MemorizationPassage) => void;
  close: () => void;
  reset?: (() => void) | undefined;
}) {
  const t = useTranslations();
  const { track } = usePracticeSettings();
  const [index, setIndex] = useState(0);
  const [score, setScore] = useState(0);
  const [failed, setFailed] = useState(false);
  const [reveal, setReveal] = useState(false);
  const { kind, order, rows, texts } = test;
  const i = order[index] ?? -1;
  const first = rows[i];
  const second = useMemo(
    () =>
      kind === "similar"
        ? rows[quizSimilar(texts, i)]
        : kind === "next" || kind === "bridge"
          ? rows[i + 1]
          : undefined,
    [kind, i, rows, texts],
  );
  const diff = useMemo(
    () =>
      kind === "similar" && first && second
        ? passageDifferences(first.text, second.text)
        : undefined,
    [kind, first, second],
  );
  if (!first)
    return (
      <div className="settles space-y-4">
        <h3 className="font-semibold">{t("Training.graded")}</h3>
        <p>
          {t("Training.summary", { done: formatNumber(score), total: formatNumber(order.length) })}
        </p>
        {failed && <StorageError />}
        {reset && (
          <button className="primary-btn w-full" type="button" onClick={reset}>
            {t("Training.restartQuiz")}
          </button>
        )}
        <button className="pill w-full" type="button" onClick={close}>
          {t("Practice.done")}
        </button>
      </div>
    );
  const target = kind === "next" && second ? second : first;
  // A microphone take is restricted to one continuous range in one surah.
  const separate =
    second && (kind === "similar" || (kind === "bridge" && second.surah !== first.surah));
  const prompt =
    kind === "bridge"
      ? "link"
      : kind === "similar"
        ? "contrast"
        : kind === "random" || kind === "weak"
          ? "prompt"
          : kind;
  // The words both verses share stay where they are, and the question «what comes next» shows its verse all along.
  const still = diff !== undefined || kind === "next";
  function grade(mastered: boolean) {
    const answers = second && kind !== "next" ? [target, second] : [target];
    if (!track(mastered ? "master" : "confirm", ...answers.map((r) => r.key * 1000)))
      setFailed(true);
    if (mastered) setScore(score + 1);
    setIndex(index + 1);
    setReveal(false);
  }
  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between gap-2" aria-live="polite">
        {t(`Training.${prompt}`)}
        <span className="shrink-0 text-sm text-muted-foreground">
          {t("Similar.count", {
            current: formatNumber(index + 1),
            total: formatNumber(order.length),
          })}
        </span>
      </div>
      {[first, second].map(
        (row, j) =>
          row &&
          (j === 0 || diff || reveal) && (
            <div key={`${index}-${row.key}`} className="settles rounded-2xl bg-card p-4">
              <p className="text-primary">{reference(catalog, row.key)}</p>
              <p
                className={`quran-font text-2xl leading-[2] ${still ? "" : "appears"}`}
                key={still ? "words" : String(reveal)}
              >
                {diff
                  ? Array.from(row.text.matchAll(/[^ ]+/g), ({ 0: word, index }, n) => (
                      <span key={index}>
                        {n > 0 && " "}
                        {!diff[j]?.[n] ? (
                          word
                        ) : reveal ? (
                          <mark className="appears bg-primary/10 text-primary">{word}</mark>
                        ) : (
                          <span className="inline-block w-8 border-b-2 border-primary" />
                        )}
                      </span>
                    ))
                  : reveal || kind === "next"
                    ? row.text
                    : kind === "complete" || kind === "bridge"
                      ? `${row.text.split(" ")[0]} …`
                      : "…"}
              </p>
            </div>
          ),
      )}
      {failed && <StorageError />}
      {reveal ? (
        <div className="flex flex-wrap gap-2">
          <button className="primary-btn flex-1" type="button" onClick={() => grade(true)}>
            {t("Training.master")}
          </button>
          <button className="pill flex-1" type="button" onClick={() => grade(false)}>
            {t("Training.again")}
          </button>
        </div>
      ) : (
        <div className="flex flex-wrap gap-2">
          <button type="button" className="primary-btn flex-1" onClick={() => setReveal(true)}>
            {t("Similar.reveal")}
          </button>
          <button
            type="button"
            className="pill flex-1"
            onClick={() =>
              recite({
                surah: target.surah,
                fromAyah: target.ayah,
                toAyah:
                  kind === "bridge" && second?.surah === target.surah ? second.ayah : target.ayah,
              })
            }
          >
            <Mic />
            {t(separate ? "Training.reciteFirst" : "Training.recite")}
          </button>
          {separate && (
            <button
              type="button"
              className="pill flex-1"
              onClick={() =>
                recite({ surah: second.surah, fromAyah: second.ayah, toAyah: second.ayah })
              }
            >
              <Mic />
              {t("Training.reciteSecond")}
            </button>
          )}
        </div>
      )}
    </div>
  );
}
