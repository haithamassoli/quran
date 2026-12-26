/**
 * Settings, a split point of its own (features.ts): its memorization rows bring the practice progress store, Zod and
 * the Kotlin core with them, which the reader does not need before Settings opens.
 */
import { Mail, Share2 } from "lucide-react";
import dynamic from "next/dynamic";
import { useTranslations } from "next-intl";
import { useEffect, useLayoutEffect, useMemo, useRef, useState, useSyncExternalStore } from "react";
import { hasAccount, server } from "@/account/present";
import { subscribeAccount } from "@/account/session";
import { browserDetails, FEEDBACK_ADDRESS, mailtoLink } from "@/lib/feedback";
import { APP_LINKS } from "@/lib/links";
import { hasSearchTerm, settingsSearch } from "@/lib/quran";
import { BackupRows } from "./backup/rows";
import { hasUndo } from "./backup/storage";
import { loadAccount } from "./features";
import { useMemorizedBook } from "./hifz/store";
import { LinkRow } from "./link-row";
import { Offline, offlineSupported } from "./offline";
import { coloursPage } from "./ornaments";
import { OrnamentsChoice } from "./ornaments/choice";
import { Plans } from "./plans";
import { canVibrate } from "./practice/chime";
import { PracticeSettings } from "./practice/settings";
import type { BooleanKey, Preferences } from "./settings";
import {
  isPlace,
  isSection,
  type PlaceId,
  type SectionId,
  type SettingId,
  sections,
  settings,
  settingsEntries,
  type TargetId,
} from "./settings-catalog";
import { SettingsDirectory, SettingsResults, SettingsSearchField } from "./settings-directory";
import { Sheet } from "./sheet";
import { SimilarScope } from "./similar/scope";
import { SwitchRow } from "./switch-row";
import { TextSize } from "./text-size";
import { ThemeChoice } from "./theme-choice";
import { Tour } from "./tour";
import type { Catalog } from "./types";
import { useMedia } from "./window-shape";

/**
 * Settings, shaped by the window as on Android and iOS (native `settings/SettingsScreen.kt` and
 * `SettingsListDetail.kt`): a short directory of sections under a search field, and the rows of one section at a time.
 * Where the window is wide enough for two panes ([wideQuery]) the directory is on the right and the chosen section's
 * rows on the left, never empty. Elsewhere a section is a page with a way back to the directory, which returns to it
 * as it was left: the same query, at the same place.
 *
 * A result of the search opens the section, brings the row into view and lights it, or opens the place outside
 * Settings it names. It changes nothing itself.
 */
const wideQuery = "(min-width: 840px) and (orientation: landscape), (min-width: 1024px)";

const AccountSection = dynamic(() => loadAccount().then((m) => m.AccountSection), {
  loading: () => null,
});

/** What Settings leads to outside itself: the places of its search, and the two plans of «خطتي». */
export type Way = PlaceId | "WIRD" | "HIFZ_PLAN";

export function SettingsSheet({
  onClose,
  onLeave,
  catalog,
  preferences,
  practiceOnly = false,
  section,
}: {
  onClose: () => void;
  onLeave: (way: Way) => void;
  catalog: Catalog;
  preferences: Preferences;
  practiceOnly?: boolean;
  /** The section it opens on. */
  section?: SectionId;
}) {
  const t = useTranslations("Practice");
  if (!practiceOnly)
    return (
      <AllSettings
        catalog={catalog}
        preferences={preferences}
        onClose={onClose}
        onLeave={onLeave}
        initial={section}
      />
    );
  return (
    <Sheet title={t("settings")} onClose={onClose}>
      <div className="settings settings-list">
        <Plans onWird={() => onLeave("WIRD")} onHifz={() => onLeave("HIFZ_PLAN")} />
        <PracticeSettings />
      </div>
    </Sheet>
  );
}

