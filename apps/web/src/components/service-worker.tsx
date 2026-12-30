"use client";

import { useEffect } from "react";
import { registerServiceWorker } from "@/lib/service-worker";

/**
 * Registers the site's service worker once the page has loaded, so its install (the offline page, a few dozen
 * kilobytes) never competes with the reader's first requests. Production only: in development it would serve
 * stale chunks from `next dev`.
 */
export function ServiceWorker() {
  useEffect(() => {
    if (process.env.NODE_ENV !== "production" || !("serviceWorker" in navigator)) return;
    const register = () => {
      // A browser that refuses (private mode, a blocked origin) keeps a site that works online.
      registerServiceWorker()
        .then(() => navigator.serviceWorker.ready)
        // It then keeps what the next visit opens with on a slow network.
        .then(({ active }) => active?.postMessage("loaded"))
        .catch(() => {});
    };
    if (document.readyState === "complete") register();
    else window.addEventListener("load", register, { once: true });
    return () => window.removeEventListener("load", register);
  }, []);
  return null;
}
