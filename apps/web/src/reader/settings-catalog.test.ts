import { expect, it } from "vitest";
import { settingsSearch } from "@/lib/quran";
import messages from "../../messages/ar.json";
import { type SettingsText, sections, settings, settingsEntries } from "./settings-catalog";

/** The message a key such as `Practice.level.easy` names. */
function text(key: SettingsText): string {
  const message = key
    .split(".")
    .reduce<unknown>((group, name) => (group as Record<string, unknown>)[name], messages);
  if (typeof message !== "string") throw new Error(`No message ${key}`);
  return message;
}
const search = (support: { offline: boolean; undo: boolean; coloured: boolean }) =>
  settingsSearch(settingsEntries(text, support));

it("finds every section and setting of the web by its own title", () => {
  // The Kotlin search refuses an id it does not know, so this also keeps the names of both sides the same.
  const find = search({ offline: true, undo: true, coloured: true });
  for (const [id, { title }] of Object.entries({ ...sections, ...settings }))
    expect(find(text(title))[0]?.id, id).toBe(id);
});

it("leads to no row this browser does not show", () => {
  const find = search({ offline: false, undo: false, coloured: false });
  const found = [...find("دون اتصال"), ...find("التراجع عن الاستيراد"), ...find("كريمية")].map(
    ({ id }) => id,
  );
  expect(found).not.toContain("OFFLINE");
  expect(found).not.toContain("BACKUP_UNDO");
  expect(found).not.toContain("CREAM_BACKGROUND");
});
