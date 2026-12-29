/**
 * «جولة في التطبيق», shown over the reader on the first visit and again from Settings. A split point of its own
 * (features.ts), so the first load of the reader does not carry it for the visits that never show it.
 *
 * Six pages picture what the reader does; nothing on them reacts to a touch, they only swipe, but for the welcome's way
 * into an account. The last page sets
 * the display preferences a new reader cares about first, the same ones as Settings. «تخطَّ» on the welcome goes
 * straight to it, so the theme is still chosen before the first page. The pictures copy the reader's surfaces with
 * abstract lines for the text, so the tour needs no mushaf data.
 */
import {
  Bookmark,
  BookOpen,
  BookOpenText,
  Check,
  Eye,
  Hand,
  Mic,
  Pause,
  Plus,
  Search,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useId, useRef, useState } from "react";
import { hasAccount, server } from "@/account/present";
import { counted, formatNumber } from "@/lib/format";
import { MotionChoice } from "./motion-choice";
import { OrnamentsChoice } from "./ornaments/choice";
import type { Preferences } from "./settings";
import { dots, letters } from "./share/logo";
import { Sheet } from "./sheet";
import { SwitchRow } from "./switch-row";
import { ThemeChoice } from "./theme-choice";
import { useCoarsePointer } from "./tip";
import { Ring } from "./wird/ring";
import "./wird/wird.css";

const pages = ["welcome", "read", "study", "wird", "memorize", "listen", "setup"] as const;
type Page = (typeof pages)[number];
const SETUP = pages.indexOf("setup");

export function Tour({
  onClose,
  onSignIn,
  preferences,
  replay = false,
}: {
  onClose: () => void;
  /** Ends the tour on the section of the account. A replay has none: it comes from Settings, where the account is. */
  onSignIn?: () => void;
  preferences: Preferences;
  replay?: boolean;
}) {
  const t = useTranslations("Reader");
  const [step, set] = useState(0);
  const start = useRef<{ x: number; y: number }>(undefined);
  const body = useRef<HTMLDivElement>(null);
  const page = pages[step] ?? "welcome";
  const last = step === pages.length - 1;
  const position = t("tourStep", {
    step: formatNumber(step + 1),
    count: formatNumber(pages.length),
  });
  // A short window scrolls the sheet to reach the buttons: each page starts again at its picture or its heading.
  // biome-ignore lint/correctness/useExhaustiveDependencies: the step is what changes the page to scroll back to.
  useEffect(() => {
    body.current?.scrollTo({ top: 0 });
  }, [step]);
  return (
    <Sheet title={t("tour")} onClose={onClose} bodyRef={body}>
      {/* On a phone on its side the picture (or the setup's heading) and the rest are side by side (reader.css), so
          the buttons stay in sight; upright, `.tour-copy` is not a box of its own. */}
      <div
        className="tour grid gap-5 p-5 text-center"
        onTouchStart={(e) => {
          // The row of themes scrolls sideways itself: a swipe that begins on it turns no page.
          const scrolls = e.target instanceof Element && e.target.closest(".ornaments-choice");
          start.current = scrolls
            ? undefined
            : { x: e.touches[0]?.clientX ?? 0, y: e.touches[0]?.clientY ?? 0 };
        }}
        onTouchEnd={(e) => {
          // The page reads right to left: a swipe to the right brings the next page in from the left. A mostly
          // vertical move scrolls the sheet and turns nothing.
          if (!start.current) return;
          const dx = (e.changedTouches[0]?.clientX ?? 0) - start.current.x;
          const dy = (e.changedTouches[0]?.clientY ?? 0) - start.current.y;
          if (Math.abs(dx) < 65 || Math.abs(dx) < Math.abs(dy) * 1.5) return;
          if (dx > 0 && !last) set(step + 1);
          if (dx < 0 && step) set(step - 1);
        }}
      >
        {/* The focus stays on «التالي», which does not change: the new page is announced instead. */}
        <p className="sr-only" aria-live="polite">
          {`${position} · ${t(page === "setup" ? "setupTitle" : `${page}Title`)}`}
        </p>
        {page === "setup" ? (
          <Setup preferences={preferences} />
        ) : (
          <div className="tour-picture flex h-72 items-center justify-center" aria-hidden="true">
            <Scene page={page} />
          </div>
        )}
        <div className="tour-copy">
          {page !== "setup" && (
            <>
              <h3 className="text-2xl font-bold text-balance">{t(`${page}Title`)}</h3>
              <p className="min-h-24 leading-8 text-pretty text-muted-foreground">
                {t(`${page}Text`)}
              </p>
              {page === "welcome" && onSignIn && server && !hasAccount() && (
                <button
                  type="button"
                  className="pill self-center justify-self-center"
                  onClick={onSignIn}
                >
                  {t("tourAccount")}
                </button>
              )}
            </>
          )}
          <div
            className="flex items-center justify-center gap-1.5"
            role="img"
            aria-label={position}
          >
            {pages.map((name, i) => (
              <span
                key={name}
                className={`h-2 rounded-full transition-all ${step === i ? "w-6 bg-primary" : "w-2 bg-border"}`}
              />
            ))}
          </div>
          <div className="flex justify-between">
            {step === 0 ? (
              <button type="button" className="pill" onClick={() => set(SETUP)}>
                {t("skip")}
              </button>
            ) : (
              <button type="button" className="pill" onClick={() => set(step - 1)}>
                {t("back")}
              </button>
            )}
            <button
              type="button"
              className="primary-btn"
              onClick={() => (last ? onClose() : set(step + 1))}
            >
              {last && !replay && <BookOpen aria-hidden="true" />}
              {t(last ? (replay ? "finish" : "open") : step ? "forward" : "begin")}
            </button>
          </div>
        </div>
      </div>
    </Sheet>
  );
}

