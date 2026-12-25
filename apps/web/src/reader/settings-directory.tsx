import {
  Archive,
  BookOpen,
  CircleHelp,
  Cloud,
  EyeOff,
  type LucideIcon,
  Palette,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { server } from "@/account/present";
import { Chevron } from "./link-row";
import { SearchField } from "./search-field";
import {
  isSection,
  type SectionId,
  type SettingId,
  sectionGroups,
  sections,
  settings,
} from "./settings-catalog";

// The icons the same features carry elsewhere: the reading and memorization modes.
const icons: Record<SectionId, LucideIcon> = {
  ACCOUNT: Cloud,
  APPEARANCE: Palette,
  READING: BookOpen,
  MEMORIZATION: EyeOff,
  BACKUP: Archive,
  HELP: CircleHelp,
};

/** Without a server of accounts (src/account/present.ts) there is no section for them. */
const shownGroups: SectionId[][] = sectionGroups.filter(([first]) => first !== "ACCOUNT" || server);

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
  return (
    <nav className="settings-sections" aria-label={t("Settings.sections")}>
      {shownGroups.map((group) => (
        <div className="settings-group" key={group[0]}>
          {group.map((section) => {
            const { title, summary } = sections[section];
            return (
              <Row
                key={section}
                id={section}
                icon={icons[section]}
                title={t(title)}
                detail={t(summary)}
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
  results: { id: SectionId | SettingId; option?: string }[];
  onOpen: (id: SectionId | SettingId) => void;
}) {
  const t = useTranslations();
  return (
    <div className="settings-sections">
      {/* biome-ignore lint/a11y/useSemanticElements: a fieldset names a group of form fields, and these are links. */}
      <div role="group" className="settings-group" aria-label={t("Settings.results")}>
        {results.map(({ id, option }) => {
          const section = isSection(id) ? id : settings[id].section;
          const way = isSection(id)
            ? t(sections[id].summary)
            : [t(sections[section].title), option].filter(Boolean).join(" · ");
          return (
            <Row
              key={id}
              id={id}
              icon={icons[section]}
              title={t(isSection(id) ? sections[id].title : settings[id].title)}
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

function Row({
  id,
  icon: Icon,
  title,
  detail,
  pressed,
  onClick,
}: {
  id: SectionId | SettingId;
  icon: LucideIcon;
  title: string;
  detail: string;
  /** Whether it is the section shown beside the list; absent where the row opens a page. */
  pressed?: boolean;
  onClick: () => void;
}) {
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
