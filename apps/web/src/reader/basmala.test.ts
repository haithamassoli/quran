import { existsSync } from "node:fs";
import { join } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { expect, it } from "vitest";
import { basmala } from "./basmala";
import { packRoot } from "./pack";

const file = join(packRoot(), "quran-core.db");

it.runIf(existsSync(file))("is the first ayah of the pack, letter for letter", () => {
  const core = new DatabaseSync(file, { readOnly: true });
  const ayah = core.prepare("SELECT text_uthmani FROM ayah WHERE ayah_key=1001").get();
  core.close();
  expect(basmala).toBe(ayah?.text_uthmani);
});