/** The theme, its colours, the page motion and the screen lock, written to the same preferences as Settings. */
function Setup({ preferences }: { preferences: Preferences }) {
  const t = useTranslations();
  const { prefs, toggle, failed } = preferences;
  return (
    <div className="tour-setup grid min-w-0 grid-cols-1 gap-4">
      <div className="grid gap-1">
        <h3 className="text-2xl font-bold text-balance">{t("Reader.setupTitle")}</h3>
        <p className="leading-8 text-muted-foreground">{t("Reader.setupText")}</p>
      </div>
      <div className="settings settings-group">
        <fieldset className="settings-row column">
          <legend className="sr-only">{t("Header.theme")}</legend>
          <span aria-hidden="true">{t("Header.theme")}</span>
          <ThemeChoice />
        </fieldset>
        {/* A fieldset is never narrower than its content: the strip would widen the page instead of scrolling. */}
        <fieldset className="settings-row column min-w-0">
          <legend className="sr-only">{t("Reader.ornaments")}</legend>
          <span aria-hidden="true">{t("Reader.ornaments")}</span>
          <OrnamentsChoice preferences={preferences} row />
        </fieldset>
        <fieldset className="settings-row column">
          <legend className="sr-only">{t("Reader.direction")}</legend>
          <span aria-hidden="true">{t("Reader.direction")}</span>
          <MotionChoice preferences={preferences} />
        </fieldset>
        <SwitchRow
          title={t("Reader.wake")}
          summary={t("ScrollNav.wakeSummary")}
          checked={prefs.wake}
          onChange={() => toggle("wake")}
        />
        {prefs.wake && failed && (
          <p role="alert" className="settings-row text-destructive text-sm">
            {t("Reader.wakeError")}
          </p>
        )}
      </div>
    </div>
  );
}

function Scene({ page }: { page: Exclude<Page, "setup"> }) {
  switch (page) {
    case "welcome":
      return <Welcome />;
    case "read":
      return <Read />;
    case "study":
      return <Study />;
    case "wird":
      return <Wird />;
    case "memorize":
      return <Memorize />;
    case "listen":
      return <Listen />;
  }
}

