import { localized } from "@/i18n/full";

// The split points of the features, one for each, whoever opens it or loads it ahead.
//
// What is drawn brings its messages with it ([localized]). The parts of the first screen do not wait for them: what the
// controls take later, the turning pages, the text mushaf and the tajweed colours have theirs with the page
// (i18n/first.ts).
export const loadDownloadOffer = localized(() =>
  import("./backup/offer").then((m) => m.DownloadOffer),
);
export const loadListening = localized(() => import("./listening").then((m) => m.Listening));
export const loadRadio = localized(() => import("./radio").then((m) => m.Radio));
export const loadPractice = localized(() => import("./practice").then((m) => m.Practice));
export const loadHifz = localized(() => import("./hifz/hub").then((m) => m.Hifz));
export const loadWirdSheet = localized(() => import("./wird/hub").then((m) => m.WirdSheet));
export const loadProgressScreen = localized(() =>
  import("./progress/screen").then((m) => m.ProgressScreen),
);
export const loadProgressCard = localized(() =>
  import("./progress/card").then((m) => m.ProgressCard),
);
// The count of «وردي» and its chip bring the Kotlin core: only for a reader who has a record of it.
const loadWirdChip = localized(() => import("./wird/in-reader").then((m) => m.WirdChip));
const loadWirdCount = localized(() => import("./wird/in-reader").then((m) => m.WirdCount));
export const loadWird = () =>
  Promise.all([loadWirdChip(), loadWirdCount()]).then(([WirdChip, WirdCount]) => ({
    WirdChip,
    WirdCount,
  }));
export const loadStudySheet = localized(() => import("./study").then((m) => m.StudySheet));
export const loadTafsirPicker = localized(() => import("./study").then((m) => m.TafsirPicker));
export const loadTafsirPage = localized(() => import("./study").then((m) => m.TafsirPage));
// Unpacks a book of الموسوعة القرآنية with the Kotlin core's JSON library: only for a reader who downloads one.
export const loadImportDump = () => import("./study/quranpedia").then((m) => m.importDump);
export const loadImportHosted = () => import("./study/hosted").then((m) => m.importHosted);
export const loadIndexDrawer = localized(() => import("./navigation").then((m) => m.IndexDrawer));
export const loadSearchSheet = localized(() => import("./navigation").then((m) => m.SearchSheet));
export const loadAyahSheet = localized(() => import("./navigation").then((m) => m.AyahSheet));
export const loadSurahInfo = localized(() => import("./surah-info").then((m) => m.SurahInfo));
export const loadTextMushaf = () => import("./study/text-mushaf").then((m) => m.TextMushaf);
export const loadTajweedKey = localized(() => import("./tajweed/key").then((m) => m.TajweedKey));
export const loadDisplaySheet = localized(() => import("./display").then((m) => m.DisplaySheet));
export const loadAutoScrollBar = localized(() =>
  import("./auto-scroll").then((m) => m.AutoScrollBar),
);
export const loadRecitationDock = localized(() =>
  import("./listening/dock").then((m) => m.RecitationDock),
);
// A take of the microphone asks the Kotlin core for the address of its engine: for a reader who has used the voice.
export const loadTake = () => import("./practice/reciter").then((m) => m.startTake);
export const loadPlayer = () => import("./listening/player").then((m) => m.Player);
export const loadSharePage = localized(() => import("./share").then((m) => m.SharePage));
export const loadMediaSession = () =>
  import("./listening/media").then((m) => m.connectMediaSession);
// The scholars' table brings the Kotlin core: for a reader who turned on the lines under the words, which come with the
// record of memorization too, and for one whose offline copy has no list of the ayahs with a card (similar/cards.ts).
export const loadSimilarPlaces = () => import("./similar/table").then((m) => m.loadPlaces);
export const loadSimilarMarks = () => import("./similar/marks").then((m) => m.loadMarks);
export const loadSimilarSheet = localized(() =>
  import("./practice/similar").then((m) => m.SimilarSheet),
);
export const loadTajweedPage = () => import("./tajweed/page").then((m) => m.TajweedPage);
// The turning pages, for a reader who chose them over the vertical scroll (settings.tsx `vertical`).
export const loadPager = () => import("./pager").then((m) => m.Pager);
// The sections of Settings that bring Zod and most of the Kotlin core come as they open; the tour shows once
// (settings.tsx).
export const loadSettingsSheet = localized(() =>
  import("./settings-sheet").then((m) => m.SettingsSheet),
);
export const loadMemorizationRows = localized(() =>
  import("./settings-memorization").then((m) => m.MemorizationRows),
);
export const loadMemorizationSheet = localized(() =>
  import("./settings-memorization").then((m) => m.MemorizationSheet),
);
export const loadMemorizedScope = localized(() =>
  import("./settings-memorization").then((m) => m.MemorizedScope),
);
export const loadReminderRows = localized(() =>
  import("./reminders/section").then((m) => m.ReminderRows),
);
// The plan of the reminders, with the calculation of the times: only for a reader who has any.
export const loadReminders = () => import("./reminders/plan").then((m) => m.keepReminders);
export const loadBackupRows = localized(() => import("./backup/rows").then((m) => m.BackupRows));
export const loadTour = localized(() => import("./tour").then((m) => m.Tour));
export const loadNews = localized(() => import("./news").then((m) => m.News));
// The search of an installed mushaf normalizes with the Kotlin core, which only a search needs (data.ts).
export const loadSearchAyahs = () => import("./search").then((m) => m.searchAyahs);

// The books of the tafsirs by the names links give them: the Kotlin core's table, which only such a link needs.
export const loadBookOfSlug = () => import("@/lib/quran/links").then((m) => m.bookOfSlug);

// Who is signed in, the sync and its section of Settings, with the Kotlin core: for a reader who has an account, or opens
// that section. Settings draws the section, among its own messages: the sync does not wait for them.
export const loadAccount = () =>
  import("@/account").then(({ startAccount, AccountSection }) => ({
    startAccount,
    AccountSection,
  }));
