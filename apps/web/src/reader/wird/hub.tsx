import { Bell, Pause, SlidersHorizontal } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { wirdSurahPage } from "@/lib/quran";
import type { HifzOffer, Plan } from "../hifz/model";
import { Lead, Lines, Rows } from "../hifz/parts";
import { remindersOffered } from "../reminders/present";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import { sidewaysQuery, useMedia } from "../window-shape";
import { Custom } from "./custom";
import { Detail } from "./detail";
import { GoalEdit, KhatmaEdit, SurahEdit } from "./edit";
import { Gallery, GalleryGoal, HifzPreview, offersOf, Preview } from "./gallery";
import { ByHand } from "./hand";
import { type Command, type Offer, offerNow, type PlanCommand, type Which } from "./model";
import { Halves, icons, keyOf, mainOf, Tabs, wirdsOf } from "./parts";
import { Progress } from "./progress";
import { useWird } from "./store";
import { AddWird, Today } from "./today";
import { goalOf, goalSummary, useWirdWords } from "./words";
import "../plan.css";
import "./wird.css";

type Tab = "today" | "progress";
type Screen =
  | { at: "home" }
  /** All about one of the wirds. */
  | { at: "wird"; which: Which }
  /** The wirds to begin, for a reader who has one already: without any, they are the home itself. */
  | { at: "gallery" }
  | { at: "memorize"; template: HifzOffer["template"] }
  | { at: "goal"; start?: Plan }
  /** One of them, a new khatma from the page [start]. */
  | { at: "preview"; template: Offer["template"]; start?: number }
  /** A wird made by hand, from what an offer has. */
  | { at: "custom"; start?: PlanCommand }
  | { at: "hand"; tafsir: boolean; pages: boolean }
  | { at: "pause" }
  | { at: "wirds" }
  | { at: "edit"; which: Which };

/**
 * «وردي»: the reader's daily portions of reading, of the khatma and of tafsir, how today stands and how they went, in
 * one sheet over the reader as «حفظي» is (hifz/hub.tsx). It shows what shared/core works out of the record and sends
 * it commands (store.ts); the reading itself is counted on the mushaf (count.ts).
 */
