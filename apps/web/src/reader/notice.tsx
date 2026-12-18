import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";

/**
 * A short message at the bottom of the reader, above its bar, the snackbar of the native app
 * (`designsystem/Notices.kt`): «نُسخت الآية» after a copy, or why it failed. It is a manual popover, so that it shows
 * in the top layer over the sheet a copy may leave open, and is announced as a status without moving the focus.
 */
const noticeEvent = "aywabayan-notice";
const SHOWN_MS = 2600;

export function notify(message: string) {
  window.dispatchEvent(new CustomEvent<string>(noticeEvent, { detail: message }));
}

export function Notices() {
  const ref = useRef<HTMLDivElement>(null);
  const [message, setMessage] = useState("");
  useEffect(() => {
    let timer = 0;
    function show(event: Event) {
      const popover = ref.current;
      if (!popover) return;
      setMessage((event as CustomEvent<string>).detail);
      clearTimeout(timer);
      // Shown again, it rises above a sheet opened since the last message.
      if (popover.matches(":popover-open")) popover.hidePopover();
      popover.showPopover();
      timer = window.setTimeout(() => popover.hidePopover(), SHOWN_MS);
    }
    window.addEventListener(noticeEvent, show);
    return () => {
      clearTimeout(timer);
      window.removeEventListener(noticeEvent, show);
    };
  }, []);
  return (
    <div
      ref={ref}
      popover="manual"
      role="status"
      className="inset-x-0 top-auto bottom-[calc(6rem+env(safe-area-inset-bottom))] mx-auto max-w-[min(90vw,28rem)] rounded-2xl border-0 bg-foreground px-5 py-3 text-background shadow-lg"
    >
      {message}
    </div>
  );
}

/**
 * Puts [text] on the clipboard. Where the Clipboard API is missing or refused (an insecure origin, an old browser),
 * it falls back to copying a hidden text field, placed in the open sheet: a modal dialog makes the rest of the page
 * inert, and an inert field cannot be selected.
 */
export async function copyText(text: string) {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch {
    const field = document.createElement("textarea");
    field.value = text;
    field.readOnly = true;
    field.style.position = "fixed";
    field.style.opacity = "0";
    const sheets = document.querySelectorAll("dialog[open]");
    (sheets[sheets.length - 1] ?? document.body).append(field);
    try {
      field.select();
      return document.execCommand("copy");
    } catch {
      return false;
    } finally {
      field.remove();
    }
  }
}

/** Copies a text and tells the reader so: [done] when it worked, «تعذّر النسخ» when it did not. */
export function useCopy() {
  const t = useTranslations("Navigation");
  return async (text: string, done: string) => {
    const copied = await copyText(text);
    notify(copied ? done : t("copyFailed"));
    return copied;
  };
}
