"use client";

import { useEffect } from "react";
import { APP_LINKS } from "@/lib/links";

/**
 * Sends an iPad on to the App Store. Its Safari asks for sites as a Mac does, so the server (next.config.ts) cannot
 * tell it from one; the touch screen, which no Mac has, can. It replaces the page, so Back does not return to it and
 * leave again.
 */
export function IpadToStore() {
  useEffect(() => {
    if (navigator.userAgent.includes("Macintosh") && navigator.maxTouchPoints > 1)
      window.location.replace(APP_LINKS.ios);
  }, []);
  return null;
}
