import { BookMarked, BookOpen, FileText, Pause, Plus, SlidersHorizontal, Star } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import { GoalEdit, KhatmaEdit } from "./edit";
import { ByHand } from "./hand";
import type { Command, Kind, Progress as Period } from "./model";
import { Lead, wirdsOf } from "./parts";
import { Progress } from "./progress";
import { Ring } from "./ring";
import { useWird } from "./store";
import { Today } from "./today";
import { goalOf, goalSummary, useWirdWords } from "./words";
import "./wird.css";

type Tab = "today" | "progress";
type Screen =
  | { at: "home" }
  | { at: "start" }
  | { at: "hand"; tafsir: boolean; pages: boolean }
  | { at: "pause" }
  | { at: "wirds" }
  | { at: "edit"; kind: Kind };

const choices = [
  { kind: "reading", icon: BookOpen },
  { kind: "khatma", icon: BookMarked },
  { kind: "tafsir", icon: FileText },
  { kind: "hifz", icon: Star },
] as const;

/**
 * «وردي»: the reader's daily portions of reading, of the khatma and of tafsir, how today stands and how they went, in
 * one sheet over the reader as «حفظي» is (hifz/hub.tsx). It shows what shared/core works out of the record and sends
 * it commands (store.ts); the reading itself is counted on the mushaf (count.ts).
 */
