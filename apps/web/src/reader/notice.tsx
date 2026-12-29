import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { useFirstTranslations } from "@/i18n/use-first";
import { cookie } from "./cookie";
import "./notice.css";

/**
 * A short message at the bottom of the reader, above its bar, the snackbar of the native app
 * (`designsystem/Notices.kt`): «نُسخت الآية» after a copy, or why it failed. It is a manual popover, so that it shows
 * in the top layer over the sheet a copy may leave open. A modal sheet hides everything outside it from assistive
 * technology, the popover included, so while one is open the message is read out from that sheet's own status
 * region (sheet.tsx `data-notice`) and the popover only shows it. A message with a button is drawn inside the sheet on
 * top instead, where the button can be pressed, and goes back to the page with it.
 */
const noticeEvent = "aywabayan-notice";
const withdrawal = "aywabayan-notice-withdrawn";
/** Sent when a sheet has opened, has closed, or has become modal or free (sheet.tsx). */
export const sheetsChanged = "aywabayan-sheets";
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
 * Shows [text], with a button for [action]. Returns what takes the message away again, while it is still the one shown.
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

// Not a free sheet's: the page beside it is in use, its messages too.
const sheetRegion = "dialog[open]:not([data-free]) [data-notice]";

/** Whether a sheet covers the page. */
export const underSheet = () => document.querySelector(sheetRegion) !== null;

/** The status region of the open sheet, the one on top; nothing without a sheet. */
function topRegion() {
  // The sheet opened last is the one on top, its portal the last in the document.
  const open = document.querySelectorAll<HTMLElement>(sheetRegion);
  return open[open.length - 1];
}

/** Has the open sheet, the one on top, read [text] out, and no other. Answers its region; nothing without a sheet. */
export function readInSheet(text: string) {
  for (const other of document.querySelectorAll("[data-notice]")) other.textContent = "";
  const region = topRegion();
  if (region) region.textContent = text;
  return region;
}

export function Notices() {
  const ref = useRef<HTMLDivElement>(null);
  const [message, setMessage] = useState<Notice>();
  const [inSheet, setInSheet] = useState(false);
  // The sheet a message with a button is drawn in; the page without one.
  const [host, setHost] = useState<Element>();
  // What had the focus before the button, which goes with its press.
  const from = useRef<EventTarget>(null);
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
    /** Puts the message where it can be pressed now. */
    const place = () => {
      const region = shown && topRegion();
      setInSheet(!!region);
      setHost(shown?.action && region ? (region.closest("dialog") ?? undefined) : undefined);
    };
    function show(event: Event) {
      const notice = (event as CustomEvent<Notice>).detail;
      readInSheet([notice.text, notice.line].filter(Boolean).join("، "));
      setMessage(notice);
      shown = notice;
      place();
      clearTimeout(timer);
      timer = window.setTimeout(hide.current, notice.action ? ASKING_MS : SHOWN_MS);
    }
    window.addEventListener(noticeEvent, show);
    window.addEventListener(withdrawal, withdraw);
    window.addEventListener(sheetsChanged, place);
    return () => {
      clearTimeout(timer);
      window.removeEventListener(noticeEvent, show);
      window.removeEventListener(withdrawal, withdraw);
      window.removeEventListener(sheetsChanged, place);
    };
  }, []);
  // biome-ignore lint/correctness/useExhaustiveDependencies: [host] is where the popover is drawn, another one in each.
  useLayoutEffect(() => {
    const popover = ref.current;
    // Safari 16 has none: there the message stands over the page, but under a sheet, while there is one. A sheet that
    // closes takes the popover along before the message moves out of it.
    if (!message || !popover?.showPopover || !popover.isConnected) return;
    // Shown again, it rises above a sheet opened since the last message.
    if (popover.matches(":popover-open")) popover.hidePopover();
    popover.showPopover();
  }, [message, host]);
  const action = message?.action;
  const notice = (
    <div
      ref={ref}
      popover="manual"
      role={inSheet ? undefined : "status"}
      aria-hidden={(inSheet && !action) || undefined}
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
        message?.text && <span className="min-w-0 wrap-anywhere">{message.text}</span>
      )}
      {action && (
        <button
          type="button"
          className="notice-action"
          onFocus={(e) => {
            from.current = e.relatedTarget;
          }}
          onClick={() => {
            hide.current();
            action.act();
            const before = from.current;
            if (before instanceof HTMLElement && before.isConnected)
              before.focus({ preventScroll: true });
          }}
        >
          {action.label}
        </button>
      )}
    </div>
  );
  return host ? createPortal(notice, host) : notice;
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