/** Words of the page drawn as rounded strokes, the widths in tenths of the line. */
function Lines({ rows }: { rows: number[][] }) {
  return (
    <div className="grid gap-3">
      {rows.map((row, i) => (
        // biome-ignore lint/suspicious/noArrayIndexKey: a fixed picture whose rows never move.
        <div key={i} className="flex justify-center gap-2">
          {row.map((width, j) => (
            <span
              // biome-ignore lint/suspicious/noArrayIndexKey: a fixed picture whose words never move.
              key={j}
              className="h-2.5 rounded-full bg-foreground/25"
              style={{ width: `${width * 0.6}rem` }}
            />
          ))}
        </div>
      ))}
    </div>
  );
}

function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return (
    <div className={`rounded-3xl border border-border bg-card overflow-hidden ${className}`}>
      {children}
    </div>
  );
}

/** A small raised card with an icon and two lines, the way the reader's popups look. */
function Note({
  icon,
  title,
  body,
  className,
}: {
  icon: ReactNode;
  title: string;
  body: string;
  /** Where it stands in the picture. */
  className: string;
}) {
  return (
    <div
      className={`flex items-center gap-2.5 rounded-2xl border border-border bg-popover py-2.5 ps-3 pe-4 text-start shadow-lg ${className}`}
    >
      <span className="grid size-9 place-items-center rounded-xl bg-primary-container text-primary [&_svg]:size-5">
        {icon}
      </span>
      <span className="grid leading-snug">
        <b className="text-[0.95rem]">{title}</b>
        <small className="text-muted-foreground">{body}</small>
      </span>
    </div>
  );
}

/** The eight-pointed star of two crossed squares, its points 10 from the middle. */
const STAR =
  "M10 0L7.07 2.93L7.07 7.07L2.93 7.07L0 10L-2.93 7.07L-7.07 7.07L-7.07 2.93L-10 0L-7.07 -2.93L-7.07 -7.07L-2.93 -7.07L-0 -10L2.93 -7.07L7.07 -7.07L7.07 -2.93Z";

/** The radius of a star of the pattern, and the middles of the ones that show in a tile of two by two. */
const RADIUS = 22;
const MIDDLES = [0, RADIUS * 2, RADIUS * 4];

/**
 * The star and cross of tiled walls and mushaf covers around a large star with the «آي» of the app icon, as in the app
 * (shared/ui tour/TourWelcome.kt). The pattern is laid from the middle of the picture, whatever its width, so the
 * large star always takes the place of three by three stars.
 */
function Welcome() {
  const id = useId();
  return (
    <svg className="tour-stars" aria-hidden="true">
      <pattern
        id={`${id}tiles`}
        x="50%"
        y="50%"
        width={RADIUS * 4}
        height={RADIUS * 4}
        patternUnits="userSpaceOnUse"
      >
        <rect className="cross" width="100%" height="100%" />
        {MIDDLES.flatMap((x, column) =>
          MIDDLES.map((y, row) => (
            <g
              key={`${x} ${y}`}
              transform={`translate(${x} ${y}) scale(${RADIUS / 10})`}
              data-tinted={(column + row) % 2 ? "" : undefined}
            >
              <path d={STAR} />
              <path d={STAR} transform="scale(.5)" />
            </g>
          )),
        )}
      </pattern>
      <linearGradient id={`${id}fade`} x2="0" y2="1">
        <stop offset="0" stopOpacity=".85" />
        <stop offset=".22" stopOpacity="0" />
        <stop offset=".66" stopOpacity="0" />
        <stop offset="1" />
      </linearGradient>
      <rect className="field" width="100%" height="100%" fill={`url(#${id}tiles)`} />
      <rect className="fade" width="100%" height="100%" fill={`url(#${id}fade)`} />
      <svg x="50%" y="50%" overflow="visible" aria-hidden="true">
        {/* The four stars it half covers, drawn again without the small ones that would look out from behind it. */}
        {[-1, 1].flatMap((x) =>
          [-1, 1].map((y) => (
            <path
              key={`${x} ${y}`}
              className="bare"
              d={STAR}
              transform={`translate(${x * RADIUS * 2} ${y * RADIUS * 2}) scale(${RADIUS / 10})`}
            />
          )),
        )}
        <g className="star">
          <path d={STAR} transform={`scale(${RADIUS * 0.315})`} />
          <path d={STAR} transform={`scale(${RADIUS * 0.3})`} />
          <path d={STAR} transform={`scale(${RADIUS * 0.264})`} />
        </g>
        <g transform="scale(.84) translate(-50 -50)">
          <path d={letters} fill="#fff8e7" />
          <path d={dots} fill="#e2c27a" />
        </g>
      </svg>
    </svg>
  );
}

