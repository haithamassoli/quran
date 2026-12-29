import { useTranslations } from "next-intl";
import { useSyncExternalStore } from "react";
import { LinkRow } from "../link-row";
import { delivery, renew } from "./plan";
import { pushSupported } from "./present";

/** Whether the reminders can come: `install` where they only do for a site on the Home Screen. */
type AccessState = NotificationPermission | "install" | "unsupported";

const changed = "aywabayan.reminders.access";

/** Safari on an iPhone or an iPad has pushes for a site on the Home Screen alone. An iPad says it is a Mac. */
const onApplePhone = () =>
  /iPhone|iPad|iPod/.test(navigator.userAgent) ||
  (navigator.userAgent.includes("Macintosh") && navigator.maxTouchPoints > 1);

function access(): AccessState {
  if (pushSupported()) return Notification.permission;
  const installed = matchMedia("(display-mode: standalone)").matches;
  return onApplePhone() && !installed ? "install" : "unsupported";
}

function subscribe(notify: () => void) {
  window.addEventListener(changed, notify);
  // The settings of the browser are another window.
  window.addEventListener("focus", notify);
  document.addEventListener("visibilitychange", notify);
  let status: PermissionStatus | undefined;
  navigator.permissions?.query({ name: "notifications" }).then(
    (found) => {
      status = found;
      found.addEventListener("change", granted);
    },
    () => {},
  );
  const granted = () => {
    notify();
    if (access() === "granted") void renew();
  };
  return () => {
    window.removeEventListener(changed, notify);
    window.removeEventListener("focus", notify);
    document.removeEventListener("visibilitychange", notify);
    status?.removeEventListener("change", granted);
  };
}

export const useAccess = () => useSyncExternalStore(subscribe, access, () => "default" as const);

/** Asks for the permission, in the press that needs it, and sends the times once it is given. */
export async function askAccess() {
  const answer = await Notification.requestPermission();
  window.dispatchEvent(new Event(changed));
  if (answer === "granted") await renew();
  return answer;
}

/** What keeps the reminders from coming, above them all: nothing below works until the reader has seen to it. */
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
  if (access === "default")
    return (
      <div className="settings-group reminders-access">
        <LinkRow
          title={t("permission")}
          summary={t("permissionHint")}
          onClick={() => void askAccess()}
        />
      </div>
    );
  const said = access === "denied" ? "blocked" : access;
  return (
    <div className="settings-group reminders-access">
      <div className="settings-row column gap-1!">
        <strong>{t(said)}</strong>
        <small className="m-0! text-muted-foreground">{t(`${said}Hint`)}</small>
      </div>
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
