import { SettingsSearch } from "@aywabayan/core";

/** What the search of Settings can lead to: `id` is a `SettingsSection` or a `SettingId` of shared/core. */
export interface SettingsEntry<Id extends string> {
  id: Id;
  title: string;
  /** The title of the section it is in; empty for a section. */
  section: string;
  summary: string;
  /** The names of the choices it offers. */
  options: string[];
}

/**
 * The search of Settings over [entries], best match first, by the shared Kotlin implementation (other words for the
 * same thing, slips, any order). `option` is the choice the query named, when it named one.
 */
export function settingsSearch<Id extends string>(entries: SettingsEntry<Id>[]) {
  const search = new SettingsSearch();
  for (const { id, title, section, summary, options } of entries)
    search.add(id, title, section, summary, options);
  // Every id found is one of those added.
  return (query: string) =>
    search.find(query).map(({ id, option }) => ({ id: id as Id, option: option ?? undefined }));
}
