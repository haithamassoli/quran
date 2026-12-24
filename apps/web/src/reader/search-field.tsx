import { Search, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { useRef } from "react";
import { typedDirection } from "@/lib/typed-direction";
import "./search-field.css";

/** The search over the list of a sheet, the settings or the tafsirs. It stays on screen as they scroll. */
export function SearchField({
  label,
  hint,
  query,
  onQuery,
}: {
  label: string;
  hint: string;
  query: string;
  onQuery: (query: string) => void;
}) {
  const t = useTranslations("Settings");
  const input = useRef<HTMLInputElement>(null);
  return (
    <div className="list-search">
      <label className="list-search-field">
        <Search aria-hidden="true" />
        <input
          ref={input}
          type="text"
          dir={typedDirection(query)}
          value={query}
          aria-label={label}
          placeholder={hint}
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