function AllSettings({
  onClose,
  onLeave,
  catalog,
  preferences,
  initial,
}: {
  onClose: () => void;
  onLeave: (way: Way) => void;
  catalog: Catalog;
  preferences: Preferences;
  initial?: SectionId;
}) {
  const t = useTranslations();
  const wide = useMedia(wideQuery);
  const [section, setSection] = useState(initial);
  // A new object for each result, so that choosing the same one again shows its row again.
  const [reveal, setReveal] = useState<{ setting: SettingId }>();
  const [query, setQuery] = useState("");
  const [tour, setTour] = useState(false);
  const [undo, setUndo] = useState(false);
  const coloured = coloursPage(preferences.ornaments);
  const signedIn = useSyncExternalStore(subscribeAccount, hasAccount, () => false);
  useEffect(() => {
    void hasUndo().then(setUndo, () => setUndo(false));
  }, []);
  const find = useMemo(
    () =>
      settingsSearch(
        settingsEntries(t, {
          offline: offlineSupported(),
          undo,
          coloured,
          vibrates: canVibrate(),
          accounts: server !== undefined,
          signedIn,
        }),
      ),
    [t, undo, coloured, signedIn],
  );
  const body = useRef<HTMLDivElement>(null);
  const way = useRef<HTMLButtonElement>(null);
  const rows = useRef<HTMLDivElement>(null);
  /** The directory's own scroll, on a wide window; elsewhere it scrolls with the [body]. */
  const pane = useRef<HTMLDivElement>(null);
  /** What the directory showed when a page took its place: the row pressed and how far it was scrolled. */
  const left = useRef<{ id: string; top: number }>(undefined);
  const page = wide ? undefined : section;

  // The page and the directory share one scrolling body, and the button that led from one to the other is gone.
  useLayoutEffect(() => {
    if (wide || !body.current) return;
    if (page) {
      body.current.scrollTop = 0;
      way.current?.focus({ preventScroll: true });
    } else if (left.current) {
      body.current.scrollTop = left.current.top;
      body.current
        .querySelector<HTMLElement>(`[data-opens="${left.current.id}"]`)
        ?.focus({ preventScroll: true });
      left.current = undefined;
    }
  }, [wide, page]);

  useEffect(() => {
    if (!reveal) return;
    // The size of the text is two rows, one for each text that has it.
    const found = rows.current?.querySelectorAll<HTMLElement>(`[data-setting="${reveal.setting}"]`);
    const row = found?.[0];
    if (!row) return;
    row.scrollIntoView({ block: "center" });
    // A row of choices is entered at the one in force, as Tab does.
    const control = row.matches("button, [tabindex]")
      ? row
      : (row.querySelector<HTMLElement>(
          "input:checked, [aria-checked=true], [aria-pressed=true]",
        ) ?? row.querySelector<HTMLElement>("button:enabled, input"));
    control?.focus({ preventScroll: true });
    // A colour, not a movement: it stays when the reader asks for less motion.
    const lit = "var(--primary-container)";
    for (const each of found)
      each.animate([{ backgroundColor: lit }, { backgroundColor: lit, offset: 0.6 }, {}], 2000);
  }, [reveal]);

  function open(id: TargetId) {
    if (isPlace(id)) return onLeave(id);
    if (!wide) left.current = { id, top: body.current?.scrollTop ?? 0 };
    setSection(isSection(id) ? id : settings[id].section);
    setReveal(isSection(id) ? undefined : { setting: id });
  }
  const content = (section: SectionId) => (
    <SectionRows
      section={section}
      catalog={catalog}
      preferences={preferences}
      undo={undo}
      onTour={() => setTour(true)}
      onClose={onClose}
      onLeave={onLeave}
    />
  );
  const chosen = section ?? "APPEARANCE";
  const directory = (
    <>
      <SettingsSearchField
        query={query}
        onQuery={(text) => {
          setQuery(text);
          // The best match is at the top, and the list may be scrolled when the next letter comes.
          for (const list of [body.current, pane.current]) list?.scrollTo({ top: 0 });
        }}
      />
      {hasSearchTerm(query) ? (
        <SettingsResults results={find(query)} onOpen={open} />
      ) : (
        <SettingsDirectory chosen={wide ? chosen : undefined} onOpen={open} />
      )}
    </>
  );
  return (
    <Sheet
      title={page ? t(sections[page].title) : t("Reader.settings")}
      onClose={onClose}
      size="full"
      bodyRef={body}
      back={page && { label: t("Settings.back"), onBack: () => setSection(undefined), ref: way }}
    >
      {wide ? (
        <div className="settings settings-panes">
          <div className="settings-directory" ref={pane}>
            {directory}
          </div>
          <div className="settings-detail settles" key={chosen} ref={rows}>
            <h3>{t(sections[chosen].title)}</h3>
            {content(chosen)}
          </div>
        </div>
      ) : page ? (
        <div className="settings settings-list settles" key={page} ref={rows}>
          {content(page)}
        </div>
      ) : (
        <div className="settings settings-directory">{directory}</div>
      )}
      {tour && <Tour replay preferences={preferences} onClose={() => setTour(false)} />}
    </Sheet>
  );
}

