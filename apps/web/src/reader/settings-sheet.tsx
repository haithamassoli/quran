/**
 * Settings, a split point of its own (features.ts): its memorization rows bring the practice progress store, Zod and
 * the Kotlin core with them, which the reader does not need before Settings opens.
 */
import {
  Archive,
  BookOpen,
  Download,
  EyeOff,
  Info,
  type LucideIcon,
  Mail,
  Play,
  Share2,
  SlidersHorizontal,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import { Fragment, useEffect, useId, useRef, useState, useSyncExternalStore } from "react";
import { THEME_OPTIONS } from "@/components/theme-provider";
import { browserDetails, FEEDBACK_ADDRESS, mailtoLink } from "@/lib/feedback";
import { APP_LINKS } from "@/lib/links";
import { BackupRows } from "./backup/rows";
import { Chevron, LinkRow } from "./link-row";
import { Offline } from "./offline";
import { OrnamentsChoice } from "./ornaments/choice";
import { PracticeSettings } from "./practice/settings";
import { Segmented } from "./segmented";
import type { BooleanKey, Preferences } from "./settings";
import { Sheet } from "./sheet";
import { SwitchRow } from "./switch-row";
import { Tour } from "./tour";
import type { Catalog } from "./types";

/**
 * Settings, shaped by the window as on Android and iOS (native `settings/SettingsScreen.kt` and
 * `SettingsListDetail.kt`). Where the window is wide enough for two panes ([wideQuery]) it is a list and its detail:
 * the sections as large rows with an icon on the right, the chosen one filled with the accent, and its rows on the
 * left under its name. «جولة في التطبيق» and «شارك التطبيق» keep doing what they do and never change the left pane, so
 * it is never empty. Elsewhere it is one list of segmented groups under their categories, as wide as a sheet.
 *
 * Both layouts draw the same rows ([SectionRows]), so a change in one shows in the other when the window turns.
 */
const wideQuery = "(min-width: 840px) and (orientation: landscape), (min-width: 1024px)";

function useWide() {
  return useSyncExternalStore(
    (change) => {
      const list = matchMedia(wideQuery);
      list.addEventListener("change", change);
      return () => list.removeEventListener("change", change);
    },
    () => matchMedia(wideQuery).matches,
    () => false,
  );
}

type Section =
  | "interface"
  | "text"
  | "memorize"
  | "backup"
  | "offline"
  | "tour"
  | "share"
  | "feedback"
  | "about";
/** The sections of the list pane, in the order of the single list; the gaps between groups part them. */
const sectionGroups: Section[][] = [
  ["interface", "text", "memorize", "backup"],
  ["offline", "tour", "share", "feedback", "about"],
];
// The icons the same features carry elsewhere: the display button, the reading and memorization modes.
const sectionIcons: Record<Section, LucideIcon> = {
  interface: SlidersHorizontal,
  text: BookOpen,
  memorize: EyeOff,
  backup: Archive,
  offline: Download,
  // A play symbol, never mirrored: the tour plays, it does not point anywhere.
  tour: Play,
  share: Share2,
  feedback: Mail,
  about: Info,
};
const sectionTitles = {
  interface: "Reader.interface",
  text: "Reader.font",
  memorize: "Reader.memorize",
  backup: "Backup.title",
  offline: "ScrollNav.offline",
  tour: "Reader.tour",
  share: "Reader.shareApp",
  feedback: "Reader.feedback",
  about: "Reader.about",
} as const satisfies Record<Section, string>;
/** The sections that open something of their own instead of rows in the left pane. */
const opens = new Set<Section>(["tour", "share", "feedback"]);

// Offline reading needs a service worker, which only the production build registers (offline.tsx).
const offlineSupported = () =>
  "serviceWorker" in navigator && "caches" in window && process.env.NODE_ENV === "production";

export function SettingsSheet({
  onClose,
  catalog,
  preferences,
  practiceOnly = false,
}: {
  onClose: () => void;
  catalog: Catalog;
  preferences: Preferences;
  practiceOnly?: boolean;
}) {
  const t = useTranslations();
  const wide = useWide() && !practiceOnly;
  const [chosen, choose] = useState<Section>("interface");
  const [panel, setPanel] = useState<"about" | "tour">();
  const share = useShareApp();
  const feedback = useFeedback();
  const title = (section: Section) => t(sectionTitles[section]);
  const rows = (section: Section) => (
    <SectionRows
      catalog={catalog}
      section={section}
      preferences={preferences}
      share={share}
      feedback={feedback}
    />
  );
  return (
    <Sheet
      title={t(practiceOnly ? "Practice.settings" : "Reader.settings")}
      onClose={onClose}
      size={wide ? "full" : undefined}
    >
      {wide ? (
        <div className="settings settings-panes">
          <nav className="settings-sections" aria-label={t("ScrollNav.sections")}>
            {sectionGroups.map((group) => (
              <div className="settings-group" key={group[0]}>
                {group
                  .filter((section) => section !== "offline" || offlineSupported())
                  .map((section) => {
                    const Icon = sectionIcons[section];
                    const opening = opens.has(section);
                    return (
                      <Fragment key={section}>
                        <button
                          type="button"
                          className="settings-section"
                          aria-pressed={opening ? undefined : chosen === section}
                          onClick={() => {
                            if (section === "tour") setPanel("tour");
                            else if (section === "share") void share.run();
                            else if (section === "feedback") feedback.run();
                            else choose(section);
                          }}
                        >
                          <Icon aria-hidden="true" />
                          <span className="flex-1">{title(section)}</span>
                          {opening && <Chevron />}
                        </button>
                        {/* Under its own button, where the reader is looking when the mail app does not open. */}
                        {section === "feedback" && <FeedbackStatus feedback={feedback} />}
                      </Fragment>
                    );
                  })}
                {group.includes("share") && <ShareStatus share={share} />}
              </div>
            ))}
          </nav>
          <div className="settings-detail settles" key={chosen}>
            <h3>{title(chosen)}</h3>
            {rows(chosen)}
          </div>
        </div>
      ) : (
        <div className="settings settings-list">
          {!practiceOnly &&
            (["interface", "text"] as const).map((section) => (
              <Fragment key={section}>
                <h3>{title(section)}</h3>
                {rows(section)}
              </Fragment>
            ))}
          <h3>{title("memorize")}</h3>
          {rows("memorize")}
          {!practiceOnly && (
            <>
              <h3>{title("backup")}</h3>
              {rows("backup")}
              <h3>{t("Reader.other")}</h3>
              <div className="settings-group">
                <Offline />
                <LinkRow title={t("Reader.tour")} onClick={() => setPanel("tour")} />
                <ShareRow share={share} />
                <FeedbackRow feedback={feedback} />
                <LinkRow title={t("Reader.about")} onClick={() => setPanel("about")} />
              </div>
            </>
          )}
        </div>
      )}
      {panel === "tour" && (
        <Tour replay preferences={preferences} onClose={() => setPanel(undefined)} />
      )}
      {panel === "about" && (
        <Sheet title={t("Reader.about")} onClose={() => setPanel(undefined)}>
          <div className="settings p-4">
            <div className="settings-group">
              <About />
            </div>
          </div>
        </Sheet>
      )}
    </Sheet>
  );
}

/** The rows of one section, in the single list as in the left pane. */
function SectionRows({
  section,
  catalog,
  preferences,
  share,
  feedback,
}: {
  section: Section;
  catalog: Catalog;
  preferences: Preferences;
  share: ReturnType<typeof useShareApp>;
  feedback: ReturnType<typeof useFeedback>;
}) {
  const t = useTranslations();
  const { theme, setTheme } = useTheme();
  const { toggle, prefs, failed } = preferences;
  const option = (
    key: BooleanKey,
    summary: "whiteSummary" | "blackSummary" | "wakeSummary" | "verticalSummary" | "topicsSummary",
  ) => (
    <SwitchRow
      title={t(`Reader.${key}`)}
      summary={t(`ScrollNav.${summary}`)}
      checked={prefs[key]}
      onChange={() => toggle(key)}
    />
  );
  switch (section) {
    case "interface":
      return (
        <div className="settings-group">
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
          <fieldset className="settings-row column">
            <legend className="sr-only">{t("Reader.ornaments")}</legend>
            <span aria-hidden="true">{t("Reader.ornaments")}</span>
            <OrnamentsChoice preferences={preferences} />
          </fieldset>
          {option("white", "whiteSummary")}
          {option("black", "blackSummary")}
          {option("wake", "wakeSummary")}
          {prefs.wake && failed && (
            <p role="alert" className="settings-row text-destructive text-sm">
              {t("Reader.wakeError")}
            </p>
          )}
          {option("vertical", "verticalSummary")}
        </div>
      );
    case "text":
      return <div className="settings-group">{option("topics", "topicsSummary")}</div>;
    case "memorize":
      return (
        <div className="settings-group">
          <PracticeSettings />
        </div>
      );
    case "backup":
      return <BackupRows catalog={catalog} />;
    case "offline":
      return (
        <div className="settings-group">
          <Offline />
        </div>
      );
    case "share":
      return (
        <div className="settings-group">
          <ShareRow share={share} />
        </div>
      );
    case "feedback":
      return (
        <div className="settings-group">
          <FeedbackRow feedback={feedback} />
        </div>
      );
    case "tour":
    case "about":
      return (
        <div className="settings-group">
          <About />
        </div>
      );
  }
}

/** «عن التطبيق»: the app icon beside its name, what it is, and where its text and its pages come from. */
function About() {
  const t = useTranslations();
  return (
    <div className="settings-row column gap-3 py-4">
      <div className="flex items-center gap-4">
        {/* biome-ignore lint/performance/noImgElement: a fixed 56 px SVG, which next/image would not shrink. */}
        <img src="/icon.svg" alt="" width={56} height={56} className="size-14 rounded-2xl" />
        <span className="font-naskh text-2xl font-semibold">{t("Site.name")}</span>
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
 * message is shown to copy by hand. The list pane runs it from its own row, so the state lives above both.
 */
function useShareApp() {
  const t = useTranslations("Reader");
  const [status, setStatus] = useState<"shareAppCopied" | "shareAppError">();
  const text = t("shareAppText", APP_LINKS);
  async function run() {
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
  return { run, status, text };
}

function ShareStatus({ share }: { share: ReturnType<typeof useShareApp> }) {
  const t = useTranslations("Reader");
  if (!share.status) return null;
  return (
    <div role="status" className="settings-row column text-sm">
      {t(share.status)}
      {share.status === "shareAppError" && (
        <p className="wrap-anywhere whitespace-pre-line select-all">{share.text}</p>
      )}
    </div>
  );
}

function ShareRow({ share }: { share: ReturnType<typeof useShareApp> }) {
  const t = useTranslations();
  const id = useId();
  return (
    <>
      <button type="button" className="settings-row" aria-describedby={id} onClick={share.run}>
        <span className="flex-1 text-start">
          <span className="block">{t("Reader.shareApp")}</span>
          <small id={id} className="block text-muted-foreground">
            {t("ScrollNav.shareAppSummary")}
          </small>
        </span>
        <Share2 aria-hidden="true" className="size-5 shrink-0" />
      </button>
      <ShareStatus share={share} />
    </>
  );
}

/**
 * «ملاحظات واقتراحات»: the reader's mail app with the message written (lib/feedback.ts). A browser cannot tell whether
 * a mail app opened, so the address shows under the row once it is pressed, with a button that copies it: a phone
 * has left for its mail app by then, and a computer without one has the address at hand.
 */
function useFeedback() {
  const t = useTranslations("Reader");
  const [shown, setShown] = useState(false);
  const [copied, setCopied] = useState<"copied" | "failed">();
  function run() {
    const { system, browser } = browserDetails(navigator.userAgent);
    const body = t("feedbackBody", { system, browser });
    window.location.href = mailtoLink(FEEDBACK_ADDRESS, t("feedbackSubject"), body);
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
  return { run, shown, copied, copy };
}

function FeedbackStatus({ feedback }: { feedback: ReturnType<typeof useFeedback> }) {
  const t = useTranslations("Reader");
  const shown = useRef<HTMLDivElement>(null);
  // The list may be scrolled so that the fallback opens below the fold.
  useEffect(() => {
    if (feedback.shown) shown.current?.scrollIntoView({ block: "nearest" });
  }, [feedback.shown]);
  if (!feedback.shown) return null;
  return (
    <div ref={shown} className="settings-row column gap-2 text-sm">
      <p>{t("feedbackFallback")}</p>
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
        <span dir="ltr" className="select-all font-medium text-primary">
          {FEEDBACK_ADDRESS}
        </span>
        <button type="button" className="pill ms-auto" onClick={() => void feedback.copy()}>
          {t("feedbackCopy")}
        </button>
      </div>
      <p role="status" className={feedback.copied ? "" : "sr-only"}>
        {feedback.copied === "copied" && t("feedbackCopied")}
        {feedback.copied === "failed" && t("feedbackCopyFailed")}
      </p>
    </div>
  );
}

function FeedbackRow({ feedback }: { feedback: ReturnType<typeof useFeedback> }) {
  const t = useTranslations();
  const id = useId();
  return (
    <>
      <button type="button" className="settings-row" aria-describedby={id} onClick={feedback.run}>
        <span className="flex-1 text-start">
          <span className="block">{t("Reader.feedback")}</span>
          <small id={id} className="block text-muted-foreground">
            {t("ScrollNav.feedbackSummary")}
          </small>
        </span>
        <Mail aria-hidden="true" className="size-5 shrink-0" />
      </button>
      <FeedbackStatus feedback={feedback} />
    </>
  );
}