export function WirdSheet({
  onClose,
  onRead,
  onHifz,
  onBack,
}: {
  onClose: () => void;
  /** «تابع القراءة»: back to the page, or to [page]; or to the tafsir, whose time counts for its own wird. */
  onRead: (page?: number, tafsir?: boolean) => void;
  onHifz: () => void;
  /** Opened from its row in Settings, on what the wirds ask: the way back there, which a saved change takes too. */
  onBack?: () => void;
}) {
  const wird = useWird();
  const { record, on, today, book, send } = wird;
  const words = useWirdWords();
  const { t } = words;
  const back = useTranslations("Navigation")("back");
  const wirds = wirdsOf(record);
  const [tab, setTab] = useState<Tab>("today");
  const [screen, go] = useState<Screen>({
    at: !wirds.length ? "start" : onBack ? "wirds" : "home",
  });
  // Until «وردي» itself was shown, a wird begun from Settings for one: from then on it is the hub as always.
  const [editing, setEditing] = useState(onBack !== undefined);
  const home = () => {
    setEditing(false);
    go({ at: "home" });
  };
  const body = useRef<HTMLDivElement>(null);
  const place = `${screen.at}-${tab}`;
  // biome-ignore lint/correctness/useExhaustiveDependencies: the place is what changed, not what is read.
  useEffect(() => {
    body.current?.scrollTo(0, 0);
  }, [place]);
  const main = on.stands[0];
  const week = main ? (JSON.parse(book.progress(main.kind, "week", 0, today)) as Period) : null;
  const begin = (kind: (typeof choices)[number]["kind"]) => {
    if (kind === "hifz") return onHifz();
    const command: Command =
      kind === "khatma"
        ? { type: "khatma", plan: { end: today + 29 }, from: today, at: 1 }
        : {
            type: "goal",
            kind,
            unit: "minutes",
            amounts: Array(7).fill(kind === "tafsir" ? 10 : 15),
          };
    if (send(command)) {
      setTab("today");
      home();
    }
  };
  const pagesFirst = main?.pages === true;
  const up =
    screen.at === "home" || (screen.at === "start" && !wirds.length)
      ? undefined
      : screen.at === "edit" || (editing && screen.at === "start")
        ? { at: "wirds" as const }
        : { at: "home" as const };
  const leave = editing && (screen.at === "wirds" || !up) ? onBack : up && (() => go(up));
  const saved = editing && onBack ? onBack : home;
  const title =
    screen.at === "hand"
      ? t(screen.tafsir ? "handTafsir" : "handTitle")
      : screen.at === "pause"
        ? t("pause")
        : screen.at === "wirds"
          ? t("edit")
          : screen.at === "edit"
            ? t(`editKind.${screen.kind}`)
            : t("title");
  const missing = choices.filter(({ kind }) => kind === "hifz" || !wirds.includes(kind));
  return (
    <Sheet
      title={title}
      size="full"
      bodyRef={body}
      onClose={onClose}
      back={leave && { label: back, onBack: leave }}
      actions={
        screen.at === "home" && (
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
        )
      }
    >
      <div className="wird @container" data-screen={screen.at}>
        {screen.at === "home" && (
          <>
            <Segmented
              label={t("title")}
              className="wird-tabs"
              value={tab}
              choices={(["today", "progress"] as const).map((value) => ({
                value,
                label: t(`tab.${value}`),
              }))}
              onChange={setTab}
            />
            {tab === "today" ? (
              <Today
                wird={wird}
                week={week}
                words={words}
                add={(kind) =>
                  go({
                    at: "hand",
                    tafsir: kind === "tafsir",
                    pages: kind === "khatma" || pagesFirst,
                  })
                }
                openHifz={onHifz}
                readOn={onRead}
                byHand={() =>
                  go({ at: "hand", tafsir: main?.kind === "tafsir", pages: pagesFirst })
                }
              />
            ) : (
              <Progress wird={wird} main={main?.kind} words={words} />
            )}
          </>
        )}
        {screen.at === "start" && (
          <div className="wird-form pb-4">
            {!wirds.length && (
              <>
                <Ring share={0.8} size={112} stroke={10} wavy className="mx-auto mt-2" />
                <h3 className="text-center text-3xl leading-tight font-bold">{t("startTitle")}</h3>
                <p className="mb-3 text-center text-muted-foreground">{t("startHint")}</p>
              </>
            )}
            <div className="flex flex-col gap-2">
              {missing.map(({ kind, icon: Icon }) => (
                <button key={kind} type="button" className="wird-door" onClick={() => begin(kind)}>
                  <span className="wird-tile">
                    <Icon aria-hidden />
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block font-semibold">{t(`kind.${kind}`)}</span>
                    <span className="block text-sm text-muted-foreground">
                      {t(`startChoice.${kind}`)}
                    </span>
                  </span>
                  <Lead />
                </button>
              ))}
            </div>
            <p className="mt-3 text-center text-sm text-muted-foreground">{t("startLater")}</p>
          </div>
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
          <div className="wird-form">
            <p className="px-1 text-muted-foreground">{t("pauseHint")}</p>
            <div className="wird-rows">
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
                  <span className="min-w-0 flex-1">
                    <span className="block font-semibold">{t(`pauseFor.${name}`)}</span>
                    <span className="block text-sm text-muted-foreground">
                      {days === null
                        ? t("backAny")
                        : days === 1
                          ? t("backTomorrow")
                          : t("backOn", { day: words.day(today + days) })}
                    </span>
                  </span>
                  <Lead />
                </button>
              ))}
            </div>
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
          </div>
        )}
        {screen.at === "wirds" && (
          <div className="wird-form">
            <div className="wird-rows">
              {wirds.map((kind) => (
                <button
                  key={kind}
                  type="button"
                  className="wird-row"
                  onClick={() => go({ at: "edit", kind })}
                >
                  <span className="min-w-0 flex-1">
                    <span className="block font-semibold">{t(`editKind.${kind}`)}</span>
                    <span className="block text-sm text-muted-foreground">
                      {kind === "khatma"
                        ? wird.khatma &&
                          t("progressOf", {
                            value: formatNumber(wird.khatma.read),
                            target: words.amountAfter(wird.khatma.pages, true),
                          })
                        : goalSummary(goalOf(record, kind), words)}
                    </span>
                  </span>
                  <Lead />
                </button>
              ))}
            </div>
            {missing.length > 1 && (
              <button
                type="button"
                className="pill tonal wird-main"
                onClick={() => go({ at: "start" })}
              >
                <Plus aria-hidden className="size-5" />
                {t("addMore")}
              </button>
            )}
          </div>
        )}
        {screen.at === "edit" &&
          (screen.kind === "khatma" ? (
            <KhatmaEdit wird={wird} words={words} done={saved} />
          ) : (
            <GoalEdit kind={screen.kind} wird={wird} words={words} done={saved} />
          ))}
      </div>
    </Sheet>
  );
}
