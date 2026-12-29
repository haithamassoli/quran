import { Check, LocateFixed, RotateCw } from "lucide-react";
import { useTranslations } from "next-intl";
import { useMemo, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import type { ReminderBook } from "@/lib/quran/reminders";
import { SearchField } from "../search-field";
import { Sheet } from "../sheet";
import { deviceCity, locate } from "./location";
import type { Place, Settings } from "./model";
import type { Save } from "./section";

/** «عمّان، الأردن»; for a position away from every city, its coordinates. */
function usePlace(book: ReminderBook, settings: Settings) {
  const t = useTranslations("Reminders");
  const { name, country, latitude, longitude }: Place = JSON.parse(
    book.place(JSON.stringify(settings)),
  );
  // Isolated: the minus sign of a place in the south or the west stays before its number.
  return name
    ? t("place", { city: name, country: country ?? "" })
    : `\u2066${formatNumber(latitude)}\u2069، \u2066${formatNumber(longitude)}\u2069`;
}

export function usePlaceLabel(book: ReminderBook, settings: Settings) {
  const t = useTranslations("Reminders");
  const place = usePlace(book, settings);
  return settings.city === deviceCity ? t("devicePlace", { place }) : place;
}

/** Enough to choose from; the whole list is more than a thousand rows. */
const shown = 60;

/** A city is chosen with one press, which closes the sheet; the reader's own position takes a request and stays open. */
export function LocationSheet({
  book,
  settings,
  save,
  onClose,
}: {
  book: ReminderBook;
  settings: Settings;
  save: Save;
  onClose: () => void;
}) {
  const t = useTranslations("Reminders");
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<"locating" | "locationDenied" | "locationFailed">();
  const place = usePlace(book, settings);
  const here = settings.city === deviceCity;
  // A city chosen, or the sheet closed, before the position came.
  const wanted = useRef(true);
  const cities = useMemo(() => {
    const found = book.cities(query);
    const chosen = found.find(({ id }) => id === settings.city);
    // Before a search the chosen city leads the list, where the reader sees that it is the one in use.
    const listed =
      !query.trim() && chosen ? [chosen, ...found.filter((city) => city !== chosen)] : found;
    return listed.slice(0, shown);
  }, [book, query, settings.city]);
  async function find() {
    setStatus("locating");
    try {
      await locate(book, () => wanted.current);
      setStatus(undefined);
    } catch (error) {
      const denied = error instanceof GeolocationPositionError && error.code === 1;
      setStatus(denied ? "locationDenied" : "locationFailed");
    }
  }
  function leave() {
    wanted.current = false;
    onClose();
  }
  return (
    <Sheet title={t("location")} onClose={leave}>
      <div className="settings settings-list">
        <div className="settings-group">
          <button
            type="button"
            className="settings-row"
            aria-pressed={here}
            disabled={status === "locating"}
            onClick={() => void find()}
          >
            <LocateFixed aria-hidden="true" className="size-5 shrink-0 text-primary" />
            <span className="flex-1">
              {t("deviceLocation")}
              <small role="status" className="block text-muted-foreground">
                {status ? t(status) : here ? place : t("deviceHint")}
              </small>
            </span>
            {here && (
              <RotateCw
                aria-label={t("refreshLocation")}
                className="size-5 shrink-0 text-primary"
              />
            )}
          </button>
        </div>
        <div className="py-3">
          <SearchField
            label={t("searchCity")}
            hint={t("searchCity")}
            query={query}
            onQuery={setQuery}
          />
        </div>
        <h3>{t("cities")}</h3>
        <ul className="settings-group" aria-label={t("cities")}>
          {cities.map(({ id, name, country }) => (
            <li key={id} className="p-0!">
              <button
                type="button"
                className="settings-row w-full"
                aria-pressed={id === settings.city}
                onClick={() => {
                  save({ city: id });
                  leave();
                }}
              >
                <span className="flex-1">
                  {name}
                  <small className="block text-muted-foreground">{country}</small>
                </span>
                {id === settings.city && (
                  <Check aria-hidden="true" className="size-5 shrink-0 text-primary" />
                )}
              </button>
            </li>
          ))}
        </ul>
        <p role="status" className="settings-none">
          {cities.length === 0 && t("noCity")}
        </p>
      </div>
    </Sheet>
  );
}
