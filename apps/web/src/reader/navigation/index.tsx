import { Toggle } from "@ui-sdk/react/toggle";
import { Bookmark, Highlighter, Info, NotebookPen, Star } from "lucide-react";
import { useTranslations } from "next-intl";
import { Activity, useState } from "react";
import { IndexIcon } from "@/components/index-icon";
import { ChoiceGroup } from "../choice-group";
import { Sheet } from "../sheet";
import { railsQuery, useMedia } from "../window-shape";
import { Bookmarks } from "./bookmarks";
import { Choice, QuarterEntry, StorageError, SurahEntry, useQuarterTexts } from "./common";
import { HighlightList } from "./highlights";
import type { NavigationProps } from "./library";
import { Notes } from "./notes";
import { Favorites } from "./saved";
import "./index.css";

export { AyahSheet } from "./actions";
export { SearchSheet } from "./search";

const tabs = [
  ["surahs", IndexIcon],
  ["bookmarks", Bookmark],
  ["favorites", Star],
  ["notes", NotebookPen],
  ["highlights", Highlighter],
] as const;
type Tab = (typeof tabs)[number][0];

/**
 * «الفهرس» (native `index/IndexDrawer.kt` and `reader/IndexDrawerHost.kt`): it slides in from the right, its rounded
 * edge towards the page. On a phone held upright the five tabs sit at its top and it covers most of the page over a
 * dark scrim. Where the reader's bars stand as rails (a wide window, or a phone on its side) the tabs become a rail
 * at its right edge, icon over label, the chosen one filled, and the lists keep the whole height; the scrim is
 * light, so the page stays readable beside the index, and a click on it closes the drawer. A window wide enough for
 * two panes gives the drawer the room beside the page (index.css).
 *
 * The chosen tab stays when the window changes between the two layouts, as when a phone turns.
 */
export function IndexDrawer(props: NavigationProps) {
  const t = useTranslations("Navigation");
  const s = useTranslations("ScrollNav");
  const [tab, setTab] = useState<Tab>("surahs");
  // The tabs stand as a rail wherever the reader's bars do (window-shape.ts `rails`).
  const rail = useMedia(railsQuery);
  // A group of its own in each place, so that its arrows run the way its tabs do: across, or down the rail.
  const choices = (className: string) => (
    <ChoiceGroup
      className={className}
      aria-label={s("indexTabs")}
      orientation={rail ? "vertical" : "horizontal"}
      value={tab}
      onChange={(name) => setTab(name as Tab)}
    >
      {tabs.map(([name, Icon]) => (
        <Toggle key={name} value={name} className="index-tab">
          <span className="index-tab-icon">
            <Icon aria-hidden="true" />
          </span>
          {t(name)}
        </Toggle>
      ))}
    </ChoiceGroup>
  );
  return (
    <Sheet title={t("index")} side onClose={props.onClose}>
      <div className="index-drawer">
        {!rail && choices("index-tabs")}
        <div className="index-body">
          {rail && choices("index-rail")}
          <div className="index-lists">
            {props.library.error && <StorageError />}
            {tab === "surahs" && <IndexLists {...props} />}
            {tab === "bookmarks" && <Bookmarks {...props} />}
            {tab === "favorites" && <Favorites {...props} />}
            {/* Kept, so that the filter and the order of a list last while the reader looks at the other one. */}
            <Activity mode={tab === "notes" ? "visible" : "hidden"}>
              <Notes {...props} />
            </Activity>
            <Activity mode={tab === "highlights" ? "visible" : "hidden"}>
              <HighlightList {...props} />
            </Activity>
          </div>
        </div>
      </div>
    </Sheet>
  );
}

// The sheet's dialog opens in an effect. Wait for layout before scrolling the selected row.
function revealCurrent(list: HTMLDivElement | null) {
  if (!list) return;
  const frame = requestAnimationFrame(() => {
    list.querySelector('[aria-current="location"]')?.scrollIntoView({ block: "nearest" });
  });
  return () => cancelAnimationFrame(frame);
}

function startKey(entry: { surah: number; ayah?: number }) {
  return entry.surah * 1000 + (entry.ayah ?? 1);
}

function IndexLists({ page, catalog, goTo, onSurah }: NavigationProps) {
  const t = useTranslations("Navigation");
  const r = useTranslations("Reader");
  const [quarters, setQuarters] = useState(false);
  const textOf = useQuarterTexts(catalog);
  const first = page.ayahs[0]?.key ?? 0;
  const last = page.ayahs.at(-1)?.key ?? 0;
  const focus = `${first}-${quarters}`;

  return (
    <>
      <Choice labels={[t("surahs"), t("quarters")]} second={quarters} onChange={setQuarters} />
      <div
        className="settles min-h-0 flex-1 overflow-y-auto bg-background px-2 pb-2"
        key={focus}
        ref={revealCurrent}
      >
        {catalog.juz.map((juz, i) => {
          const nextJuz = catalog.juz[i + 1];
          return (
            <section key={juz.juz}>
              <h3>
                <button
                  type="button"
                  onClick={() => goTo(juz.page)}
                  className="min-h-11 w-full rounded-xl px-3 text-start text-sm font-semibold text-primary hover:bg-accent"
                >
                  {juz.name}
                </button>
              </h3>
              {quarters
                ? catalog.quarters
                    .filter((q) => q.juz === juz.juz)
                    .map((q) => {
                      const next = catalog.quarters[q.quarter];
                      return (
                        <QuarterEntry
                          key={q.quarter}
                          quarter={q}
                          text={textOf(q)}
                          catalog={catalog}
                          onClick={() => goTo(q.page)}
                          current={startKey(q) <= last && (!next || startKey(next) > first)}
                        />
                      );
                    })
                : catalog.surahs
                    .filter(
                      (s) =>
                        startKey(s) >= startKey(juz) &&
                        (!nextJuz || startKey(s) < startKey(nextJuz)),
                    )
                    .map((s) => (
                      <div key={s.surah} className="flex items-center">
                        <SurahEntry
                          surah={s}
                          onClick={() => goTo(s.page)}
                          current={
                            s.surah >= Math.floor(first / 1000) &&
                            s.surah <= Math.floor(last / 1000)
                          }
                        />
                        <button
                          type="button"
                          className="icon-btn size-12"
                          aria-label={r("surahInfo", { name: s.name })}
                          title={r("surahInfo", { name: s.name })}
                          aria-haspopup="dialog"
                          onClick={() => onSurah(s.surah)}
                        >
                          <Info aria-hidden="true" />
                        </button>
                      </div>
                    ))}
            </section>
          );
        })}
      </div>
    </>
  );
}
