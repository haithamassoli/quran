import {
  Bookmark,
  EllipsisVertical,
  Layers2,
  Medal,
  Pencil,
  Play,
  Plus,
  RotateCcw,
  SlidersHorizontal,
  Trash2,
} from "lucide-react";
import { type ReactNode, useRef, useState } from "react";
import { AppMenuContent, AppMenuItem, Menu, MenuTrigger } from "@/components/menu";
import { formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import type { SavedTest, Test } from "./model";
import { Lead, Row, Rows, Section } from "./parts";
import { quickTest, type Setup, savedTest } from "./setup";
import type { Hifz } from "./store";
import { Suggestions } from "./suggestions";
import { useWords, type Words } from "./words";

/** What a score is worth at a glance: the colours of the strengths, by the same bounds as a good and a fair page. */
const worth = (score: number) => (score >= 85 ? "strong" : score >= 60 ? "fair" : "weak");
/** Each way in has a picture of its own, for a reader who goes by those. */
const Tile = ({ children }: { children: ReactNode }) => (
  <span className="hifz-tile small" aria-hidden>
    {children}
  </span>
);
/** Of the results, until all are asked for. */
const FIRST_RESULTS = 3;

/** A test the reader kept: a tap starts it, and its menu changes or removes it. */
function Saved({
  test,
  words: { t, n, about },
  start,
  edit,
  remove,
}: {
  test: SavedTest;
  words: Words;
  start: () => void;
  edit: () => void;
  remove: () => void;
}) {
  const { name, request } = test;
  const trigger = useRef<HTMLButtonElement>(null);
  const long = request.endless
    ? t("until.endless")
    : request.minutes
      ? t("minutesOf", n(request.minutes))
      : t("questions", n(request.count));
  return (
    <div className="hifz-saved">
      <Row
        start={<Tile>{test.marking ? <Medal /> : <Bookmark />}</Tile>}
        title={<bdi>{name}</bdi>}
        // A name that says what it is about already does not say it twice.
        detail={about(request) === name ? long : `${about(request)} · ${long}`}
        end={<Play className="size-5 shrink-0 fill-current text-primary" aria-hidden />}
        onClick={start}
      />
      <Menu>
        <MenuTrigger ref={trigger} className="icon-btn" aria-label={t("testOptions", { name })}>
          <EllipsisVertical aria-hidden />
        </MenuTrigger>
        <AppMenuContent
          align="end"
          className="w-44 rounded-3xl p-2"
          // «تعديل» opens a screen without this button. The next thing to focus there is the name, and a phone would
          // open its keyboard over the screen: the way back takes the focus instead.
          finalFocus={() =>
            trigger.current ??
            document.querySelector<HTMLElement>("dialog:modal .sheet-head > button")
          }
        >
          <AppMenuItem className="min-h-11 gap-3 rounded-2xl px-3 text-base" onSelect={edit}>
            <Pencil aria-hidden />
            {t("editTest")}
          </AppMenuItem>
          <AppMenuItem
            className="min-h-11 gap-3 rounded-2xl px-3 text-base text-destructive"
            onSelect={remove}
          >
            <Trash2 aria-hidden />
            {t("deleteTest")}
          </AppMenuItem>
        </AppMenuContent>
      </Menu>
    </div>
  );
}

function Results({
  hifz: { record, today },
  words,
  show,
}: {
  hifz: Hifz;
  words: Words;
  show: (test: Test) => void;
}) {
  const { t, n } = words;
  const [all, setAll] = useState(false);
  const tests = all ? record.tests : record.tests.slice(0, FIRST_RESULTS);
  return (
    <Section
      title={t("history")}
      action={
        record.tests.length > FIRST_RESULTS && (
          <button
            type="button"
            className="hifz-quiet"
            aria-expanded={all}
            onClick={() => setAll(!all)}
          >
            {t(all ? "showLess" : "showAll")}
          </button>
        )
      }
    >
      {tests.length ? (
        <Rows>
          {tests.map((test) => (
            <Row
              key={test.at}
              start={
                !record.plan.quiet && (
                  <span className="hifz-score" data-strength={worth(test.score)}>
                    {formatNumber(test.score)}
                  </span>
                )
              }
              title={<bdi>{words.test(test)}</bdi>}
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
  );
}

/**
 * One tap for a test without any choice, those made from the record, those the reader put together, then the rest and
 * what came of the earlier ones.
 */
export function Tests({
  catalog,
  hifz,
  weak,
  start,
  build,
  edit,
  review,
  similar,
  add,
  show,
}: {
  catalog: Catalog;
  hifz: Hifz;
  /** Ayahs in the drill of the weak spots. */
  weak: number;
  start: (setup: Setup) => void;
  /** Opens the builder, for an [exam] or any other test. */
  build: (exam?: boolean) => void;
  edit: (test: SavedTest) => void;
  review: () => void;
  /** Opens «متشابهات محفوظي», for a reader who memorized something. */
  similar?: () => void;
  /** Opens what is memorized: without any there is nothing to test. */
  add: () => void;
  show: (test: Test) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const { record, send } = hifz;
  const [removing, setRemoving] = useState<SavedTest>();
  if (!record.units.length)
    return (
      <div className="hifz-tests">
        <div className="hifz-card space-y-3">
          <p className="font-semibold">{t("testNeedsKnown")}</p>
          <button type="button" className="primary-btn hifz-main w-full" onClick={add}>
            {t("addKnown")}
          </button>
        </div>
        <Results hifz={hifz} words={words} show={show} />
      </div>
    );
  return (
    <div className="hifz-tests">
      <div>
        <div className="hifz-split">
          <button type="button" className="hifz-quick" onClick={() => start(quickTest(words))}>
            <span aria-hidden>
              <Play className="size-7 fill-current" />
            </span>
            <span className="min-w-0 flex-1">
              <span className="block text-2xl leading-snug font-bold">{t("quickStart")}</span>
              <span className="block opacity-85">{t("testHint.quick")}</span>
            </span>
          </button>
          <button
            type="button"
            className="hifz-customize"
            aria-label={t("customize")}
            title={t("customize")}
            onClick={() => build()}
          >
            <SlidersHorizontal className="size-6" aria-hidden />
          </button>
        </div>
        <Suggestions hifz={hifz} words={words} start={start} />
      </div>
      <div>
        <Section title={t("myTests")}>
          <Rows>
            {record.saved.map((test) => (
              <Saved
                key={test.id}
                test={test}
                words={words}
                start={() => start(savedTest(test))}
                edit={() => edit(test)}
                remove={() => setRemoving(test)}
              />
            ))}
            <Row
              start={
                <Tile>
                  <Plus />
                </Tile>
              }
              title={t("newTest")}
              detail={t("newTestHint")}
              end={<Lead />}
              onClick={() => build()}
            />
          </Rows>
        </Section>
        <Section title={t("otherTests")}>
          <Rows>
            <Row
              start={
                <Tile>
                  <Medal />
                </Tile>
              }
              title={t("test.exam")}
              detail={t("testHint.exam")}
              end={<Lead />}
              onClick={() => build(true)}
            />
            {similar && (
              <Row
                start={
                  <Tile>
                    <Layers2 />
                  </Tile>
                }
                title={t("screen.similar")}
                detail={t("similarHint")}
                end={<Lead />}
                onClick={similar}
              />
            )}
            <Row
              start={
                <Tile>
                  <RotateCcw />
                </Tile>
              }
              title={t("test.weak")}
              detail={t(weak ? "testHint.weak" : "noWeak")}
              end={
                <>
                  {weak > 0 && !record.plan.quiet && (
                    <span className="hifz-when" data-strength="weak">
                      {t("ayahCount", n(weak))}
                    </span>
                  )}
                  <Lead />
                </>
              }
              onClick={review}
            />
          </Rows>
        </Section>
        <Results hifz={hifz} words={words} show={show} />
      </div>
      {removing && (
        <Sheet
          title={t("deletingTest", { name: removing.name })}
          onClose={() => setRemoving(undefined)}
        >
          <div className="space-y-4 p-5">
            <p>{t("deletingHint")}</p>
            <div className="flex justify-end gap-2">
              <button type="button" className="pill" onClick={() => setRemoving(undefined)}>
                {t("cancel")}
              </button>
              <button
                type="button"
                className="pill text-destructive"
                onClick={() => {
                  send({ type: "unsave", id: removing.id });
                  setRemoving(undefined);
                }}
              >
                {t("deleteTest")}
              </button>
            </div>
          </div>
        </Sheet>
      )}
    </div>
  );
}
