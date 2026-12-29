import { useTranslations } from "next-intl";
import { SettingsRow } from "../settings-directory";

/** The card before anything is begun: a row like the others, to where one begins. */
export function ProgressStart({ onOpen }: { onOpen: () => void }) {
  const t = useTranslations("Progress");
  return (
    <div className="settings-group">
      <SettingsRow
        id="PROGRESS"
        icon="PROGRESS"
        title={t("title")}
        detail={t("start")}
        onClick={onOpen}
      />
    </div>
  );
}