/** The rows of one section, on its page as in the left pane. */
function SectionRows({
  section,
  catalog,
  preferences,
  undo,
  onTour,
  onClose,
  onLeave,
}: {
  section: SectionId;
  catalog: Catalog;
  preferences: Preferences;
  undo: boolean;
  onTour: () => void;
  onClose: () => void;
  onLeave: (way: Way) => void;
}) {
  const t = useTranslations();
  const { toggle, prefs, failed } = preferences;
  const memorized = useMemorizedBook() !== undefined;
  const option = (
    key: Exclude<BooleanKey, "similarEverywhere">,
    summary:
      | "whiteSummary"
      | "creamSummary"
      | "blackSummary"
      | "wakeSummary"
      | "verticalSummary"
      | "topicsSummary"
      | "similarMarksSummary",
    setting: SettingId,
  ) => (
    <SwitchRow
      setting={setting}
      title={t(`Reader.${key}`)}
      summary={t(`ScrollNav.${summary}`)}
      checked={prefs[key]}
      onChange={() => toggle(key)}
    />
  );
  switch (section) {
    case "ACCOUNT":
      return <AccountSection onClose={onClose} />;
    case "APPEARANCE":
      return (
        <div className="settings-group">
          <fieldset className="settings-row column" data-setting="THEME">
            <legend className="sr-only">{t("Header.theme")}</legend>
            <span aria-hidden="true">{t("Header.theme")}</span>
            <ThemeChoice />
          </fieldset>
          <fieldset className="settings-row column" data-setting="ORNAMENTS">
            <legend className="sr-only">{t("Reader.ornaments")}</legend>
            <span aria-hidden="true">{t("Reader.ornaments")}</span>
            <OrnamentsChoice preferences={preferences} />
          </fieldset>
          {coloursPage(preferences.ornaments) &&
            option("cream", "creamSummary", "CREAM_BACKGROUND")}
          {option("white", "whiteSummary", "WHITE_BACKGROUND")}
          {option("black", "blackSummary", "BLACK_BACKGROUND")}
        </div>
      );
    case "READING":
      return (
        <>
          <div className="settings-group">
            {option("vertical", "verticalSummary", "VERTICAL_SCROLL")}
            {option("wake", "wakeSummary", "KEEP_AWAKE")}
            {prefs.wake && failed && (
              <p role="alert" className="settings-row text-destructive text-sm">
                {t("Reader.wakeError")}
              </p>
            )}
            {option("topics", "topicsSummary", "TOPIC_SECTIONS")}
            {/* The choice under the switch stays in its card. */}
            <div className="column gap-0! p-0!">
              {option("similarMarks", "similarMarksSummary", "SIMILAR_MARKS")}
              {prefs.similarMarks && memorized && (
                <div className="settles px-4 pb-3">
                  <SimilarScope preferences={preferences} />
                </div>
              )}
            </div>
            <Offline />
          </div>
          <h3>{t("Reader.textSize")}</h3>
          <div className="settings-group">
            {(
              [
                ["textScale", "textSizeMushaf"],
                ["tafsirScale", "textSizeTafsir"],
              ] as const
            ).map(([scale, title]) => (
              // biome-ignore lint/a11y/useSemanticElements: a fieldset would need its legend, which the row shows already.
              <div
                key={scale}
                role="group"
                aria-label={t(`Settings.${title}`)}
                className="settings-row"
                data-setting="TEXT_SIZE"
              >
                <TextSize title={t(`Settings.${title}`)} scale={scale} preferences={preferences} />
              </div>
            ))}
          </div>
        </>
      );
    case "MEMORIZATION":
      return (
        <>
          <Plans onWird={() => onLeave("WIRD")} onHifz={() => onLeave("HIFZ_PLAN")} />
          <PracticeSettings />
        </>
      );
    case "BACKUP":
      return <BackupRows catalog={catalog} undo={undo} />;
    case "HELP":
      return (
        <div className="settings-group">
          <LinkRow setting="TOUR" title={t("Reader.tour")} onClick={onTour} />
          <ShareRow />
          <FeedbackRow />
          <About />
        </div>
      );
  }
}

