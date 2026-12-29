import { useTranslations } from "next-intl";
import { Segmented } from "./segmented";
import type { Preferences } from "./settings";

/**
 * «حركة الصفحات», under the title of the row that holds it in Settings, in the display sheet and in the tour: whether
 * the pages turn or scroll.
 */
export function MotionChoice({
  preferences: { prefs, toggle },
  vertical = prefs.vertical,
  onChoose,
}: {
  preferences: Preferences;
  /** How the pages move now, when that is not what the reader prefers. */
  vertical?: boolean;
  /** Before the choice is kept, also when it is the one there is. */
  onChoose?: () => void;
}) {
  const t = useTranslations("Reader");
  return (
    <Segmented
      label={t("direction")}
      className="even"
      value={vertical ? "vertical" : "horizontal"}
      choices={[
        { value: "horizontal", label: t("horizontal") },
        { value: "vertical", label: t("verticalChoice") },
      ]}
      onChange={(choice) => {
        onChoose?.();
        if (prefs.vertical !== (choice === "vertical")) toggle("vertical");
      }}
    />
  );
}
