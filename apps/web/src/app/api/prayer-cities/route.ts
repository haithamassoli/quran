import { nativeRows, rowsResponse } from "../native-rows";

/**
 * The cities a reader chooses from for the times of the prayers (tools/prayer-cities), as the phones have them. The build
 * writes the answer, so a deployment needs no access to the native sources.
 */
export function GET() {
  return rowsResponse(nativeRows("prayer_cities.tsv"));
}
