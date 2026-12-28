import { type AnnotationColor, annotationColors } from "../annotations/store";

/** The orders of «الملاحظات» and «التظليلات» (native `index/MarkOrder.kt`), which share them. */
export type MarkOrder = "newest" | "mushaf" | "color";

/** Rows under one heading: their `day`, their `color` (`null` for none), or neither in the order of the mushaf. */
export interface MarkGroup<T> {
  day?: string;
  color?: AnnotationColor | null;
  rows: T[];
}

/** What a row is ordered by. */
interface Place {
  key: number;
  at: number;
  color?: AnnotationColor | null;
}

/**
 * [order], or the usual one when it is by colour and nothing is [colored]: all would stand under «بلا لون», in an
 * order the menu does not offer.
 */
export function orderWithin(order: MarkOrder, colored: boolean): MarkOrder {
  return order === "color" && !colored ? "newest" : order;
}

/**
 * [unordered] in [order], the last changed first within a day, a colour and an ayah: the store of the highlights has
 * them by the time they were made. [dayOf] names the local day of a time.
 */
export function markGroups<T>(
  unordered: readonly T[],
  order: MarkOrder,
  dayOf: (at: number) => string,
  place: (row: T) => Place,
): MarkGroup<T>[] {
  const rows = unordered.toSorted((a, b) => place(b).at - place(a).at);
  if (order === "mushaf") return [{ rows: rows.toSorted((a, b) => place(a).key - place(b).key) }];
  if (order === "color")
    return [...annotationColors, null]
      .map((color) => ({ color, rows: rows.filter((row) => (place(row).color ?? null) === color) }))
      .filter((group) => group.rows.length);
  const days = new Map<string, T[]>();
  for (const row of rows) {
    const day = dayOf(place(row).at);
    days.set(day, [...(days.get(day) ?? []), row]);
  }
  return Array.from(days, ([day, group]) => ({ day, rows: group }));
}
