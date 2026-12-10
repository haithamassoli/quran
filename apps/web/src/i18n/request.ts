import { getRequestConfig } from "next-intl/server";
import messages from "../../messages/ar.json";

/**
 * The site is in Arabic only, so the locale is fixed here instead of being read from the URL. next-intl stays for
 * its message catalogue and ICU plurals, which Arabic needs (one, two, few, many).
 */
export default getRequestConfig(() => ({
  locale: "ar",
  messages,
  // Nothing on the site is time-zone dependent yet; pinning it keeps server and client output equal.
  timeZone: "UTC",
}));
