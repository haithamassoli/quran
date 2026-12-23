/**
 * The `dir` of a field for what is typed in it: the text's own direction once it has a letter, the page's until then.
 * `dir="auto"` alone reads an empty field or a number as left to right, which puts the hint and «٢» at the wrong end.
 */
export function typedDirection(text: string): "auto" | undefined {
  return /\p{L}/u.test(text) ? "auto" : undefined;
}
