/**
 * «جولة في التطبيق», shown over the reader on the first visit and again from Settings. A split point of its own
 * (features.ts), so the first load of the reader does not carry it for the visits that never show it.
 *
 * Five pages picture what the reader does; nothing on them reacts to a touch, they only swipe. The last page sets
 * the display preferences a new reader cares about first, the same ones as Settings. «تخطَّ» on the welcome goes
 * straight to it, so the theme is still chosen before the first page. The pictures copy the reader's surfaces with
 * abstract lines for the text, so the tour needs no mushaf data.
 */
import { Bookmark, BookOpen, BookOpenText, Eye, Hand, Mic, Pause, Search } from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import { type ReactNode, useEffect, useRef, useState } from "react";
import { THEME_OPTIONS } from "@/components/theme-provider";
import { formatNumber } from "@/lib/format";
import { Segmented } from "./segmented";
import type { Preferences } from "./settings";
import { Sheet } from "./sheet";
import { SwitchRow } from "./switch-row";

const pages = ["welcome", "read", "study", "memorize", "listen", "setup"] as const;
type Page = (typeof pages)[number];
const SETUP = pages.indexOf("setup");

export function Tour({
  onClose,
  preferences,
  replay = false,
}: {
  onClose: () => void;
  preferences: Preferences;
  replay?: boolean;
}) {
  const t = useTranslations("Reader");
  const [step, set] = useState(0);
  const start = useRef({ x: 0, y: 0 });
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
          start.current = { x: e.touches[0]?.clientX ?? 0, y: e.touches[0]?.clientY ?? 0 };
        }}
        onTouchEnd={(e) => {
          // The page reads right to left: a swipe to the right brings the next page in from the left. A mostly
          // vertical move scrolls the sheet and turns nothing.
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

/** The theme, the page motion and the screen lock, written to the same preferences as Settings. */
function Setup({ preferences }: { preferences: Preferences }) {
  const t = useTranslations();
  const { theme, setTheme } = useTheme();
  const { prefs, toggle, failed } = preferences;
  return (
    <div className="tour-setup grid gap-4">
      <div className="grid gap-1">
        <h3 className="text-2xl font-bold text-balance">{t("Reader.setupTitle")}</h3>
        <p className="leading-8 text-muted-foreground">{t("Reader.setupText")}</p>
      </div>
      <div className="settings settings-group">
        <fieldset className="settings-row column">
          <legend className="sr-only">{t("Header.theme")}</legend>
          <span aria-hidden="true">{t("Header.theme")}</span>
          <Segmented
            label={t("Header.theme")}
            value={theme ?? "system"}
            choices={THEME_OPTIONS.map((value) => ({
              value,
              label: t(`Header.themeOptions.${value}`),
            }))}
            onChange={setTheme}
          />
        </fieldset>
        <SwitchRow
          title={t("Reader.vertical")}
          summary={t("ScrollNav.verticalSummary")}
          checked={prefs.vertical}
          onChange={() => toggle("vertical")}
        />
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
    case "memorize":
      return <Memorize />;
    case "listen":
      return <Listen />;
  }
}

/** Words of the page drawn as rounded strokes, the widths in tenths of the line. */
function Lines({ rows, className = "bg-foreground/25" }: { rows: number[][]; className?: string }) {
  return (
    <div className="grid gap-3">
      {rows.map((row, i) => (
        // biome-ignore lint/suspicious/noArrayIndexKey: a fixed picture whose rows never move.
        <div key={i} className="flex justify-center gap-2">
          {row.map((width, j) => (
            <span
              // biome-ignore lint/suspicious/noArrayIndexKey: a fixed picture whose words never move.
              key={j}
              className={`h-2.5 rounded-full ${className}`}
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
  className = "",
}: {
  icon: ReactNode;
  title: string;
  body: string;
  className?: string;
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

// The welcome's two scalloped shapes, the app's own (shared/ui tour/TourWelcome.kt), drawn once at 300 units.
const COOKIE_12 =
  "M150 22L158 25L166 31L172 38L179 42L187 42L196 39L206 37L214 39L220 46L223 55L225 64L229 71L236 75L245 77L254 80L261 86L263 94L261 104L258 113L258 121L262 128L269 134L275 142L278 150L275 158L269 166L262 172L258 179L258 187L261 196L263 206L261 214L254 220L245 223L236 225L229 229L225 236L223 245L220 254L214 261L206 263L196 261L187 258L179 258L172 262L166 269L158 275L150 278L142 275L134 269L128 262L121 258L113 258L104 261L94 263L86 261L80 254L77 245L75 236L71 229L64 225L55 223L46 220L39 214L37 206L39 196L42 187L42 179L38 172L31 166L25 158L22 150L25 142L31 134L38 128L42 121L42 113L39 104L37 94L39 86L46 80L55 77L64 75L71 71L75 64L77 55L80 46L86 39L94 37L104 39L113 42L121 42L128 38L134 31L142 25Z";
const COOKIE_6 =
  "M150 82L154 83L159 84L163 87L166 90L169 93L172 97L175 99L178 102L181 103L185 104L189 105L194 106L198 108L203 110L206 112L209 116L211 120L211 125L211 129L210 134L209 138L207 142L206 146L206 150L206 154L207 158L209 162L210 166L211 171L211 175L211 180L209 184L206 188L203 190L198 192L194 194L189 195L185 196L181 197L178 198L175 201L172 203L169 207L166 210L163 213L159 216L154 217L150 218L146 217L141 216L137 213L134 210L131 207L128 203L125 201L122 198L119 197L115 196L111 195L106 194L102 192L97 190L94 188L91 184L89 180L89 175L89 171L90 166L91 162L93 158L94 154L94 150L94 146L93 142L91 138L90 134L89 129L89 125L89 120L91 116L94 112L97 110L102 108L106 106L111 105L115 104L119 103L122 102L125 99L128 97L131 93L134 90L137 87L141 84L146 83Z";

function Welcome() {
  const t = useTranslations("Reader");
  const label = "absolute rounded-full px-4 py-1 font-bold";
  return (
    <div className="relative size-72">
      <svg viewBox="0 0 300 300" className="absolute inset-0 size-full" aria-hidden="true">
        <path d={COOKIE_12} className="fill-primary-container" />
        <path d={COOKIE_6} className="fill-primary" />
      </svg>
      <BookOpen className="absolute inset-0 m-auto size-12 text-primary-foreground" />
      <span className={`${label} top-3 start-1 border border-border bg-card`}>
        {t("welcomeRead")}
      </span>
      <span className={`${label} top-12 end-0 rounded-xl bg-secondary`}>{t("welcomeStudy")}</span>
      <span className={`${label} bottom-10 start-0 bg-primary text-primary-foreground`}>
        {t("welcomeMemorize")}
      </span>
      <span className={`${label} bottom-2 end-6 border border-border bg-card`}>
        {t("welcomeListen")}
      </span>
    </div>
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
        title={t("tourWord")}
        body={t("tourWordText")}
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
        <Eye className="size-4" />
        {t("tourPeek")}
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
