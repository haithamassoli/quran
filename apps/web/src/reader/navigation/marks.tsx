/**
 * The symbol in the medallion of a marked ayah, in place of its number (native `reader/rendering/SavedMarks.kt`):
 * a bookmark, the star of a favorite or the note of an ayah with a note, in the badge colour that goes with the
 * ayah's tint (`--highlight-x` gives `--bookmark-x`, navigation/bookmarks.css). The note is the native app's own
 * symbol, a page with two lines and a folded corner, so both apps mark a note alike.
 */
import { Bookmark, Star } from "lucide-react";
import { savedMark } from "./library";

export function SavedSymbol({ tint }: { tint: string }) {
  const mark = savedMark(tint);
  const style = { color: tint.replace("--highlight-", "--bookmark-") };
  if (mark === "favorite")
    return <Star aria-hidden="true" size="54%" fill="currentColor" style={style} />;
  if (mark === "note")
    return (
      <svg
        aria-hidden="true"
        viewBox="0 0 24 24"
        width="48%"
        height="48%"
        fill="currentColor"
        style={style}
      >
        <path
          fillRule="evenodd"
          d="M5 2h14q2 0 2 2v11l-7 7H5q-2 0-2-2V4q0-2 2-2Zm2 5v2h10V7Zm0 4v2h8v-2Zm7 4v5l5-5Z"
        />
      </svg>
    );
  return <Bookmark aria-hidden="true" size="54%" fill="currentColor" style={style} />;
}