function Read() {
  const t = useTranslations("Reader");
  return (
    <div className="relative w-72 pb-8">
      <Card className="mx-3">
        <div className="flex h-11 items-center justify-between bg-secondary px-4 text-primary [&_svg]:size-5">
          <b className="text-sm">{t("tourReading")}</b>
          <span className="flex gap-2.5">
            <Search />
            <Bookmark />
          </span>
        </div>
        <div className="mx-4 mt-4 rounded-lg border border-[var(--gilt)] py-1 text-sm font-semibold">
          {t("tourSurah")}
        </div>
        <div className="px-4 py-5">
          <Lines
            rows={[
              [5, 3, 6, 4],
              [4, 7, 3, 5],
              [6, 4, 5, 3],
              [3, 5, 4],
            ]}
          />
        </div>
      </Card>
      <Note
        className="absolute bottom-0 end-0"
        icon={<Search />}
        title={t("tourPage", { page: formatNumber(50) })}
        body={t("tourPlace")}
      />
    </div>
  );
}

function Study() {
  const t = useTranslations("Reader");
  // A finger holds a word to study it; its tap hides the bars (word-press.ts).
  const coarse = useCoarsePointer();
  // The bookmark colours of the reader, the chosen one ringed so the choice does not rest on hue alone.
  const swatches = ["#c5262a", "#d6a219", "#439e26", "#0085cc"];
  return (
    <div className="grid w-72 gap-3">
      <Card className="grid gap-3 p-4">
        <Lines rows={[[6, 4, 3, 5]]} />
        <div className="flex justify-center gap-2.5">
          {swatches.map((color, i) => (
            <span
              key={color}
              className={`size-4.5 rounded-full ${i === 2 ? "outline-2 outline-offset-2" : ""}`}
              style={{ backgroundColor: color, outlineColor: color }}
            />
          ))}
        </div>
      </Card>
      <div className="grid gap-3 rounded-3xl bg-secondary p-4 text-start">
        <b className="flex items-center gap-2 [&_svg]:size-5 [&_svg]:text-primary">
          <BookOpenText className="rtl:rotate-180" />
          {t("tourTafsir")}
        </b>
        <div className="grid gap-2">
          <span className="h-2 rounded-full bg-border" />
          <span className="h-2 w-11/12 rounded-full bg-border" />
          <span className="h-2 w-2/3 rounded-full bg-border" />
        </div>
      </div>
      <Note
        className="justify-self-start"
        icon={<Hand />}
        title={t(coarse === false ? "tourWordMouse" : "tourWord")}
        body={t("tourWordText")}
      />
    </div>
  );
}

/** «وردي» as its sheet draws it: the ring of the day, the week from Saturday, and pages read in a mushaf at home. */
function Wird() {
  // Not the words of its sheet (wird/words.ts), which bring the names of the surahs and the Kotlin with them.
  const t = useTranslations("Wird");
  // Three days done and one read in part; today is the fifth, and two are to come.
  const week = [1, 1, 0.4, 1, 10 / 15, 0, 0];
  return (
    <div className="relative w-72 pb-7">
      <Card className="mx-3 grid justify-items-center gap-4 px-4 pt-4 pb-9">
        <Ring share={10 / 15} size={136} stroke={8} wavy className="wird-hero-ring">
          <span className="text-xs font-semibold text-primary">{t("kind.reading")}</span>
          <span className="text-4xl leading-none font-bold">{formatNumber(10)}</span>
          <span className="text-xs text-muted-foreground">
            {t("of", { amount: t("minutesCount", counted(15)) })}
          </span>
        </Ring>
        <div className="flex w-full justify-between">
          {week.map((share, i) => (
            // biome-ignore lint/suspicious/noArrayIndexKey: a fixed picture whose days never move.
            <span key={i} className="grid size-7 place-items-center">
              {share === 1 ? (
                <span className="wird-day-done">
                  <Check strokeWidth={3} />
                </span>
              ) : share ? (
                <Ring share={share} size={28} stroke={3} />
              ) : (
                <span className="wird-day-none" />
              )}
            </span>
          ))}
        </div>
      </Card>
      <Note
        className="absolute bottom-0 end-0"
        icon={<Plus />}
        title={t("handTitle")}
        body={t("handHint")}
      />
    </div>
  );
}

