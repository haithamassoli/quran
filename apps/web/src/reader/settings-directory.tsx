import {
  Archive,
  Bell,
  BookOpen,
  BookOpenText,
  ChartNoAxesColumn,
  CircleHelp,
  ClipboardCheck,
  Cloud,
  EyeOff,
  Headphones,
  type LucideIcon,
  Palette,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { server } from "@/account/present";
import { Chevron } from "./link-row";
import { useHeldBack } from "./reminders/permission";
import { remindersOffered } from "./reminders/present";
import { SearchField } from "./search-field";
import {
  isPlace,
  isSection,
  type PlaceId,
  places,
  type SectionId,
  sectionGroups,
  sections,
  settings,
  type TargetId,
} from "./settings-catalog";

// The icons the same features carry elsewhere: the modes, and the test among the tools of memorization.
const icons: Record<SectionId | PlaceId, LucideIcon> = {
  ACCOUNT: Cloud,
  APPEARANCE: Palette,
  READING: BookOpen,
  MEMORIZATION: EyeOff,
  NOTIFICATIONS: Bell,
  BACKUP: Archive,
  HELP: CircleHelp,
  TESTS: ClipboardCheck,
  RECITER: Headphones,
  SPEED: Headphones,
  TAFSIRS: BookOpenText,
  PROGRESS: ChartNoAxesColumn,
};

/** Without a server of accounts (src/account/present.ts) or of reminders there is no section for them. */
const shownGroups: SectionId[][] = sectionGroups
  .filter(([first]) => first !== "ACCOUNT" || server)
  .map((group) => group.filter((section) => section !== "NOTIFICATIONS" || remindersOffered));

/** Over the sections and what replaces them while it holds a query. */
export function SettingsSearchField(props: { query: string; onQuery: (query: string) => void }) {
  const t = useTranslations("Settings");
  return <SearchField label={t("search")} hint={t("searchHint")} {...props} />;
}

/**
 * The sections as large rows, each with a line on what is in it. Beside its rows on a wide window the [chosen] one is
 * filled; elsewhere none is chosen, and each opens a page.
 */
export function SettingsDirectory({
  chosen,
  onOpen,
}: {
  chosen?: SectionId;
  onOpen: (section: SectionId) => void;
}) {
  const t = useTranslations();
  const heldBack = useHeldBack();
  return (
    <nav className="settings-sections" aria-label={t("Settings.sections")}>
      {shownGroups.map((group) => (
        <div className="settings-group" key={group[0]}>
          {group.map((section) => {
            const { title, summary } = sections[section];
            return (
              <SettingsRow
                key={section}
                id={section}
                icon={section}
                title={t(title)}
                detail={t(section === "NOTIFICATIONS" && heldBack ? "Reminders.heldBack" : summary)}
                pressed={chosen && chosen === section}
                onClick={() => onOpen(section)}
              />
            );
          })}
        </div>
      ))}
    </nav>
  );
}

/** What the search found, the best first: each under its own name with the way to it. The rows only open a place. */
export function SettingsResults({
  results,
  onOpen,
}: {
  /** Where each leads, and the choice the query named. */
  results: { id: TargetId; option?: string }[];
  onOpen: (id: TargetId) => void;
}) {
  const t = useTranslations();
  return (
    <div className="settings-sections">
      {/* biome-ignore lint/a11y/useSemanticElements: a fieldset names a group of form fields, and these are links. */}
      <div role="group" className="settings-group" aria-label={t("Settings.results")}>
        {results.map(({ id, option }) => {
          const { icon, title, way } = isPlace(id)
            ? { icon: id, title: places[id].title, way: t(places[id].way) }
            : isSection(id)
              ? { icon: id, title: sections[id].title, way: t(sections[id].summary) }
              : {
                  icon: settings[id].section,
                  title: settings[id].title,
                  way: [t(sections[settings[id].section].title), option]
                    .filter(Boolean)
                    .join(" · "),
                };
          return (
            <SettingsRow
              key={id}
              id={id}
              icon={icon}
              title={t(title)}
              detail={way}
              onClick={() => onOpen(id)}
            />
          );
        })}
      </div>
      {/* There before it has anything to say, or a screen reader would not hear it. */}
      <div role="status" className="settings-none">
        {results.length === 0 && (
          <>
            <p className="font-semibold">{t("Settings.none")}</p>
            <p className="text-muted-foreground text-sm">{t("Settings.noneHint")}</p>
          </>
        )}
      </div>
    </div>
  );
}

export function SettingsRow({
  id,
  icon,
  title,
  detail,
  pressed,
  onClick,
}: {
  id: TargetId;
  /** Whose icon it has: a setting has the one of its section. */
  icon: SectionId | PlaceId;
  title: string;
  detail: string;
  /** Whether it is the section shown beside the list; absent where the row opens a page. */
  pressed?: boolean;
  onClick: () => void;
}) {
  const Icon = icons[icon];
  return (
    <button
      type="button"
      className="settings-section"
      data-opens={id}
      aria-label={title}
      aria-description={detail}
      aria-pressed={pressed}
      onClick={onClick}
    >
      <Icon aria-hidden="true" />
      <span className="min-w-0 flex-1">
        {title}
        <small className="block">{detail}</small>
      </span>
      {pressed === undefined && <Chevron />}
    </button>
  );
}
