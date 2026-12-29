import { expect, it } from "vitest";
import { settingsSearch } from "@/lib/quran";
import messages from "../../messages/ar.json";
import { places, type SettingsText, sections, settings, settingsEntries } from "./settings-catalog";

/** The message a key such as `Practice.level.easy` names. */
function text(key: SettingsText): string {
  const message = key
    .split(".")
    .reduce<unknown>((group, name) => (group as Record<string, unknown>)[name], messages);
  if (typeof message !== "string") throw new Error(`No message ${key}`);
  return message;
}
const search = (support: Parameters<typeof settingsEntries>[1]) =>
  settingsSearch(settingsEntries(text, support));

it("finds every section, setting and place of the web by its own title", () => {
  // The Kotlin search refuses an id it does not know, so this also keeps the names of both sides the same.
  const find = search({
    offline: true,
    undo: true,
    coloured: true,
    vibrates: true,
    accounts: true,
    signedIn: true,
    reminders: true,
    pushes: true,
  });
  for (const [id, { title }] of Object.entries({ ...sections, ...settings, ...places }))
    expect(find(text(title))[0]?.id, id).toBe(id);
  // The words readers look for these with, which no title says as they do.
  const first = (query: string) => find(query)[0]?.id;
  expect(
    [
      "وردي",
      "ختمة",
      "حفظي",
      "اختبار",
      "التمرير العمودي",
      "حجم الخط",
      "حجم النص في التفسير",
      "تفسير",
    ].map(first),
  ).toEqual([
    "WIRD",
    "WIRD",
    "HIFZ_PLAN",
    "TESTS",
    "VERTICAL_SCROLL",
    "TEXT_SIZE",
    "TEXT_SIZE",
    "TAFSIRS",
  ]);
});

it("leads to no row this browser does not show", () => {
  const none = {
    offline: false,
    undo: false,
    coloured: false,
    vibrates: false,
    signedIn: false,
    reminders: false,
    pushes: false,
  };
  const find = search({ ...none, accounts: false });
  const found = [
    "دون اتصال",
    "التراجع عن الاستيراد",
    "كريمية",
    "الاهتزاز",
    "الحساب والمزامنة",
    "الإشعارات",
    "طريقة الحساب",
  ]
    .flatMap(find)
    .map(({ id }) => id);
  expect(found).not.toContain("OFFLINE");
  expect(found).not.toContain("BACKUP_UNDO");
  expect(found).not.toContain("CREAM_BACKGROUND");
  expect(found).not.toContain("VIBRATION");
  expect(found).not.toContain("ACCOUNT");
  expect(found).not.toContain("NOTIFICATIONS");
  expect(found).not.toContain("METHOD");
  // Before signing in the section is there, and its rows are not.
  const signedOut = search({ ...none, accounts: true });
  expect(signedOut("الحساب والمزامنة")[0]?.id).toBe("ACCOUNT");
  expect(signedOut("حذف الحساب").map(({ id }) => id)).not.toContain("DELETE_ACCOUNT");
});
