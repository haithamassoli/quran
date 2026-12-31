/** Next.js runs this file before any other code of the site: the place for what an older browser lacks. */
import { anySignal } from "./lib/any-signal";

AbortSignal.any ??= anySignal;
