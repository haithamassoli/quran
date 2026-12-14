"use client";

import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@aywabayan/ui/components/dropdown-menu";
import {
  BookOpen,
  BookOpenText,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  GraduationCap,
  Headphones,
  List,
  Search,
  Settings,
  ZoomIn,
  ZoomOut,
} from "lucide-react";
import dynamic from "next/dynamic";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { readData } from "./data";
import {
  loadAyahSheet,
  loadIndexDrawer,
  loadListening,
  loadPractice,
  loadSearchSheet,
  loadStudySheet,
  loadTafsirPage,
  loadTafsirPicker,
} from "./features";
import { Mushaf } from "./mushaf";
import { useLibrary } from "./navigation/library";
import { Continuous, loadPage, Retry, Spread } from "./pages";
import { recall, remember, SettingsSheet, Tour, usePreferences } from "./settings";
import { useTafsir } from "./study/choices";
import type { Ayah, Catalog, GoTo, ReaderPage, Word } from "./types";
import "./reader.css";

const Listening = dynamic(loadListening);
const Practice = dynamic(loadPractice);
const StudySheet = dynamic(loadStudySheet);
const TafsirPicker = dynamic(loadTafsirPicker);
const TafsirPage = dynamic(loadTafsirPage);
const IndexDrawer = dynamic(loadIndexDrawer);
const SearchSheet = dynamic(loadSearchSheet);
const AyahSheet = dynamic(loadAyahSheet);

