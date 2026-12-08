import { describe, expect, it } from "vitest";
import ar from "../../messages/ar.json";
import en from "../../messages/en.json";
import { directionOf, routing } from "./routing";

type MessageTree = { [key: string]: string | MessageTree };

function keyPaths(tree: MessageTree, prefix = ""): string[] {
  return Object.entries(tree).flatMap(([key, value]) =>
    typeof value === "string" ? [`${prefix}${key}`] : keyPaths(value, `${prefix}${key}.`),
  );
}

describe("message catalogues", () => {
  it("define the same keys in every locale", () => {
    expect(keyPaths(en).sort()).toEqual(keyPaths(ar).sort());
  });
});

describe("routing", () => {
  it("is Arabic first", () => {
    expect(routing.defaultLocale).toBe("ar");
    expect(routing.locales).toEqual(["ar", "en"]);
  });

  it("knows each locale's writing direction", () => {
    expect(directionOf("ar")).toBe("rtl");
    expect(directionOf("en")).toBe("ltr");
  });
});
