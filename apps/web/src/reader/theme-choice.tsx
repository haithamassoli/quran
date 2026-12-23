import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import { THEME_OPTIONS } from "@/components/theme-provider";
import { Segmented } from "./segmented";

/** «المظهر», under the title of the row that holds it in Settings, in the display sheet and in the tour. */
export function ThemeChoice() {
  const t = useTranslations("Header");
  const { theme, setTheme } = useTheme();
  return (
    <Segmented
      label={t("theme")}
      value={theme ?? "system"}
      choices={THEME_OPTIONS.map((value) => ({ value, label: t(`themeOptions.${value}`) }))}
      onChange={setTheme}
    />
  );
}
