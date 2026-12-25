import { useTranslations } from "next-intl";
import { Segmented } from "../segmented";
import type { Preferences } from "../settings";

/** «في محفوظي» or «في القرآن كله»: where the lines under similar words compare, for a reader who memorized something. */
export function SimilarScope({ preferences: { prefs, toggle } }: { preferences: Preferences }) {
  const t = useTranslations("Similar");
  return (
    <Segmented
      label={t("scope")}
      className="even"
      value={prefs.similarEverywhere ? "everywhere" : "memorized"}
      choices={[
        { value: "memorized", label: t("scopeMemorized") },
        { value: "everywhere", label: t("scopeEverywhere") },
      ]}
      onChange={(choice) => {
        if (prefs.similarEverywhere !== (choice === "everywhere")) toggle("similarEverywhere");
      }}
    />
  );
}
