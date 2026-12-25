import * as Crypto from "expo-crypto";

export const DEFAULT_EXTENSION = ".vmp";
export const DEFAULT_PRIVATE_DIR = "/Download/量子加密私有目录";
export const DEFAULT_PASSWORD = "2660956";
export const BUFFER_SIZE = 8192;

/** Exact java.util.Random 48-bit LCG adapter used by the legacy E4A format. */
export class JavaRandom {
  private seed: bigint;
  private static readonly MASK = (1n << 48n) - 1n;
  private static readonly MULTIPLIER = 0x5deece66dn;
  private static readonly ADDEND = 0xbn;
  constructor(seed: bigint) {
    this.seed = (seed ^ JavaRandom.MULTIPLIER) & JavaRandom.MASK;
  }
  private next(bits: number): number {
    this.seed = (this.seed * JavaRandom.MULTIPLIER + JavaRandom.ADDEND) & JavaRandom.MASK;
    return Number(this.seed >> BigInt(48 - bits));
  }
  nextBytes(length: number): Uint8Array {
    const out = new Uint8Array(length);
    let index = 0;
    while (index < length) {
      // Java Random.nextBytes uses a signed 32-bit int and arithmetic right shifts.
      let value = this.next(32) | 0;
      const remaining = Math.min(length - index, 4);
      for (let n = 0; n < remaining; n += 1) {
        out[index++] = value & 0xff;
        value >>= 8;
      }
    }
    return out;
  }
}

export async function passwordDigest(password: string): Promise<Uint8Array> {
  const hex = await Crypto.digestStringAsync(Crypto.CryptoDigestAlgorithm.SHA256, password, {
    encoding: Crypto.CryptoEncoding.HEX,
  });
  const bytes = new Uint8Array(hex.length / 2);
  for (let i = 0; i < bytes.length; i += 1) bytes[i] = Number.parseInt(hex.slice(i * 2, i * 2 + 2), 16);
  return bytes;
}

export async function deriveJavaSeed(password: string): Promise<bigint> {
  const digest = await passwordDigest(password);
  let seed = 0n;
  for (let i = 0; i < 8; i += 1) seed = (seed << 8n) | BigInt(digest[i]);
  return seed;
}

export async function transformChunk(chunk: Uint8Array, password: string, offset = 0): Promise<Uint8Array> {
  const random = new JavaRandom(await deriveJavaSeed(password));
  if (offset > 0) random.nextBytes(offset);
  const mask = random.nextBytes(chunk.length);
  const result = new Uint8Array(chunk.length);
  for (let i = 0; i < chunk.length; i += 1) result[i] = chunk[i] ^ mask[i];
  return result;
}

export function encryptedName(name: string, extension = DEFAULT_EXTENSION) {
  return name.toLowerCase().endsWith(extension.toLowerCase()) ? name : `${name}${extension}`;
}
export function decryptedName(name: string, extension = DEFAULT_EXTENSION) {
  return name.toLowerCase().endsWith(extension.toLowerCase()) ? name.slice(0, -extension.length) : name;
}
export function isEncryptedName(name: string, extension = DEFAULT_EXTENSION) {
  return name.toLowerCase().endsWith(extension.toLowerCase());
}
export function normalizeExtension(value: string) {
  const trimmed = value.trim();
  if (!trimmed) return DEFAULT_EXTENSION;
  return trimmed.startsWith(".") ? trimmed : `.${trimmed}`;
}
