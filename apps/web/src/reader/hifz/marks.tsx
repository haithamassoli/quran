import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { HeardGrade } from "./answer";
import type { Grade, Heard } from "./model";

/** As on the phones. */
const mostFaults = 20;

function Counter({
  label,
  value,
  onChange,
}: {
  label: string;
  value: number;
  onChange: (value: number) => void;
}) {
  const t = useTranslations("Hifz");
  return (
    <div className="flex items-center justify-between gap-2">
      <span>{label}</span>
      <span className="flex items-center gap-1">
        <button
          type="button"
          className="icon-btn tonal"
          aria-label={t("less", { label })}
          disabled={!value}
          onClick={() => onChange(value - 1)}
        >
          <Minus aria-hidden />
        </button>
        <output className="w-8 text-center font-semibold">{formatNumber(value)}</output>
        <button
          type="button"
          className="icon-btn tonal"
          aria-label={t("more", { label })}
          disabled={value >= mostFaults}
          onClick={() => onChange(value + 1)}
        >
          <Plus aria-hidden />
        </button>
      </span>
    </div>
  );
}

/**
 * An examiner's sheet: how often the reader was stopped, and how often told the words. The one who listens fills it, or
 * the microphone did ([heard]) and the reader can put it right. Of an answer it heard too little of, it says so instead.
 */
export function ExamMarks({
  heard,
  last,
  finish,
}: {
  heard?: Heard;
  last?: boolean;
  finish: (grade: Grade, prompts: number, openings: number) => void;
}) {
  const t = useTranslations("Hifz");
  const [prompts, setPrompts] = useState(heard?.prompts ?? 0);
  const [openings, setOpenings] = useState(heard?.openings ?? 0);
  const [counting, setCounting] = useState(heard?.grade !== "lost");
  if (!counting)
    return (
      <>
        <HeardGrade grade="lost" change={() => setCounting(true)} />
        <button
          type="button"
          className="primary-btn hifz-main w-full"
          onClick={() => finish("lost", prompts, openings)}
        >
          {t(last ? "lastQuestion" : "nextQuestion")}
        </button>
      </>
    );
  return (
    <>
      <div className="hifz-paper w-full space-y-1">
        <Counter label={t("prompts")} value={prompts} onChange={setPrompts} />
        <Counter label={t("openings")} value={openings} onChange={setOpenings} />
      </div>
      <div className="flex gap-2">
        <button
          type="button"
          className="primary-btn hifz-main flex-1"
          onClick={() => finish(prompts || openings ? "fair" : "strong", prompts, openings)}
        >
          {t(last ? "lastQuestion" : "nextQuestion")}
        </button>
        <button
          type="button"
          className="pill tonal hifz-main"
          onClick={() => finish("lost", prompts, openings)}
        >
          {t("gaveUp")}
        </button>
      </div>
    </>
  );
}
