import { useEffect, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { cookie } from "./cookie";
import "./notice.css";

/**
 * A short message at the bottom of the reader, above its bar, the snackbar of the native app
 * (`designsystem/Notices.kt`): «نُسخت الآية» after a copy, or why it failed. It is a manual popover, so that it shows
 * in the top layer over the sheet a copy may leave open. A modal sheet hides everything outside it from assistive
 * technology, the popover included, so while one is open the message is read out from that sheet's own status
 * region (sheet.tsx `data-notice`) and the popover only shows it.
 */
const noticeEvent = "aywabayan-notice";
const withdrawal = "aywabayan-notice-withdrawn";
const SHOWN_MS = 2600;
/** With something to press, long enough to read it and get there. */
const ASKING_MS = 8000;

interface NoticeAction {
  label: string;
  act: () => void;
}

interface Notice {
  text: string;
  /** The second line of something the reader completed, which gives the message the look kept for that. */
  line?: string;
  action?: NoticeAction;
}

function send(detail: Notice) {
  window.dispatchEvent(new CustomEvent<Notice>(noticeEvent, { detail }));
}

/**
 * Shows [text], with a button for [action], which a message under an open sheet does not have: the sheet would keep the
 * press from it. Returns what takes the message away again, while it is still the one shown.
 */
export function notify(text: string, action?: NoticeAction) {
  const notice = { text, action };
  send(notice);
  return () => {
    window.dispatchEvent(new CustomEvent<Notice>(withdrawal, { detail: notice }));
  };
}

/** Says that the reader completed something they worked for, as the wird of the day: [text] over [line]. */
export function celebrate(text: string, line: string) {
  send({ text, line });
}

/** The shape a clean recitation has in its review, around the check. */
const achieved = cookie(46, 3.5);

const sheetRegion = "dialog[open] [data-notice]";

/** Whether a sheet is open, over which a message has no button. */
export const underSheet = () => document.querySelector(sheetRegion) !== null;

/** Has the open sheet, the one on top, read [text] out, and no other. Answers its region; nothing without a sheet. */
export function readInSheet(text: string) {
  for (const other of document.querySelectorAll("[data-notice]")) other.textContent = "";
  // The sheet opened last is the one on top, its portal the last in the document.
  const open = document.querySelectorAll<HTMLElement>(sheetRegion);
  const region = open[open.length - 1];
  if (region) region.textContent = text;
  return region;
}

export function Notices() {
  const ref = useRef<HTMLDivElement>(null);
  const [message, setMessage] = useState<Notice>();
  const [inSheet, setInSheet] = useState(false);
  const hide = useRef(() => {});
  useEffect(() => {
    let timer = 0;
    let shown: Notice | undefined;
    hide.current = () => {
      clearTimeout(timer);
      shown = undefined;
      ref.current?.hidePopover?.();
      setMessage(undefined);
      readInSheet("");
    };
    const withdraw = (event: Event) => {
      if ((event as CustomEvent<Notice>).detail === shown) hide.current();
    };
    function show(event: Event) {
      const popover = ref.current;
      if (!popover) return;
      const notice = (event as CustomEvent<Notice>).detail;
      setInSheet(!!readInSheet([notice.text, notice.line].filter(Boolean).join("، ")));
      setMessage(notice);
      shown = notice;
      clearTimeout(timer);
      // Safari 16 has none: there the message stands over the page, but under a sheet, while there is one.
      if (popover.showPopover) {
        // Shown again, it rises above a sheet opened since the last message.
        if (popover.matches(":popover-open")) popover.hidePopover();
        popover.showPopover();
      }
      timer = window.setTimeout(hide.current, notice.action ? ASKING_MS : SHOWN_MS);
    }
    window.addEventListener(noticeEvent, show);
    window.addEventListener(withdrawal, withdraw);
    return () => {
      clearTimeout(timer);
      window.removeEventListener(noticeEvent, show);
      window.removeEventListener(withdrawal, withdraw);
    };
  }, []);
  const action = inSheet ? undefined : message?.action;
  return (
    <div
      ref={ref}
      popover="manual"
      role={inSheet ? undefined : "status"}
      aria-hidden={inSheet || undefined}
      className="notice"
      data-achievement={message?.line ? "" : undefined}
      data-action={action ? "" : undefined}
    >
      {message?.line ? (
        <div className="notice-achievement">
          <svg viewBox="0 0 100 100" className="notice-check" aria-hidden="true">
            <path d={achieved} />
            <path d="M32 51l13 13 24-26" />
          </svg>
          <p>
            <strong>{message.text}</strong> {message.line}
          </p>
        </div>
      ) : (
        message?.text
      )}
      {action && (
        <button
          type="button"
          className="notice-action"
          onClick={() => {
            hide.current();
            action.act();
          }}
        >
          {action.label}
        </button>
      )}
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
