import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { placeName } from "../similar/card";
import { pack } from "../similar/ids";
import type { Catalog, GoTo } from "../types";
import type { Answer, Test } from "./model";
import { grades } from "./model";
import { Lead, Row, Rows, Section, StrengthIcon } from "./parts";
import { pageOfAyah } from "./store";
import { useWords, type Words } from "./words";

/** The answer was not known, or was told: what to go over again, as `HifzAnswer.missed` of shared/core has it. */
export const missed = ({ grade, openings = 0 }: Answer) =>
  grades.indexOf(grade) >= 2 || openings > 0;

/** An answer of a test just taken, and the ayah it is about or went wrong in, by the web's numbers. */
export interface Asked {
  key: number;
  answer: Answer;
}

/** How an answer went, in the words it was graded with: a choice is right or wrong, and an exam counts. */
function gradeOf({ question: { kind }, grade, prompts, openings }: Answer, { t }: Words) {
  if (grade !== "lost" && (prompts || openings))
    return (["prompts", "openings"] as const)
      .flatMap((name) => {
        const count = name === "prompts" ? prompts : openings;
        return count ? `${t(name)}: ${formatNumber(count)}` : [];
      })
      .join("، ");
  if (kind === "order" || kind === "place" || kind === "similar") {
    if (grade === "strong") return t("correct");
    if (grade === "weak") return t("mixedThem");
    if (grade === "lost") return t("wrong");
  }
  return t(grade === "lost" ? "gaveUp" : `grade.${grade}`);
}

/** What came of a test: one just taken, with every question of it, or an old one, of which the misses are kept. */
export function Result({
  catalog,
  test,
  asked,
  trial,
  left = 0,
  before,
  quiet,
  open,
  children,
}: {
  catalog: Catalog;
  test: Test;
  asked?: Asked[];
  /** The record has nothing of it. */
  trial?: boolean;
  /** Questions put off that the reader did not come back to: the time was over, or they ended the test. */
  left?: number;
  /** The one before it that asked about the same thing. */
  before?: Test;
  quiet: boolean;
  open: GoTo;
  /** What to do next. */
  children?: ReactNode;
}) {
  const words = useWords(catalog);
  const { t } = words;
  const score = (value: number) => t("percent", { score: formatNumber(value) });
  const leftOver = left > 0 && <p>{t("postponedLeft", { count: formatNumber(left) })}</p>;
  return (
    <div className="hifz-result">
      <section className="hifz-hero settles">
        {quiet ? (
          <div>
            <h3 className="text-2xl font-bold">{t("testDone")}</h3>
            {leftOver}
            {trial && <p>{t("notRecorded")}</p>}
          </div>
        ) : (
          <>
            <p className="text-5xl leading-tight font-bold">{score(test.score)}</p>
            <div>
              <h3 className="text-lg font-semibold">
                {t("rightOf", { right: formatNumber(test.right), asked: formatNumber(test.asked) })}
              </h3>
              {leftOver}
              {trial ? (
                <p>{t("notRecorded")}</p>
              ) : (
                before && <p>{t("before", { score: score(before.score) })}</p>
              )}
            </div>
          </>
        )}
      </section>
      <div className="hifz-result-list">
        {asked ? (
          <Section title={t("yourQuestions")}>
            <Rows>
              {asked.map(({ key, answer }, at) => {
                const strength = missed(answer) ? "lost" : "strong";
                return (
                  <Row
                    // biome-ignore lint/suspicious/noArrayIndexKey: the questions are their places, and never move
                    key={at}
                    start={
                      <span
                        className="hifz-score"
                        data-strength={missed(answer) ? "weak" : "strong"}
                      >
                        <StrengthIcon strength={strength} />
                      </span>
                    }
                    title={placeName(catalog, key)}
                    detail={gradeOf(answer, words)}
                    end={<Lead />}
                    onClick={() => open(pageOfAyah(key), key)}
                  />
                );
              })}
            </Rows>
          </Section>
        ) : test.missed.length ? (
          <Section title={t("missed")}>
            <Rows>
              {test.missed.map((id) => {
                const key = pack(id);
                const page = pageOfAyah(key);
                return (
                  <Row
                    key={id}
                    title={placeName(catalog, key)}
                    detail={t("page", { number: formatNumber(page) })}
                    end={<Lead />}
                    onClick={() => open(page, key)}
                  />
                );
              })}
            </Rows>
          </Section>
        ) : (
          <p className="text-center text-muted-foreground">{t("noneMissed")}</p>
        )}
      </div>
      {children && <div className="plan-foot flex-col">{children}</div>}
    </div>
  );
}
