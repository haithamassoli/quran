/**
 * «جولة في التطبيق», shown over the reader on the first visit and again from Settings. A split point of its own
 * (features.ts), so the first load of the reader does not carry it for the visits that never show it.
 */
import { Bookmark, BookOpen, Check, Eye, Mic, Search, Settings2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Sheet } from "./sheet";

const steps = [
  ["turn", BookOpen],
  ["find", Search],
  ["save", Bookmark],
  ["modes", Settings2],
  ["reveal", Eye],
  ["listen", Mic],
] as const;

export function Tour({ onClose, replay = false }: { onClose: () => void; replay?: boolean }) {
  const t = useTranslations("Reader");
  const [step, set] = useState(0);
  const [demo, show] = useState(false);
  const [marked, mark] = useState(false);
  const start = useRef(0);
  const [key, Icon] = steps[step] ?? steps[0];
  function next(index: number) {
    show(false);
    mark(false);
    set(index);
  }
  useEffect(() => {
    if (key !== "reveal" || !demo) return;
    const timeout = setTimeout(() => show(false), 2000);
    return () => clearTimeout(timeout);
  }, [demo, key]);
  const last = step === steps.length - 1;
  return (
    <Sheet title={t("tour")} onClose={onClose}>
      <div
        className="grid gap-4 p-5 text-center"
        onTouchStart={(e) => {
          start.current = e.touches[0]?.clientX ?? 0;
        }}
        onTouchEnd={(e) => {
          const dx = (e.changedTouches[0]?.clientX ?? 0) - start.current;
          if (dx > 65 && !last) next(step + 1);
          if (dx < -65 && step) next(step - 1);
        }}
      >
        <div className="flex items-center justify-center min-h-24 rounded-2xl bg-card gap-3 text-primary">
          {key === "find" ? (
            <label className="flex items-center gap-3">
              <Icon />
              <input
                className="rounded-full bg-muted px-4 py-2 w-44"
                type="text"
                inputMode="numeric"
                dir="auto"
                placeholder={t("trySearch")}
                aria-label={t("trySearch")}
              />
            </label>
          ) : (
            <button
              className={`pill ${marked ? "bg-accent" : ""}`}
              type="button"
              aria-label={t("demo")}
              onClick={() => show(!demo)}
              onDoubleClick={() => mark(!marked)}
            >
              {key === "reveal" ? (
                demo ? (
                  t("example")
                ) : (
                  "ــــــ"
                )
              ) : key === "save" && !demo ? (
                formatNumber(1)
              ) : (
                <Icon fill={demo ? "currentColor" : "none"} />
              )}
              {demo && key === "turn" && (
                <>
                  <Settings2 />
                  <Search />
                </>
              )}
              {demo && key === "modes" && t("tafsir")}
              {demo && key === "listen" && (
                <>
                  <Check />
                  {t("review")}
                </>
              )}
            </button>
          )}
        </div>
        <h3 className="text-xl font-semibold">{t(key)}</h3>
        <p className="min-h-16 leading-8 text-pretty">{t(`${key}Text`)}</p>
        <div className="flex items-center justify-center gap-1.5">
          {steps.map(([name], i) => (
            <span
              key={name}
              className={`h-2 rounded-full ${step === i ? "w-5 bg-primary" : "w-2 bg-border"}`}
            />
          ))}
        </div>
        <div className="flex justify-between">
          <button
            type="button"
            className="pill"
            onClick={() => (step ? next(step - 1) : onClose())}
          >
            {t(step ? "back" : "skip")}
          </button>
          <button
            type="button"
            className="primary-btn"
            onClick={() => (last ? onClose() : next(step + 1))}
          >
            {t(last ? (replay ? "finish" : "open") : "forward")}
          </button>
        </div>
      </div>
    </Sheet>
  );
}
