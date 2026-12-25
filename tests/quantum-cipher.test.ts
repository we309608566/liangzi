import { describe, expect, it } from "vitest";
import { JavaRandom, encryptedName, decryptedName, isEncryptedName, normalizeExtension } from "../lib/quantum-cipher";

describe("legacy Java Random compatibility", () => {
  it("matches java.util.Random(0).nextBytes(8)", () => {
    const bytes = new JavaRandom(0n).nextBytes(8);
    expect(Array.from(bytes)).toEqual([0x60, 0xb4, 0x20, 0xbb, 0x38, 0x51, 0xd9, 0xd4]);
  });
  it("continues the byte stream across 8192-byte block boundaries", () => {
    const one = new JavaRandom(123456789n).nextBytes(16384);
    const splitRandom = new JavaRandom(123456789n);
    const first = splitRandom.nextBytes(8192);
    const second = splitRandom.nextBytes(8192);
    expect([...first, ...second]).toEqual(Array.from(one));
  });
});

describe("encrypted filename helpers", () => {
  it("adds and removes the default extension without duplicating it", () => {
    expect(encryptedName("map.wil")).toBe("map.wil.vmp");
    expect(encryptedName("map.wil.vmp")).toBe("map.wil.vmp");
    expect(decryptedName("map.wil.vmp")).toBe("map.wil");
    expect(isEncryptedName("MAP.WIL.VMP")).toBe(true);
  });
  it("normalizes extension filters", () => {
    expect(normalizeExtension(" wil ")).toBe(".wil");
    expect(normalizeExtension(".wix")).toBe(".wix");
    expect(normalizeExtension("")).toBe(".vmp");
  });
});
