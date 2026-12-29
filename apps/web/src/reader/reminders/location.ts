import type { ReminderBook } from "@/lib/quran/reminders";
import { readReminders, saveReminders } from "./store";

/** The city of the settings that stands for the reader's own position. */
export const deviceCity = "device";
/** A position older than this is looked up again when the site opens: the reader may have travelled. */
const refreshAfter = 6 * 60 * 60 * 1000;

/** About a kilometre, all that the times need. */
const rounded = (degrees: number) => Math.round(degrees * 100) / 100;

const position = () =>
  new Promise<GeolocationPosition>((resolve, reject) =>
    navigator.geolocation.getCurrentPosition(resolve, reject, {
      enableHighAccuracy: false,
      timeout: 20_000,
      maximumAge: 10 * 60 * 1000,
    }),
  );

/** Takes the times of where the reader is, which stays in this browser. Rejects with a `GeolocationPositionError`. */
export async function locate(book: ReminderBook, wanted = () => true) {
  const { coords } = await position();
  if (!wanted()) return;
  saveReminders(book, {
    city: deviceCity,
    device: {
      latitude: rounded(coords.latitude),
      longitude: rounded(coords.longitude),
      zone: Intl.DateTimeFormat().resolvedOptions().timeZone,
      atMillis: Date.now(),
    },
  });
}

/** Follows a reader who travelled, without ever asking for the access: only where it was given before. */
export async function followLocation(book: ReminderBook) {
  const chosen = () => readReminders(book).city === deviceCity;
  const { device } = readReminders(book);
  if (!chosen() || (device && Date.now() - device.atMillis < refreshAfter)) return;
  try {
    const { state } = await navigator.permissions.query({ name: "geolocation" });
    // A city chosen meanwhile wins over a position still on its way.
    if (state === "granted") await locate(book, chosen);
  } catch {
    // The last position still gives the times.
  }
}
