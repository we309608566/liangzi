import * as FileSystem from "expo-file-system/legacy";
import { Platform } from "react-native";
import { isEncryptedName } from "@/lib/quantum-cipher";
import type { StorageEntry, StorageEntryKind } from "@/lib/storage";
import { QEncryptStorage, type NativeFileEntry } from "@/modules/qencrypt-storage";

export type PrivateMediaBuckets = { videos: StorageEntry[]; pic: StorageEntry[]; data: StorageEntry[] };
function kindFromName(name: string): StorageEntryKind {
  const clear = name.replace(/\.vmp$/i, "");
  if (/\.(mp4|mov|mkv|avi|webm|m4v|3gp)$/i.test(clear)) return "video";
  if (/\.(jpg|jpeg|png|gif|webp|heic|bmp)$/i.test(clear)) return "image";
  return "document";
}
function toEntry(item: NativeFileEntry): StorageEntry {
  return { uri: item.uri, name: item.name, kind: item.isDirectory ? "folder" : kindFromName(item.name), size: item.size, isDirectory: item.isDirectory, path: item.path, modified: item.modified, canRead: item.canRead, canWrite: item.canWrite };
}
async function legacyBucket(uri: string): Promise<StorageEntry[]> {
  await FileSystem.makeDirectoryAsync(uri, { intermediates: true }).catch(() => undefined);
  const names = await FileSystem.readDirectoryAsync(uri).catch(() => [] as string[]);
  const rows: StorageEntry[] = [];
  for (const name of names) {
    const child = `${uri}${name}`;
    const info = await FileSystem.getInfoAsync(child).catch(() => ({ exists: false } as const));
    if (info.exists) rows.push({ uri: child, name, kind: kindFromName(name), size: "size" in info ? String(info.size) : undefined, isDirectory: false });
  }
  return rows;
}
export async function readPrivateMediaBuckets(externalDirectory?: string): Promise<PrivateMediaBuckets> {
  if (Platform.OS === "android") {
    const [videos, pics, data, external] = await Promise.all([
      QEncryptStorage.listPrivateDirectory("video"), QEncryptStorage.listPrivateDirectory("pic"),
      QEncryptStorage.listPrivateDirectory("data"),
      externalDirectory ? QEncryptStorage.listDirectory(externalDirectory).catch(() => []) : Promise.resolve([]),
    ]);
    const all = [...videos, ...pics, ...data, ...external];
    const unique = all.filter((item, index) => all.findIndex((other) => other.path === item.path) === index);
    return {
      videos: unique.filter((item) => kindFromName(item.name) === "video").map(toEntry),
      pic: unique.filter((item) => kindFromName(item.name) === "image").map(toEntry),
      data: data.map(toEntry).filter((item) => isEncryptedName(item.name) || item.kind === "document"),
    };
  }
  const base = FileSystem.documentDirectory;
  if (!base) return { videos: [], pic: [], data: [] };
  const [videos, pic, data] = await Promise.all([legacyBucket(`${base}video/`), legacyBucket(`${base}pic/`), legacyBucket(`${base}data/`)]);
  return { videos, pic, data: data.filter((item) => isEncryptedName(item.name) || item.kind === "document") };
}