/** «عن التطبيق»: the app icon beside its name, what it is, and where its text and its pages come from. */
function About() {
  const t = useTranslations();
  return (
    // Focusable from script only: the search of Settings leads to it, and it holds no control.
    <div className="settings-row column gap-3 py-4" data-setting="ABOUT" tabIndex={-1}>
      <div className="flex items-center gap-4">
        {/* biome-ignore lint/performance/noImgElement: a fixed 56 px SVG, which next/image would not shrink. */}
        <img src="/icon.svg" alt="" width={56} height={56} className="size-14 rounded-2xl" />
        <span className="text-xl font-semibold">{t("Site.name")}</span>
      </div>
      <p>{t("Reader.aboutText")}</p>
      {(["aboutMushaf", "aboutAyah", "aboutSurah"] as const).map((key) => (
        <p key={key} className="text-muted-foreground text-sm">
          {t(`ScrollNav.${key}`)}
        </p>
      ))}
    </div>
  );
}

/**
 * «شارك التطبيق»: the site and both stores in one message, whatever device shares it, since the person it reaches
 * may read on another one. Browsers without the Web Share API copy the message instead; when neither works, the
 * message is shown to copy by hand.
 */
function ShareRow() {
  const t = useTranslations();
  const [status, setStatus] = useState<"shareAppCopied" | "shareAppError">();
  const text = t("Reader.shareAppText", APP_LINKS);
  async function share() {
    try {
      if (navigator.share) {
        await navigator.share({ text });
      } else {
        await navigator.clipboard.writeText(text);
        setStatus("shareAppCopied");
      }
    } catch (error) {
      if (!(error instanceof DOMException && error.name === "AbortError"))
        setStatus("shareAppError");
    }
  }
  return (
    <>
      <LinkRow
        setting="SHARE"
        title={t("Reader.shareApp")}
        summary={t("ScrollNav.shareAppSummary")}
        icon={<Share2 aria-hidden="true" className="size-5 shrink-0" />}
        onClick={share}
      />
      {status && (
        <div role="status" className="settings-row column text-sm">
          {t(`Reader.${status}`)}
          {status === "shareAppError" && (
            <p className="wrap-anywhere whitespace-pre-line select-all">{text}</p>
          )}
        </div>
      )}
    </>
  );
}

/**
 * «ملاحظات واقتراحات»: the reader's mail app with the message written (lib/feedback.ts). A browser cannot tell whether
 * a mail app opened, so the address shows under the row once it is pressed, with a button that copies it: a phone
 * has left for its mail app by then, and a computer without one has the address at hand.
 */
function FeedbackRow() {
  const t = useTranslations();
  const [shown, setShown] = useState(false);
  const [copied, setCopied] = useState<"copied" | "failed">();
  const fallback = useRef<HTMLDivElement>(null);
  // The list may be scrolled so that the fallback opens below the fold.
  useEffect(() => {
    if (shown) fallback.current?.scrollIntoView({ block: "nearest" });
  }, [shown]);
  function write() {
    const { system, browser } = browserDetails(navigator.userAgent);
    const body = t("Reader.feedbackBody", { system, browser });
    window.location.href = mailtoLink(FEEDBACK_ADDRESS, t("Reader.feedbackSubject"), body);
    setShown(true);
  }
  async function copy() {
    try {
      await navigator.clipboard.writeText(FEEDBACK_ADDRESS);
      setCopied("copied");
    } catch {
      // Said, not swallowed: the address stays selectable beside the button for the reader to copy.
      setCopied("failed");
    }
  }
  return (
    <>
      <LinkRow
        setting="FEEDBACK"
        title={t("Reader.feedback")}
        summary={t("ScrollNav.feedbackSummary")}
        icon={<Mail aria-hidden="true" className="size-5 shrink-0" />}
        onClick={write}
      />
      {shown && (
        <div ref={fallback} className="settings-row column gap-2 text-sm">
          <p>{t("Reader.feedbackFallback")}</p>
          <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
            <span dir="ltr" className="select-all font-medium text-primary">
              {FEEDBACK_ADDRESS}
            </span>
            <button type="button" className="pill ms-auto" onClick={() => void copy()}>
              {t("Reader.feedbackCopy")}
            </button>
          </div>
          <p role="status" className={copied ? "" : "sr-only"}>
            {copied === "copied" && t("Reader.feedbackCopied")}
            {copied === "failed" && t("Reader.feedbackCopyFailed")}
          </p>
        </div>
      )}
    </>
  );
}
