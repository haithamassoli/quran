import { Check } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import { FocusDot } from "./dot";
import { chooseFocus, focusStore } from "./focus";
import { supportsColour } from "./fonts";
import type { Focus } from "./layout";
import { wordsOn } from "./words";

const madds: Focus[] = ["madds", "normal", "permitted", "connected", "necessary"];
const others: Focus[] = ["ghunnah", "qalqalah", "heavy", "silent"];

/** What a line under the name adds: the counts of a madd, or what the colour leaves out. */
const details = {
  normal: "normalDetail",
  permitted: "permittedDetail",
  connected: "connectedDetail",
  necessary: "necessaryDetail",
  heavy: "heavyDetail",
} as const;

/**
 * «مفتاح ألوان التجويد»: what each colour of the tajweed mushaf marks, and the choice of the one the page keeps
 * (native `TajweedKeySheet`). Opened from the palette beside the mode while the tajweed mushaf shows. A row chosen
 * applies and closes the sheet, as a mode does in «القراءة والعرض», so that the page shows it at once. The madds stand
 * beside the other rules on a phone on its side (reader.css `.display-columns`).
 *
 * @param pages the page on screen, or the two facing ones, whose words the rows count.
 */
export function TajweedKey({ pages, onClose }: { pages: number[]; onClose: () => void }) {
  const t = useTranslations("Tajweed");
  const [first = 1, last] = pages;
  const [words, setWords] = useState<Awaited<ReturnType<typeof wordsOn>>>();
  useEffect(() => {
    let live = true;
    // Without the numbers the rows still name the colours and choose one.
    wordsOn(last ? [first, last] : [first]).then(
      (counted) => live && setWords(counted),
      () => {},
    );
    return () => {
      live = false;
    };
  }, [first, last]);
  const choices = useRef<HTMLDivElement>(null);
  useEffect(() => {
    // On a phone on its side the last madds start under the edge of the sheet.
    choices.current?.querySelector('[aria-pressed="true"]')?.scrollIntoView({ block: "nearest" });
  }, []);
  const rows = (focuses: Focus[]) => (
    <Rows
      focuses={focuses}
      words={words}
      choose={(focus) => {
        onClose();
        chooseFocus(focus);
      }}
    />
  );
  return (
    <Sheet title={t("key")} beside="left" onClose={onClose}>
      <div ref={choices} className="display-columns p-4">
        <div className="grid content-start gap-3">
          {rows(["all"])}
          {rows(madds)}
        </div>
        <div className="grid content-start gap-3">
          {rows(others)}
          <div className="grid gap-2 px-1 text-muted-foreground text-sm leading-6">
            {words && (
              <p>
                {last
                  ? t("onPages", { first: formatNumber(first), last: formatNumber(last) })
                  : t("onPage", { page: formatNumber(first) })}
              </p>
            )}
            {!supportsColour() && <p className="text-foreground">{t("unsupported")}</p>}
            <p>{t("source")}</p>
          </div>
        </div>
      </div>
    </Sheet>
  );
}

/** Choices that go together, as the rows of one group. */
function Rows({
  focuses,
  words,
  choose,
}: {
  focuses: Focus[];
  words?: Partial<Record<Focus, number>>;
  choose: (focus: Focus) => void;
}) {
  const t = useTranslations("Tajweed");
  const selected = useSyncExternalStore(focusStore.subscribe, focusStore.snapshot);
  return (
    <div className="grid gap-0.5">
      {focuses.map((focus) => {
        const detail = focus in details ? details[focus as keyof typeof details] : undefined;
        const count = words?.[focus];
        return (
          <button
            key={focus}
            type="button"
            className="display-row mode-row flex min-h-14 scroll-mb-12 items-center gap-3 bg-card px-4 py-1.5 text-start"
            aria-pressed={focus === selected}
            onClick={() => choose(focus)}
          >
            <FocusDot focus={focus} />
            <span className="min-w-0 flex-1">
              {t(focus)}{" "}
              {detail && <small className="block text-muted-foreground">{t(detail)}</small>}
            </span>
            {count !== undefined && (
              <small className="shrink-0 text-muted-foreground">
                {t("words", { count, formatted: formatNumber(count) })}
              </small>
            )}
            {/* The others keep the room of the check, so their numbers line up with it. */}
            <span className="size-5 shrink-0">
              {focus === selected && <Check aria-hidden="true" className="size-5" />}
            </span>
          </button>
        );
      })}
    </div>
  );
}
