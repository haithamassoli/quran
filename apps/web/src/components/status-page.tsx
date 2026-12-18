import type { ReactNode } from "react";
import { Star } from "./star";

interface StatusPageProps {
  /** What the star holds: the HTTP status in Arabic-Indic digits, or an icon for a state without one (offline). */
  mark: ReactNode;
  title: string;
  children: ReactNode;
  /** The links or buttons that lead out of the page. */
  actions: ReactNode;
}

/**
 * The one layout of the pages that stand in for content: not found, a server error, no connection. It imports
 * nothing from Next.js or next-intl, so the error boundaries (client components) and global-error.tsx, which renders
 * without the root layout, can show it too. The status sits in the eight-pointed star that numbers surahs.
 */
export function StatusPage({ mark, title, children, actions }: StatusPageProps) {
  return (
    <div className="mx-auto flex max-w-xl flex-col items-center px-6 py-16 text-center sm:py-24">
      <Star className="size-28 sm:size-32">
        <span className="block text-3xl font-semibold text-muted-foreground sm:text-4xl">
          {mark}
        </span>
      </Star>
      <h1 className="mt-8 font-naskh text-4xl leading-[1.5] font-bold text-balance">{title}</h1>
      <div className="mt-3 space-y-2 text-muted-foreground text-pretty">{children}</div>
      <div className="mt-8 flex flex-wrap items-center justify-center gap-3">{actions}</div>
    </div>
  );
}
