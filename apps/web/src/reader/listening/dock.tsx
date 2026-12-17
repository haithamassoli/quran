import { Headphones, LoaderCircle, LocateFixed, Pause, Play, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";
import type { Player } from "./player";

export interface RecitationDockProps {
  player: Player;
  catalog: Catalog;
  /** The page the reader shows, to offer the way back when the recitation went elsewhere. */
  page: number;
  /** Opens the listening screen on the same recitation. */
  onOpenPlayer: () => void;
  /** Turns the reader to the ayah being recited. */
  onReturn: () => void;
  /** Stops the recitation and gives the foot back to the toolbar. */
  onEnd: () => void;
}

/**
 * The recitation docked in the mushaf: one row at the foot of the page, in place of the bottom toolbar (between the
 * rails in a wide window), that stays while the bars hide.
 */
export function RecitationDock({
  player,
  catalog,
  onOpenPlayer,
  onReturn,
  onEnd,
}: RecitationDockProps) {
  const t = useTranslations("Recitation");
  const { surah, ayah, phase } = useSyncExternalStore(player.subscribe, player.snapshot);
  const active = phase === "playing" || phase === "loading";
  const name = catalog.surahs[surah - 1]?.name ?? "";
  return (
    <div className="flex items-center gap-1 px-1">
      <button
        type="button"
        className="icon-btn"
        aria-label={t("end")}
        title={t("end")}
        onClick={onEnd}
      >
        <X />
      </button>
      <button
        type="button"
        className="flex min-h-11 min-w-0 flex-1 items-center gap-2 rounded-full px-2 hover:bg-accent"
        aria-label={t("open")}
        title={t("open")}
        onClick={onOpenPlayer}
      >
        <Headphones className="size-5 shrink-0 text-primary" aria-hidden="true" />
        <span className="truncate font-medium">
          {t("ayah", { surah: name, ayah: formatNumber(ayah) })}
        </span>
      </button>
      <button
        type="button"
        className="icon-btn"
        aria-label={t("return")}
        title={t("return")}
        onClick={onReturn}
      >
        <LocateFixed />
      </button>
      <button
        type="button"
        className="main-btn"
        aria-label={t(active ? "pause" : "play")}
        title={t(active ? "pause" : "play")}
        onClick={active ? player.pause : player.play}
      >
        {phase === "loading" ? (
          <LoaderCircle className="animate-spin" aria-label={t("loading")} />
        ) : active ? (
          <Pause fill="currentColor" />
        ) : (
          <Play fill="currentColor" />
        )}
      </button>
    </div>
  );
}