export function WirdSheet({
  catalog,
  onClose,
  onRead,
  onHifz,
  onReminders,
  onBack,
  first,
  page,
}: {
  catalog: Catalog;
  /** The page being read, where a new khatma can start. */
  page: number;
  onClose: () => void;
  /** «تابع القراءة»: back to the page, or to [page]; or to the tafsir, whose time counts for its own wird. */
  onRead: (page?: number, tafsir?: boolean) => void;
  onHifz: () => void;
  onReminders: () => void;
  /** Opened from its row in Settings, on what the wirds ask: the way back there, which a saved change takes too. */
  onBack?: () => void;
  /** The section it opens on. With one it is «وردي» itself from the start, and [onBack] leads out of it at any time. */
  first?: Tab;
}) {
  const wird = useWird();
  const { record, on, khatma, today, book, send } = wird;
  const words = useWirdWords();
  const { t } = words;
  const goal = useTranslations("Hifz")("goal");
  const back = useTranslations("Navigation")("back");
  const reminders = useTranslations("Reminders");
  const wirds = wirdsOf(record);
  const [tab, setTab] = useState<Tab>(first ?? "today");
  /** The day looked at, unless it is today, which is another one after midnight. */
  const [day, setDay] = useState<number>();
  /** The screens on the way to the one shown, which is the last. */
  const [way, setWay] = useState<Screen[]>([
    { at: onBack && !first && wirds.length ? "wirds" : "home" } as Screen,
  ]);
  const screen = way.at(-1) ?? { at: "home" };
  const go = (to: Screen) => setWay([...way, to]);
  // Until «وردي» itself was shown, a wird begun from Settings for one: from then on it is the hub as always.
  const [editing, setEditing] = useState(onBack !== undefined && !first);
  const home = () => {
    setEditing(false);
    setWay([{ at: "home" }]);
  };
  const body = useRef<HTMLDivElement>(null);
  const sideways = useMedia(sidewaysQuery);
  // Where the halves of a screen are beside each other (wird.css), with a little over for the edges of the sheet.
  const wide = useMedia("(min-width: 52rem)");
  const [bar, setBar] = useState<HTMLElement | null>(null);
  // With nothing to look back at there are no tabs, and the way out of «تقدّمي» would be gone.
  const begun = book.begun();
  const shown = begun ? tab : "today";
  const place = `${way.length}-${screen.at}-${shown}`;
  // biome-ignore lint/correctness/useExhaustiveDependencies: the place is what changed, not what is read.
  useEffect(() => {
    body.current?.scrollTo(0, 0);
  }, [place]);
  const main = mainOf(on);
  const begin = (command: Command) => {
    if (!send(command)) return;
    setTab("today");
    home();
  };
  const pagesFirst = main?.pages === true;
  /** Back to the page the wird goes on from, for those that have one, or to the tafsir. */
  const goOn = ({ kind, surah }: Which) =>
    onRead(
      surah
        ? wirdSurahPage(book, surah, today)
        : kind === "khatma" && khatma?.finished === null
          ? khatma.next
          : undefined,
      kind === "tafsir",
    );
  const leave =
    way.length > 1 ? () => setWay(way.slice(0, -1)) : editing || first ? onBack : undefined;
  const saved = editing && onBack ? onBack : home;
  const title =
    screen.at === "goal"
      ? goal
      : screen.at === "hand"
        ? t(screen.tafsir ? "handTafsir" : "handTitle")
        : screen.at === "pause"
          ? t("pause")
          : screen.at === "wirds"
            ? t("edit")
            : screen.at === "gallery" || screen.at === "preview" || screen.at === "memorize"
              ? t("add")
              : screen.at === "custom"
                ? t("custom")
                : screen.at === "wird"
                  ? words.name(screen.which)
                  : screen.at === "edit"
                    ? screen.which.kind === "surah"
                      ? words.name(screen.which)
                      : t(`editKind.${screen.which.kind}`)
                    : t("title");
  const gallery = (
    <Gallery
      wird={wird}
      words={words}
      pick={(offer) => go({ at: "preview", template: offer.template })}
      edit={(which) => go({ at: "edit", which })}
      openHifz={onHifz}
      pickHifz={({ set, template }) => go(set ? { at: "goal" } : { at: "memorize", template })}
      custom={() => go({ at: "custom" })}
    />
  );
  const offer =
    screen.at === "preview"
      ? offerNow(offersOf(book, today), screen.template, screen.start)
      : undefined;
  const edited = screen.at === "edit" ? screen.which : null;
  return (
    <Sheet
      title={title}
      size="full"
      bodyRef={body}
      onClose={onClose}
      back={leave && { label: back, onBack: leave }}
      actions={
        <>
          {sideways && <div ref={setBar} className="wird-bar-tabs" />}
          {screen.at === "home" && wirds.length > 0 && (
            <>
              <button
                type="button"
                className="icon-btn"
                aria-label={t("pause")}
                onClick={() => go({ at: "pause" })}
              >
                <Pause aria-hidden />
              </button>
              <button
                type="button"
                className="icon-btn"
                aria-label={t("edit")}
                onClick={() => go({ at: "wirds" })}
              >
                <SlidersHorizontal aria-hidden />
              </button>
            </>
          )}
        </>
      }
    >
      <div className="wird @container" data-screen={screen.at}>
        {screen.at === "home" && (
          <>
            {begun && (
              <Tabs bar={bar}>
                <Segmented
                  label={t("title")}
                  className="plan-tabs"
                  value={tab}
                  choices={(["today", "progress"] as const).map((value) => ({
                    value,
                    label: t(`tab.${value}`),
                  }))}
                  onChange={setTab}
                />
              </Tabs>
            )}
            {shown === "today" && !wirds.length ? (
              <>
                <div className="wird-welcome mt-2 text-center">
                  <h3 className="text-3xl leading-tight font-bold">{t("startTitle")}</h3>
                  <p className="mt-1 text-muted-foreground">{t("startHint")}</p>
                </div>
                {gallery}
              </>
            ) : shown === "today" ? (
              <Today
                wird={wird}
                beside={sideways || wide}
                words={words}
                day={day ?? today}
                pick={(next) => setDay(next === today ? undefined : next)}
                open={(which) => go({ at: "wird", which })}
                goOn={goOn}
                addWird={() => go({ at: "gallery" })}
                openHifz={onHifz}
                again={() => go({ at: "custom" })}
                byHand={() =>
                  go({ at: "hand", tafsir: main?.kind === "tafsir", pages: pagesFirst })
                }
              />
            ) : (
              <Progress wird={wird} words={words} sideways={sideways} />
            )}
          </>
        )}
        {(screen.at === "gallery" || (screen.at === "preview" && !offer)) && gallery}
        {screen.at === "preview" && offer && (
          <Preview
            offer={offer}
            wird={wird}
            words={words}
            page={page}
            // Kept on the way to «تخصيص» and back.
            startAt={(start) => setWay([...way.slice(0, -1), { ...screen, start }])}
            begin={() => begin(offer.command)}
            customize={() => go({ at: "custom", start: offer.command })}
          />
        )}
        {screen.at === "memorize" && (
          <HifzPreview
            catalog={catalog}
            words={words}
            template={screen.template}
            missing={gallery}
            customize={(start) => go({ at: "goal", start })}
            done={onHifz}
          />
        )}
        {screen.at === "wird" && (
          <Detail
            which={screen.which}
            wird={wird}
            words={words}
            goOn={goOn}
            add={(kind) =>
              go({
                at: "hand",
                tafsir: kind === "tafsir",
                pages: kind === "khatma" || goalOf(record, screen.which)?.unit === "pages",
              })
            }
            edit={() => go({ at: "edit", which: screen.which })}
          />
        )}
        {screen.at === "goal" && (
          <GalleryGoal catalog={catalog} start={screen.start} done={onHifz} />
        )}
        {screen.at === "custom" && (
          <Custom wird={wird} words={words} start={screen.start} done={home} bar={bar} />
        )}
        {screen.at === "hand" && (
          <ByHand
            wird={wird}
            tafsir={screen.tafsir}
            pages={screen.pages}
            words={words}
            done={home}
          />
        )}
        {screen.at === "pause" && (
          <Halves
            form
            first={<p className="px-1 text-muted-foreground">{t("pauseHint")}</p>}
            second={
              <>
                <Rows>
                  {(
                    [
                      ["today", 1],
                      ["three", 3],
                      ["week", 7],
                      ["open", null],
                    ] as const
                  ).map(([name, days]) => (
                    <button
                      key={name}
                      type="button"
                      className="wird-row"
                      onClick={() => {
                        if (!send({ type: "pause", days })) return;
                        setTab("today");
                        home();
                      }}
                    >
                      <Lines
                        title={t(`pauseFor.${name}`)}
                        detail={
                          days === null
                            ? t("backAny")
                            : days === 1
                              ? t("backTomorrow")
                              : t("backOn", { day: words.day(today + days, today) })
                        }
                      />
                      <Lead />
                    </button>
                  ))}
                </Rows>
                {on.paused && (
                  <button
                    type="button"
                    className="primary-btn wird-main"
                    onClick={() => {
                      if (send({ type: "resume" })) home();
                    }}
                  >
                    {t("resume")}
                  </button>
                )}
              </>
            }
          />
        )}
        {screen.at === "wirds" && (
          <div className="wird-form">
            <Rows>
              {wirds.map((which) => {
                const Icon = icons[which.kind];
                return (
                  <button
                    key={keyOf(which)}
                    type="button"
                    className="wird-row"
                    onClick={() => go({ at: "edit", which })}
                  >
                    <span className="wird-tile">
                      <Icon aria-hidden />
                    </span>
                    <Lines
                      title={words.name(which)}
                      detail={
                        which.kind === "khatma"
                          ? khatma &&
                            (khatma.read
                              ? words.progress({
                                  value: khatma.read,
                                  target: khatma.pages,
                                  pages: true,
                                })
                              : words.notBegun(words.amount(khatma.pages, true)))
                          : goalSummary(record, which, words)
                      }
                    />
                    <Lead />
                  </button>
                );
              })}
              <AddWird words={words} open={() => go({ at: "gallery" })} />
            </Rows>
            {remindersOffered && (
              <Rows>
                <button type="button" className="wird-row" onClick={onReminders}>
                  <span className="wird-tile">
                    <Bell aria-hidden />
                  </span>
                  <Lines title={reminders("wird")} detail={reminders("wirdHint")} />
                  <Lead />
                </button>
              </Rows>
            )}
          </div>
        )}
        {edited?.kind === "khatma" ? (
          <KhatmaEdit wird={wird} words={words} done={saved} />
        ) : edited?.kind === "surah" ? (
          <SurahEdit surah={edited.surah ?? undefined} wird={wird} words={words} done={saved} />
        ) : (
          edited && <GoalEdit kind={edited.kind} wird={wird} words={words} done={saved} />
        )}
      </div>
    </Sheet>
  );
}
