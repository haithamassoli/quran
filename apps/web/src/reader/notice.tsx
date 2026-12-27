import { useEffect, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";

/**
 * A short message at the bottom of the reader, above its bar, the snackbar of the native app
 * (`designsystem/Notices.kt`): «نُسخت الآية» after a copy, or why it failed. It is a manual popover, so that it shows
 * in the top layer over the sheet a copy may leave open. A modal sheet hides everything outside it from assistive
 * technology, the popover included, so while one is open the message is read out from that sheet's own status
 * region (sheet.tsx `data-notice`) and the popover only shows it.
 */
const noticeEvent = "aywabayan-notice";
const SHOWN_MS = 2600;

export function notify(message: string) {
  window.dispatchEvent(new CustomEvent<string>(noticeEvent, { detail: message }));
}

/** Has the open sheet, the one on top, read [text] out, and no other. Answers its region; nothing without a sheet. */
export function readInSheet(text: string) {
  for (const other of document.querySelectorAll("[data-notice]")) other.textContent = "";
  // The sheet opened last is the one on top, its portal the last in the document.
  const open = document.querySelectorAll<HTMLElement>("dialog[open] [data-notice]");
  const region = open[open.length - 1];
  if (region) region.textContent = text;
  return region;
}

export function Notices() {
  const ref = useRef<HTMLDivElement>(null);
  const [message, setMessage] = useState("");
  const [inSheet, setInSheet] = useState(false);
  useEffect(() => {
    let timer = 0;
    function show(event: Event) {
      const popover = ref.current;
      if (!popover) return;
      const text = (event as CustomEvent<string>).detail;
      setInSheet(!!readInSheet(text));
      setMessage(text);
      clearTimeout(timer);
      // Safari 16 has none: there the message stands over the page, but under a sheet, while there is one.
      if (popover.showPopover) {
        // Shown again, it rises above a sheet opened since the last message.
        if (popover.matches(":popover-open")) popover.hidePopover();
        popover.showPopover();
      }
      timer = window.setTimeout(() => {
        popover.hidePopover?.();
        setMessage("");
        readInSheet("");
      }, SHOWN_MS);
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
      role={inSheet ? undefined : "status"}
      aria-hidden={inSheet || undefined}
      className="fixed not-supports-[selector(:popover-open)]:empty:hidden inset-x-0 top-auto bottom-[calc(6rem+env(safe-area-inset-bottom))] z-10 mx-auto w-fit max-w-[min(90vw,28rem)] rounded-2xl border-0 bg-foreground px-5 py-3 text-background shadow-lg"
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
async function copyText(text: string) {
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
  const t = useFirstTranslations("Navigation");
  return async (text: string, done: string) => {
    const copied = await copyText(text);
    notify(copied ? done : t("copyFailed"));
    return copied;
  };
}
