import {
  Archive,
  BookOpen,
  CircleHelp,
  EyeOff,
  type LucideIcon,
  Palette,
  Search,
  X,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useRef } from "react";
import { Chevron } from "./link-row";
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
  APPEARANCE: Palette,
  READING: BookOpen,
  MEMORIZATION: EyeOff,
  BACKUP: Archive,
  HELP: CircleHelp,
};

/** Over the sections and what replaces them while it holds a query; it stays on screen as they scroll. */
export function SettingsSearchField({
  query,
  onQuery,
}: {
  query: string;
  onQuery: (query: string) => void;
}) {
  const t = useTranslations("Settings");
  const input = useRef<HTMLInputElement>(null);
  return (
    <div className="settings-search">
      <label className="settings-field">
        <Search aria-hidden="true" />
        <input
          ref={input}
          type="text"
          // Empty, it takes the page's direction, for the hint to stand at the start.
          dir={query ? "auto" : undefined}
          value={query}
          aria-label={t("search")}
          placeholder={t("searchHint")}
          autoComplete="off"
          enterKeyHint="search"
          onChange={(e) => onQuery(e.target.value)}
          onKeyDown={(e) => {
            // The first Escape empties the field; the next one is the sheet's (sheet.tsx).
            if (e.key !== "Escape" || !query) return;
            e.preventDefault();
            onQuery("");
          }}
        />
        {query && (
          <button
            type="button"
            className="icon-btn plain"
            aria-label={t("searchClear")}
            onClick={() => {
              onQuery("");
              input.current?.focus();
            }}
          >
            <X />
          </button>
        )}
      </label>
    </div>
  );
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
      {sectionGroups.map((group) => (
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
