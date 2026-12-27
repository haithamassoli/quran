"use client";

/**
 * The list of surahs as a split point: the home page passes it to the reader, which shows it only when there is no
 * data pack, and its code came with every first load of the reader otherwise.
 */
import dynamic from "next/dynamic";
import { localized } from "@/i18n/full";

export const SurahIndexLater = dynamic(
  localized(() => import("./surah-index").then((m) => m.SurahIndex)),
);
