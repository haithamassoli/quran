import { TriangleAlert } from "lucide-react";
import { useTranslations } from "next-intl";
import { useSyncExternalStore } from "react";
import { LinkRow } from "../link-row";
import { type AccessState, askAccess } from "./permission";
import { delivery, renew } from "./plan";

/**
 * What keeps the reminders from coming, above them all: nothing below works until the reader has seen to it. The button
 * is there only while the browser can still ask; elsewhere the line says what to do instead.
 */
export function Access({ access, on }: { access: AccessState; on: boolean }) {
  const t = useTranslations("Reminders");
  const sent = useSyncExternalStore(delivery.subscribe, delivery.snapshot, () => "idle" as const);
  if (access === "granted")
    return (
      sent !== "idle" && (
        <div className="settings-group reminders-access" role="alert">
          <LinkRow title={t("failed")} summary={t(`${sent}Hint`)} onClick={() => void renew()} />
        </div>
      )
    );
  if (!on) return null;
  const said = access === "denied" ? "blocked" : access === "default" ? "permission" : access;
  return (
    <div className="reminders-warning" role="alert">
      <TriangleAlert className="size-6" aria-hidden="true" />
      <div>
        <strong>{t(said)}</strong>
        <p>{t(`${said}Hint`)}</p>
      </div>
      {access === "default" && (
        <button type="button" className="primary-btn" onClick={() => void askAccess()}>
          {t("allow")}
        </button>
      )}
    </div>
  );
}

/** «تجربة الإشعار», as one looks and sounds on this device, and how long they go on. */
export function Preview({ access }: { access: AccessState }) {
  const t = useTranslations("Reminders");
  const site = useTranslations("Site");
  async function show() {
    if ((access === "default" ? await askAccess() : access) !== "granted") return;
    const registration = await navigator.serviceWorker.ready;
    await registration.showNotification(site("name"), {
      body: t("text.adhkar.0"),
      lang: "ar",
      dir: "rtl",
      icon: "/icons/icon-192.png",
      badge: "/icons/badge-96.png",
      tag: "preview",
      data: { door: "reminders" },
    });
  }
  return (
    <>
      <div className="settings-group mt-4">
        <LinkRow
          title={t("preview")}
          summary={access === "denied" ? t("blockedHint") : t("previewHint")}
          disabled={access === "denied"}
          onClick={() => void show()}
        />
      </div>
      <p className="reminders-note">{t("renewal")}</p>
    </>
  );
}
