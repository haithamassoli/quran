import { radioPrograms } from "@aywabayan/core";

/** The sections of «الإذاعة», in the order of its screen (shared/core radio/RadioProgram.kt `RadioSection`). */
export const radioSections = [
  "mix",
  "reciters",
  "tafsir",
  "sunnah",
  "adhkar",
  "fatwas",
  "tabari",
  "channels",
  "videos",
  "translations",
] as const;
export type RadioSection = (typeof radioSections)[number];

/**
 * One thing to hear or watch in «الإذاعة» (shared/core radio/RadioPrograms.kt): a station, a channel, a part of the read
 * tafsir or a video.
 *
 * @property detail the second line of its row.
 * @property group the heading it stands under in its section.
 * @property live broadcast now: it has no beginning to go back to.
 * @property searchText what a search looks in.
 */
export interface RadioProgram {
  id: string;
  name: string;
  detail: string;
  section: RadioSection;
  group: string | undefined;
  url: string;
  live: boolean;
  picture: boolean;
  searchText: string;
}

let programs: RadioProgram[] | undefined;

/** Everything there is to hear, section by section. */
export function radioCatalog(): readonly RadioProgram[] {
  programs ??= radioPrograms().map((info) => ({
    id: info.id,
    name: info.name,
    detail: info.detail,
    section: info.section as RadioSection,
    group: info.group ?? undefined,
    url: info.url,
    live: info.live,
    picture: info.picture,
    searchText: info.searchText,
  }));
  return programs;
}

/** What is offered to a listener who has heard nothing of it yet: the station from Saudi Arabia. */
export const firstProgram = (): RadioProgram =>
  findProgram("saudi") ?? (radioCatalog()[0] as RadioProgram);

export const findProgram = (id: string | null) =>
  radioCatalog().find((program) => program.id === id);

export const programsOf = (section: RadioSection) =>
  radioCatalog().filter((program) => program.section === section);

/** The program [step] places from [program] in its section, or nothing past either end. */
export function programBeside(program: RadioProgram, step: 1 | -1): RadioProgram | undefined {
  const all = programsOf(program.section);
  return all[all.indexOf(program) + step];
}