function Memorize() {
  const t = useTranslations("Reader");
  const hidden = "h-6 rounded-full bg-foreground/10";
  return (
    <div className="relative w-72 pb-6">
      <Card className="grid gap-4 px-5 py-6">
        <Lines rows={[[5, 3, 6, 4]]} />
        <div className="flex items-center justify-center gap-2">
          <span className={`${hidden} w-18`} />
          <span className="grid h-6 w-16 place-items-center rounded-full bg-primary-container text-primary">
            <Eye className="size-4" />
          </span>
        </div>
        <div className="flex justify-center gap-2">
          <span className={`${hidden} w-14`} />
          <span className={`${hidden} w-12 border-b-3 border-[#db6913]`} />
          <span className={`${hidden} w-16`} />
        </div>
        <div className="flex justify-center gap-2">
          <span className={`${hidden} w-11`} />
          <span className={`${hidden} w-16`} />
          <span className={`${hidden} w-10`} />
        </div>
      </Card>
      <span className="absolute bottom-0 end-0 inline-flex h-11 items-center gap-2 rounded-full bg-primary px-4 text-sm font-bold text-primary-foreground shadow-lg">
        <Plus className="size-4" />
        {t("tourNext")}
      </span>
    </div>
  );
}

function Listen() {
  const t = useTranslations("Reader");
  const reciters = ["tourHusary", "tourMinshawi", "tourAlafasy"] as const;
  return (
    <div className="grid w-72 gap-3">
      <Card className="grid gap-3.5 p-4">
        <div className="flex gap-1.5">
          {reciters.map((name, i) => (
            <span
              key={name}
              className={`flex-1 rounded-full py-1 text-sm font-bold ${i ? "border border-border" : "bg-primary text-primary-foreground"}`}
            >
              {t(name)}
            </span>
          ))}
        </div>
        <div className="flex items-center gap-3">
          <span className="grid size-13 shrink-0 place-items-center rounded-2xl bg-primary text-primary-foreground">
            <Pause className="size-6" fill="currentColor" />
          </span>
          <span className="grid flex-1 gap-1.5 text-start">
            <span className="flex h-1 overflow-hidden rounded-full bg-border">
              <span className="w-1/2 bg-primary" />
            </span>
            <small className="text-muted-foreground">
              {t("tourPosition", { ayah: formatNumber(4), count: formatNumber(7) })}
            </small>
          </span>
        </div>
      </Card>
      <div className="grid gap-3 rounded-3xl bg-secondary p-4 text-start">
        <span className="flex items-center gap-2.5">
          <span className="grid size-10 place-items-center rounded-full bg-primary-container text-primary">
            <Mic className="size-5" />
          </span>
          <span className="grid leading-snug">
            <b>{t("listen")}</b>
            <small className="text-muted-foreground">{t("tourPrivacy")}</small>
          </span>
        </span>
        <span className="flex justify-center gap-2">
          <span className="h-2.5 w-10 rounded-full bg-foreground/25" />
          <span className="h-2.5 w-8 rounded-full border-b-2 border-dashed border-destructive bg-destructive/30" />
          <span className="h-2.5 w-12 rounded-full bg-foreground/25" />
        </span>
      </div>
    </div>
  );
}
