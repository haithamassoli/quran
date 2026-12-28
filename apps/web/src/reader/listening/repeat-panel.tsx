import { Toggle } from "@ui-sdk/react/toggle";
import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { counted, formatNumber } from "@/lib/format";
import { listeningRepeat, type RepeatInfo } from "@/lib/quran";
import { ChoiceGroup } from "../choice-group";
import { RepeatingStep } from "../repeating-step";
import { type Player, type RecitationState, recitationSpeed, speedRange } from "./player";
import {
  inTimes,
  type RepeatScope,
  repeatCounts,
  repeatOf,
  repeatScopes,
  usualCount,
} from "./repeat";
import { SpeedSheet } from "./speed-sheet";
import "./repeat-panel.css";

/** What a press of «أبطأ» or «أسرع» does here; the sheet behind the number has the finer steps. */
const paceStep = 0.25;

/**
 * «التكرار» and the speed, in the dock grown upwards (dock.tsx). A choice is heard at once and nothing starts before the
 * first one: until then none is pressed, and a scope or a number alone takes the usual other one.
 */
export function RepeatPanel({ player, state }: { player: Player; state: RecitationState }) {
  const t = useTranslations("Repeat");
  const { catalog } = player;
  const { repeat } = state;
  const times = repeat?.times ?? usualCount;
  const paged = repeatOf("page", state, catalog, times) !== undefined;
  return (
    <div className="repeat-panel">
      <div className="repeat-head">
        <h2>{t("title")}</h2>
        {repeat && (
          <button type="button" onClick={() => player.setRepeat()}>
            {t("stop")}
          </button>
        )}
      </div>
      <ChoiceGroup
        className="repeat-choices"
        aria-label={t("what")}
        value={repeat?.scope ?? ""}
        onChange={(scope) =>
          player.setRepeat(repeatOf(scope as RepeatScope, state, catalog, times) ?? repeat)
        }
      >
        {repeatScopes.map((scope) => (
          <Toggle key={scope} value={scope} disabled={scope === "page" && !paged}>
            {t(scope)}
          </Toggle>
        ))}
      </ChoiceGroup>
      {repeat?.scope === "passage" && <Passage player={player} repeat={repeat} />}
      <Counts
        value={repeat?.times}
        className="repeat-choices"
        onChange={(count) =>
          player.setRepeat(
            repeat ? inTimes(repeat, count) : repeatOf("ayah", state, catalog, count),
          )
        }
      />
      <p className="repeat-says" aria-live="polite">
        {repeat ? t("says", { scope: repeat.scope, ...counted(repeat.times) }) : t("choose")}
      </p>
      <Pace player={player} speed={state.speed} />
    </div>
  );
}

/** «عدد المرات», here and in the listening screen. */
export function Counts({
  value,
  className,
  onChange,
}: {
  value: number | undefined;
  className: string;
  onChange: (count: number) => void;
}) {
  const t = useTranslations("Repeat");
  return (
    <ChoiceGroup
      className={className}
      aria-label={t("count")}
      value={String(value ?? "")}
      onChange={(count) => onChange(Number(count))}
    >
      {repeatCounts.map((count) => (
        <Toggle key={count} value={String(count)} aria-label={t("times", counted(count))}>
          {count ? formatNumber(count) : "∞"}
        </Toggle>
      ))}
    </ChoiceGroup>
  );
}

/** «من» and «إلى» of a passage; one that passes the other takes it along. */
function Passage({ player, repeat }: { player: Player; repeat: RepeatInfo }) {
  const t = useTranslations("Repeat");
  const { fromSurah: surah, fromAyah: from, toAyah: to, times } = repeat;
  const count = player.catalog.surahs[surah - 1]?.count ?? to;
  const change = (first: number, last: number) =>
    player.setRepeat(listeningRepeat("passage", surah, first, surah, last, times));
  const ends = [
    { end: t("from"), ayah: from, go: (n: number) => change(n, Math.max(n, to)) },
    { end: t("to"), ayah: to, go: (n: number) => change(Math.min(n, from), n) },
  ];
  return (
    <div className="repeat-ends">
      {ends.map(({ end, ayah, go }) => (
        <div key={end} className="repeat-end">
          <RepeatingStep
            className="icon-btn"
            label={t("less", { end })}
            enabled={ayah > 1}
            step={() => go(ayah - 1)}
          >
            <Minus aria-hidden="true" />
          </RepeatingStep>
          <output aria-live="polite">
            <span>{end}</span> {formatNumber(ayah)}
          </output>
          <RepeatingStep
            className="icon-btn"
            label={t("more", { end })}
            enabled={ayah < count}
            step={() => go(ayah + 1)}
          >
            <Plus aria-hidden="true" />
          </RepeatingStep>
        </div>
      ))}
    </div>
  );
}

/** «السرعة», to the next quarter either way; the number opens the sheet with every pace. */
function Pace({ player, speed }: { player: Player; speed: number }) {
  const t = useTranslations("Repeat");
  const a = useTranslations("Audio");
  const [choosing, choose] = useState(false);
  const pace = a("speedValue", { speed: formatNumber(speed) });
  const slower = recitationSpeed((Math.ceil(speed / paceStep) - 1) * paceStep);
  const faster = recitationSpeed((Math.floor(speed / paceStep) + 1) * paceStep);
  return (
    <div className="repeat-pace">
      <span>{t("speed")}</span>
      <button
        type="button"
        aria-label={a("slower")}
        title={a("slower")}
        disabled={speed <= speedRange.min}
        onClick={() => player.setSpeed(slower)}
      >
        <Minus aria-hidden="true" />
      </button>
      <button
        type="button"
        className="repeat-pace-value"
        aria-label={a("speedNow", { speed: pace })}
        title={a("speed")}
        onClick={() => choose(true)}
      >
        <span aria-live="polite">{pace}</span>
      </button>
      <button
        type="button"
        aria-label={a("faster")}
        title={a("faster")}
        disabled={speed >= speedRange.max}
        onClick={() => player.setSpeed(faster)}
      >
        <Plus aria-hidden="true" />
      </button>
      {choosing && <SpeedSheet player={player} onClose={() => choose(false)} />}
    </div>
  );
}
