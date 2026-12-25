import { ChevronLeft, LayoutGrid, Medal, Shuffle, TriangleAlert } from "lucide-react";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import type { Catalog } from "../types";
import type { HifzRecord, QuestionKind, Request, Test, TestKind } from "./model";
import { Lead, Row, Rows, Section } from "./parts";
import { juzs, pagesOfJuz } from "./store";
import { useWords } from "./words";

/** A test about to be taken. [marking]: an exam's, in hundredths of a mark. */
export interface Setup {
  kind: TestKind;
  title: string;
  request: Request;
  marking?: { prompt: number; opening: number };
}

const quick: Request = {
  firstPage: 1,
  lastPage: 604,
  kinds: ["continue", "complete", "previous", "join"],
  count: 3,
};
export function juzRequest(juz: number): Request {
  const [firstPage, lastPage] = pagesOfJuz(juz);
  return { firstPage, lastPage, kinds: ["continue", "first", "previous", "join"], count: 8 };
}

/** What a score is worth at a glance: the colours of the strengths, by the same bounds as a good and a fair page. */
const worth = (score: number) => (score >= 85 ? "strong" : score >= 60 ? "fair" : "weak");

export function Tests({
  catalog,
  record,
  today,
  weak,
  start,
  setup,
  review,
  similar,
  show,
}: {
  catalog: Catalog;
  record: HifzRecord;
  today: number;
  /** Ayahs in the drill of the weak spots. */
  weak: number;
  start: (setup: Setup) => void;
  setup: (kind: "juz" | "exam" | "practice") => void;
  review: () => void;
  /** Opens «متشابهات محفوظي», for a reader who memorized something. */
  similar?: () => void;
  show: (test: Test) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const { quiet } = record.plan;
  const tiles = [
    { id: "juz", icon: LayoutGrid, act: () => setup("juz") },
    { id: "exam", icon: Medal, act: () => setup("exam") },
    { id: "weak", icon: TriangleAlert, act: review },
    { id: "practice", icon: Shuffle, act: () => setup("practice") },
  ] as const;
  return (
    <div className="grid items-start gap-4 @3xl:grid-cols-2">
      <div className="space-y-2">
        <button
          type="button"
          className="hifz-quick"
          disabled={!record.units.length}
          onClick={() => start({ kind: "quick", title: t("test.quick"), request: quick })}
        >
          <span className="min-w-0 flex-1">
            <span className="block text-xl font-bold">{t("test.quick")}</span>
            <span className="block opacity-85">
              {t(record.units.length ? "testHint.quick" : "testNeedsKnown")}
            </span>
          </span>
          <ChevronLeft className="size-6 shrink-0 ltr:rotate-180" aria-hidden />
        </button>
        <div className="grid grid-cols-2 gap-2">
          {tiles.map(({ id, icon: Icon, act }) => (
            <button key={id} type="button" className="hifz-test" onClick={act}>
              <Icon className="size-6 text-primary" aria-hidden />
              <span>
                <span className="block font-semibold">{t(`test.${id}`)}</span>
                <span className="block text-sm text-muted-foreground">
                  {id === "weak" && weak > 0 && !quiet
                    ? t("ayahCount", n(weak))
                    : t(`testHint.${id}`)}
                </span>
              </span>
            </button>
          ))}
        </div>
        {similar && (
          <Rows>
            <Row
              title={t("screen.similar")}
              detail={t("similarHint")}
              end={<Lead />}
              onClick={similar}
            />
          </Rows>
        )}
      </div>
      <Section title={t("history")}>
        {record.tests.length ? (
          <Rows>
            {record.tests.slice(0, 20).map((test) => (
              <Row
                key={test.at}
                start={
                  !quiet && (
                    <span className="hifz-score" data-strength={worth(test.score)}>
                      {formatNumber(test.score)}
                    </span>
                  )
                }
                title={
                  test.kind === "quick"
                    ? t("test.quick")
                    : `${t(`test.${test.kind}`)} · ${words.scope(test)}`
                }
                detail={`${words.day(test.day, today)}، ${t("questions", n(test.asked))}`}
                end={<Lead />}
                onClick={() => show(test)}
              />
            ))}
          </Rows>
        ) : (
          <p className="px-1 text-sm text-muted-foreground">{t("noHistory")}</p>
        )}
      </Section>
    </div>
  );
}

const kinds: QuestionKind[] = [
  "continue",
  "complete",
  "previous",
  "first",
  "join",
  "surahs",
  "order",
  "place",
  "similar",
];

/** What a test is about, before its first question. */
export function TestSetup({
  catalog,
  kind,
  start,
}: {
  catalog: Catalog;
  kind: "juz" | "exam" | "practice";
  start: (setup: Setup) => void;
}) {
  const { t, n } = useWords(catalog);
  const [from, setFrom] = useState(1);
  const [to, setTo] = useState(kind === "exam" ? 5 : 1);
  const [count, setCount] = useState(5);
  const [lines, setLines] = useState(kind === "exam" ? 10 : 3);
  const [prompt, setPrompt] = useState(50);
  const [opening, setOpening] = useState(100);
  const [asked, setAsked] = useState<QuestionKind[]>(["join", "similar", "order"]);
  const title = t(`test.${kind}`);
  if (kind === "juz")
    return (
      <>
        <p className="px-1 text-muted-foreground">{t("whichJuz")}</p>
        <div className="hifz-cells" data-by="juz">
          {juzs.map((juz) => (
            <button
              key={juz}
              type="button"
              aria-label={t("juz", { number: formatNumber(juz) })}
              onClick={() =>
                start({
                  kind,
                  title: t("testJuz", { juz: formatNumber(juz) }),
                  request: juzRequest(juz),
                })
              }
            >
              {formatNumber(juz)}
            </button>
          ))}
        </div>
      </>
    );
  const request = {
    firstPage: pagesOfJuz(from)[0],
    lastPage: pagesOfJuz(to)[1],
    count,
    lines,
  };
  const mark = (value: number) => t(`mark.${String(value) as "25"}`);
  return (
    <>
      {kind === "practice" && (
        <fieldset className="hifz-field">
          <legend className="sr-only">{t("whichKinds")}</legend>
          <p className="font-semibold" aria-hidden>
            {t("whichKinds")}
          </p>
          <div className="flex flex-wrap gap-2">
            {kinds.map((id) => (
              <button
                key={id}
                type="button"
                className="hifz-chip"
                aria-pressed={asked.includes(id)}
                onClick={() => setAsked(kinds.filter((k) => asked.includes(k) !== (k === id)))}
              >
                {t(`kind.${id}`)}
              </button>
            ))}
          </div>
        </fieldset>
      )}
      <div className="hifz-field">
        <NumberField
          label={t("fromJuz")}
          max={30}
          value={from}
          onChange={(value) => {
            setFrom(value);
            setTo(Math.max(value, to));
          }}
        />
        <NumberField label={t("toJuz")} min={from} max={30} value={to} onChange={setTo} />
      </div>
      <div className="hifz-field">
        <p className="font-semibold">{t("howMany")}</p>
        <Segmented
          label={t("howMany")}
          value={String(count)}
          choices={[5, 10, 15, 20].map((value) => ({
            value: String(value),
            label: formatNumber(value),
          }))}
          onChange={(value) => setCount(Number(value))}
        />
        {(kind === "exam" || asked.some((id) => id === "continue" || id === "first")) && (
          <>
            <p className="font-semibold">{t("howLong")}</p>
            <Segmented
              label={t("howLong")}
              value={String(lines)}
              choices={[3, 5, 10, 15].map((value) => ({
                value: String(value),
                label: value === 15 ? t("amount.page") : t("lines", n(value)),
              }))}
              onChange={(value) => setLines(Number(value))}
            />
          </>
        )}
      </div>
      {kind === "exam" && (
        <div className="hifz-field">
          <div>
            <p className="font-semibold">{t("markPrompt")}</p>
            <p className="text-sm text-muted-foreground">{t("markPromptHint")}</p>
          </div>
          <Segmented
            label={t("markPrompt")}
            value={String(prompt)}
            choices={[25, 50, 100].map((v) => ({ value: String(v), label: mark(v) }))}
            onChange={(value) => setPrompt(Number(value))}
          />
          <div>
            <p className="font-semibold">{t("markOpening")}</p>
            <p className="text-sm text-muted-foreground">{t("markOpeningHint")}</p>
          </div>
          <Segmented
            label={t("markOpening")}
            value={String(opening)}
            choices={[50, 100, 200].map((v) => ({ value: String(v), label: mark(v) }))}
            onChange={(value) => setOpening(Number(value))}
          />
        </div>
      )}
      <div className="hifz-foot">
        <button
          type="button"
          className="primary-btn hifz-main flex-1"
          disabled={kind === "practice" && !asked.length}
          onClick={() =>
            start(
              kind === "exam"
                ? {
                    kind,
                    title,
                    // As an examiner picks: from anywhere, not from where the reader is weak.
                    request: { ...request, kinds: ["continue"], leaning: false },
                    marking: { prompt, opening },
                  }
                : { kind, title, request: { ...request, kinds: asked } },
            )
          }
        >
          {t("startTest")}
        </button>
      </div>
    </>
  );
}