interface Start {
  catalog: Catalog;
  page: ReaderPage;
  selected?: number;
}
async function start(surah?: number): Promise<Start | null> {
  const catalog = await readData<Catalog | null>("catalog");
  if (!catalog) return null;
  // The offline shell is the home page, even on a direct surah URL.
  surah ??= Number(/^\/surah\/(\d{1,3})$/.exec(location.pathname)?.[1]);
  const linkedPage = Number(/^#page-(\d{1,3})$/.exec(location.hash)?.[1]);
  let number =
    linkedPage || (surah ? catalog.surahs[surah - 1]?.page : Number(recall("reader-page")));
  let selected: number | undefined;
  const key = Number(/^#ayah-(\d{4,6})$/.exec(location.hash)?.[1]);
  if (key) {
    const { ayahs } = await readData<{ ayahs: Ayah[] }>(
      `search?q=${Math.floor(key / 1000)}:${key % 1000}`,
    );
    if (ayahs[0]) {
      number = ayahs[0].page;
      selected = ayahs[0].key;
    }
  }
  const page = await loadPage(
    number && Number.isInteger(number) && number >= 1 && number <= 604 ? number : 1,
  );
  return { catalog, page, selected };
}

export function Reader({ surah, children }: { surah?: number; children: ReactNode }) {
  const t = useTranslations("Reader");
  const [initial, set] = useState<Start | null>();
  const [error, fail] = useState(false);
  useEffect(() => {
    if (error) return;
    let current = true;
    start(surah).then(
      (value) => {
        if (current) set(value);
      },
      () => {
        if (current) fail(true);
      },
    );
    return () => {
      current = false;
    };
  }, [surah, error]);
  if (initial === null)
    return (
      <>
        <p className="text-center py-3 bg-muted">{t("missing")}</p>
        {children}
      </>
    );
  if (!initial)
    return (
      <div className="reader items-center justify-center">
        {error ? <Retry retry={() => fail(false)} /> : <p role="status">{t("loading")}</p>}
      </div>
    );
  return (
    <Session
      initial={initial}
      tour={location.pathname === "/" && !location.hash && !recall("reader-tour")}
    />
  );
}

const modes = {
  reading: BookOpen,
  tafsir: BookOpenText,
  practice: GraduationCap,
  listening: Headphones,
};
type Mode = keyof typeof modes;
type Overlay =
  | "index"
  | "search"
  | "settings"
  | "picker"
  | "tour"
  | { type: "ayah" | "study"; ayah: Ayah; source: ReaderPage; word?: Word };

function useWideLandscape() {
  const [query] = useState(() =>
    matchMedia("(orientation: landscape) and (min-width: 900px) and (min-height: 600px)"),
  );
  const [wide, setWide] = useState(query.matches);
  useEffect(() => {
    const update = () => setWide(query.matches);
    query.addEventListener("change", update);
    update();
    return () => query.removeEventListener("change", update);
  }, [query]);
  return wide;
}

function Session({ initial, tour }: { initial: Start; tour: boolean }) {
  const t = useTranslations("Reader");
  const { catalog } = initial;
  const [page, setPage] = useState(initial.page);
  const [error, setError] = useState<Parameters<GoTo>>();
  const [selected, select] = useState(initial.selected);
  const [bars, show] = useState(true);
  const [zoomed, zoom] = useState(
    () => matchMedia("(orientation: landscape) and (max-height: 530px)").matches,
  );
  const [mode, change] = useState<Mode>(() =>
    navigator.onLine && recall("reader-mode") === "tafsir" ? "tafsir" : "reading",
  );
  const [overlay, open] = useState<Overlay | undefined>(tour ? "tour" : undefined);
  // The page that was open when the memorization began, until another one is turned to: no page that comes later may
  // show its words first, not even this one again.
  const [entered, enter] = useState<number>();
  const preferences = usePreferences();
  const { prefs } = preferences;
  const wide = useWideLandscape();
  const spread = wide && mode === "reading" && !prefs.vertical && !zoomed;
  const step = spread ? 2 : 1;
  const firstPage = (n: number) => n - ((n - 1) % step);
  const first = firstPage(page.page);
  const library = useLibrary(page.page);
  const tafsir = useTafsir(catalog);
  const pending = useRef<Parameters<GoTo>>([page.page]);
  const touch = useRef({ x: 0, y: 0 });
  const visible = mode !== "reading" || bars;
  const toggle = () => {
    select(undefined);
    show((value) => !value);
  };
  const close = () => open(undefined);
  function choose(value: Mode) {
    change(value);
    enter(value === "practice" ? page.page : undefined);
    show(true);
    close();
    if (value === "reading" || value === "tafsir") remember("reader-mode", value);
  }
  const goTo: GoTo = (n, key) => {
    if (n < 1 || n > 604) return;
    // Two searches can address different ayahs on the same page. Only the latest request may finish.
    const target: Parameters<GoTo> = [n, key];
    pending.current = target;
    setError(undefined);
    close();
    loadPage(n).then(
      (next) => {
        if (pending.current !== target) return;
        const hash = key ? `#ayah-${key}` : `#page-${n}`;
        if (location.hash !== hash) window.history.replaceState(null, "", `/${hash}`);
        document.title = `${t("page", { page: formatNumber(n) })} · ${next.surahs.map((id) => catalog.surahs[id - 1]?.name).join("، ")}`;
        setPage(next);
        enter(undefined);
        select(key);
        if (key) show(false);
      },
      () => {
        if (pending.current === target) setError(target);
      },
    );
  };
  useEffect(() => {
    const timer = setTimeout(() => remember("reader-page", String(page.page)), 500);
    return () => clearTimeout(timer);
  }, [page.page]);
  useEffect(() => {
    if (overlay || mode !== "reading" || !matchMedia("(pointer:coarse)").matches) return;
    const timer = setTimeout(() => show(false), 1200);
    return () => clearTimeout(timer);
  }, [overlay, mode]);
  useEffect(() => {
    const listener = (e: KeyboardEvent) => {
      if (
        overlay ||
        document.querySelector('[role="menu"],dialog[open]') ||
        e.target instanceof HTMLInputElement ||
        e.ctrlKey ||
        e.altKey ||
        e.metaKey
      )
        return;
      if (e.key === "Escape") {
        if (mode === "practice" || mode === "listening") choose("reading");
        else show(true);
      }
      if (mode === "listening") return;
      if (e.key === "ArrowLeft") goTo(firstPage(pending.current[0]) + step);
      if (e.key === "ArrowRight") goTo(firstPage(pending.current[0]) - step);
      if (mode !== "practice" && e.key === "/") {
        e.preventDefault();
        open("search");
      }
    };
    window.addEventListener("keydown", listener);
    return () => window.removeEventListener("keydown", listener);
  });
  const onAyah = (ayah: Ayah, source: ReaderPage = page) => open({ type: "ayah", ayah, source });
  const onWord = (word: Word, ayah: Ayah, source: ReaderPage) =>
    open({ type: "study", ayah, word, source });
  const nav = { catalog, page, library, goTo, onClose: close };
  const mushaf = {
    catalog,
    page,
    topics: prefs.topics,
    selected,
    highlight: library.highlight,
    onAyah,
    onWord,
    onToggle: toggle,
  };
  if (mode === "listening") {
    return <Listening catalog={catalog} page={page} onExit={() => choose("reading")} />;
  }
  const ModeIcon = modes[mode];
  return (
    <div className={`reader ${prefs.black ? "black-paper" : ""}`}>
      <h1 className="sr-only">
        {t("title")} · {t("page", { page: formatNumber(page.page) })}
      </h1>
      {mode !== "practice" && (
        <div className="reader-top text-primary" inert={!visible}>
          <div>
            <button
              className="icon-btn"
              type="button"
              aria-label={t("index")}
              onClick={() => open("index")}
            >
              <List />
            </button>
          </div>
          <div className="flex items-center min-w-0">
            <DropdownMenu>
              <DropdownMenuTrigger
                aria-label={t(mode)}
                className="flex min-h-11 items-center gap-2 rounded-full px-2 font-medium hover:bg-card"
              >
                <ModeIcon size={20} className="text-primary" />
                {mode !== "tafsir" && t(mode)}
                <ChevronDown size={15} />
              </DropdownMenuTrigger>
              <DropdownMenuContent className="w-52 p-2 rounded-2xl">
                {(Object.keys(modes) as Mode[]).map((value) => {
                  const Icon = modes[value];
                  return (
                    <DropdownMenuItem
                      key={value}
                      className="min-h-12 gap-3"
                      onClick={() => choose(value)}
                    >
                      <Icon />
                      {t(value)}
                      {mode === value && <Check className="ms-auto text-primary" />}
                    </DropdownMenuItem>
                  );
                })}
              </DropdownMenuContent>
            </DropdownMenu>
            {mode === "tafsir" && (
              <button
                type="button"
                aria-label={t("book")}
                className="max-w-[34vw] truncate min-h-11 text-primary"
                onClick={() => open("picker")}
              >
                {tafsir.title}
              </button>
            )}
          </div>
          <div className="flex justify-end">
            {mode === "reading" && !prefs.vertical && (
              <button
                type="button"
                aria-label={t(zoomed ? "zoomOut" : "zoomIn")}
                className="icon-btn hidden sm:inline-flex"
                onClick={() => zoom(!zoomed)}
              >
                {zoomed ? <ZoomOut /> : <ZoomIn />}
              </button>
            )}
            <button
              className="icon-btn"
              type="button"
              aria-label={t("search")}
              onClick={() => open("search")}
            >
              <Search />
            </button>
            <button
              className="icon-btn"
              type="button"
              aria-label={t("settings")}
              onClick={() => open("settings")}
            >
              <Settings />
            </button>
          </div>
        </div>
      )}
      {error ? (
        <Retry retry={() => goTo(...error)} />
      ) : mode === "practice" ? (
        <Practice
          key={page.page}
          page={page}
          catalog={catalog}
          goTo={goTo}
          onExit={() => choose("reading")}
          onIndex={() => open("index")}
          onSettings={() => open("settings")}
          entering={entered === page.page}
        />
      ) : (
        <div
          className={
            mode === "reading"
              ? zoomed && !prefs.vertical
                ? "reader-stage zoomed"
                : "reader-stage"
              : "flex-1 min-h-0 overflow-y-auto pt-14 pb-20"
          }
          key={mode === "tafsir" || (zoomed && !prefs.vertical) ? page.page : "read"}
          onTouchStart={(e) => {
            const p = e.touches[0];
            if (p) touch.current = { x: p.clientX, y: p.clientY };
          }}
          onTouchEnd={(e) => {
            const p = e.changedTouches[0];
            if (!p || e.touches.length) return;
            const dx = p.clientX - touch.current.x;
            if (Math.abs(dx) < 55 || Math.abs(dx) < Math.abs(p.clientY - touch.current.y) * 1.4)
              return;
            if (dx < 0 && touch.current.x > innerWidth - 32 && visible) open("index");
            else if (!prefs.vertical || mode === "tafsir") goTo(first + (dx > 0 ? step : -step));
          }}
        >
          {mode === "tafsir" ? (
            <TafsirPage
              selected={selected}
              page={page}
              catalog={catalog}
              tafsir={tafsir}
              onAyah={onAyah}
              onPick={() => open("picker")}
            />
          ) : (
            <>
              {!prefs.vertical && (
                <button
                  type="button"
                  aria-label={t("bars")}
                  className="absolute inset-0"
                  onClick={toggle}
                />
              )}
              {prefs.vertical ? (
                <Continuous {...mushaf} onScrollTo={goTo} />
              ) : spread ? (
                <Spread {...mushaf} />
              ) : (
                <Mushaf key={page.page} {...mushaf} />
              )}
            </>
          )}
        </div>
      )}
      {mode !== "practice" && (
        <PageSlider
          previous={first - step}
          next={first + step}
          page={page.page}
          catalog={catalog}
          visible={visible}
          goTo={goTo}
        />
      )}
      {overlay === "tour" && (
        <Tour
          onClose={() => {
            remember("reader-tour", "1");
            close();
          }}
        />
      )}
      {overlay === "settings" && (
        <SettingsSheet
          preferences={preferences}
          onClose={close}
          practiceOnly={mode === "practice"}
        />
      )}
      {overlay === "index" && <IndexDrawer {...nav} />}
      {overlay === "search" && <SearchSheet {...nav} />}
      {overlay === "picker" && <TafsirPicker catalog={catalog} tafsir={tafsir} onClose={close} />}
      {typeof overlay === "object" &&
        (overlay.type === "ayah" ? (
          <AyahSheet
            {...nav}
            page={overlay.source}
            ayah={overlay.ayah}
            onStudy={() => open({ ...overlay, type: "study" })}
          />
        ) : (
          <StudySheet
            page={overlay.source}
            catalog={catalog}
            ayah={overlay.ayah}
            word={overlay.word}
            tafsir={tafsir}
            onClose={close}
          />
        ))}
    </div>
  );
}

function PageSlider({
  previous,
  next,
  page,
  catalog,
  visible,
  goTo,
}: {
  previous: number;
  next: number;
  page: number;
  catalog: Catalog;
  visible: boolean;
  goTo: GoTo;
}) {
  const t = useTranslations("Reader");
  const [preview, setPreview] = useState<number>();
  const current = preview ?? page;
  const names = catalog.surahs
    .filter((s) => s.page <= current && (s.end ?? 604) >= current)
    .map((s) => s.name);
  const label = t("page", { page: formatNumber(current) });
  return (
    <div className="reader-bottom" inert={!visible}>
      {preview && (
        <div className="settles absolute bottom-full mb-3 rounded-2xl bg-card border shadow-sm px-5 py-2 text-center inset-x-0 w-fit mx-auto">
          <p>{names.join("، ")}</p>
          <p className="text-muted-foreground text-sm">
            {label} ·{" "}
            {t("juz", {
              juz: formatNumber(catalog.juz.findLast((j) => j.page <= current)?.juz ?? 1),
            })}
          </p>
        </div>
      )}
      <button
        type="button"
        className="icon-btn"
        disabled={previous < 1}
        aria-label={t("previous")}
        onClick={() => goTo(previous)}
      >
        <ChevronLeft className="rtl:rotate-180" />
      </button>
      <input
        type="range"
        min="1"
        max="604"
        style={{
          background: `linear-gradient(to left, var(--primary) ${((current - 1) / 603) * 100}%,var(--track) 0) center/100% .5rem no-repeat`,
        }}
        value={current}
        aria-label={t("go")}
        aria-valuetext={label}
        onChange={(e) => setPreview(e.target.valueAsNumber)}
        onPointerUp={(e) => {
          goTo(e.currentTarget.valueAsNumber);
          setPreview(undefined);
        }}
        onPointerCancel={() => setPreview(undefined)}
        onKeyUp={(e) => {
          goTo(e.currentTarget.valueAsNumber);
          setPreview(undefined);
        }}
      />
      <button
        type="button"
        className="icon-btn"
        disabled={next > 604}
        aria-label={t("next")}
        onClick={() => goTo(next)}
      >
        <ChevronRight className="rtl:rotate-180" />
      </button>
    </div>
  );
}
