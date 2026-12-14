import { Bookmark, List, NotebookPen, Star } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { Sheet } from "../sheet";
import { Bookmarks } from "./bookmarks";
import { Choice, QuarterEntry, StorageError, SurahEntry } from "./common";
import type { NavigationProps } from "./library";
import { SavedList } from "./saved";

export { AyahSheet } from "./actions";
export { SearchSheet } from "./search";

const tabs = [
  ["surahs", List],
  ["bookmarks", Bookmark],
  ["favorites", Star],
  ["notes", NotebookPen],
] as const;

export function IndexDrawer(props: NavigationProps) {
  const t = useTranslations("Navigation");
  const [tab, setTab] = useState<(typeof tabs)[number][0]>("surahs");
  return (
    <Sheet title={t("index")} side onClose={props.onClose}>
      {props.library.error && <StorageError />}
      {tab === "surahs" && <IndexLists {...props} />}
      {tab === "bookmarks" && <Bookmarks {...props} />}
      {(tab === "notes" || tab === "favorites") && (
        <SavedList key={tab} notes={tab === "notes"} {...props} />
      )}
      <nav className="mt-auto flex shrink-0 border-t bg-card px-1 py-2" aria-label={t("index")}>
        {tabs.map(([name, Icon]) => (
          <button
            key={name}
            type="button"
            className="group grid flex-1 justify-items-center gap-1 rounded-xl py-1 text-sm font-medium hover:bg-accent aria-pressed:text-primary"
            onClick={() => setTab(name)}
            aria-pressed={tab === name}
          >
            <span className="rounded-full px-4 py-1 group-aria-pressed:bg-primary group-aria-pressed:text-primary-foreground">
              <Icon className="size-5" aria-hidden="true" />
            </span>
            {t(name)}
          </button>
        ))}
      </nav>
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

function IndexLists({ page, catalog, goTo }: NavigationProps) {
  const t = useTranslations("Navigation");
  const [quarters, setQuarters] = useState(false);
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
                      <SurahEntry
                        key={s.surah}
                        surah={s}
                        onClick={() => goTo(s.page)}
                        current={
                          s.surah >= Math.floor(first / 1000) && s.surah <= Math.floor(last / 1000)
                        }
                      />
                    ))}
            </section>
          );
        })}
      </div>
    </>
  );
}
