import { notFound } from "next/navigation";

/** Cache Components needs at least one concrete path to prerender for a dynamic route. */
export function generateStaticParams() {
  return [{ rest: ["404"] }];
}

/** Sends every unknown path below a locale to the localised not-found page. */
export default function CatchAll() {
  notFound();
}
