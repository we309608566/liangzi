import { Platform } from "react-native";
import * as FileSystem from "expo-file-system/legacy";
import { QEncryptStorage, type NativeFileEntry } from "@/modules/qencrypt-storage";

export type StorageEntryKind = "folder" | "image" | "video" | "document";
export type StorageEntry = {
  uri: string; name: string; kind: StorageEntryKind; size?: string; isDirectory: boolean;
  path?: string; modified?: string; canRead?: boolean; canWrite?: boolean;
};
export function isAndroidStorageAvailable() { return Platform.OS === "android"; }
export function displayNameFromUri(uri: string) {
  const raw = uri.split("/").pop() ?? uri;
  try { return decodeURIComponent(raw.replace(/%2F/gi, "/")) || "未命名"; }
  catch { return raw || "未命名"; }
}
function toStorageEntry(e: NativeFileEntry): StorageEntry {
  return { uri: e.uri, name: e.name, kind: e.kind, size: e.size, isDirectory: e.isDirectory, path: e.path, modified: e.modified, canRead: e.canRead, canWrite: e.canWrite };
}
export async function hasAllFilesAccess() { return isAndroidStorageAvailable() ? QEncryptStorage.hasAllFilesAccess() : false; }
export async function requestAllFilesAccess() { return isAndroidStorageAvailable() ? QEncryptStorage.requestAllFilesAccess() : false; }
export async function getStorageRoot() { return QEncryptStorage.primaryStorageRoot(); }
export async function readStorageDirectory(path: string): Promise<StorageEntry[]> {
  return isAndroidStorageAvailable() ? (await QEncryptStorage.listDirectory(path)).map(toStorageEntry) : [];
}
export async function getFileInfo(path: string) { return QEncryptStorage.getFileInfo(path); }
export async function rewriteFileToDirectory(sourceUri: string, destinationDirectory: string, outputName: string, overwrite = false) {
  if (!isAndroidStorageAvailable()) throw new Error("外部目录导出仅支持 Android");
  return QEncryptStorage.rewriteToDirectory(sourceUri, destinationDirectory, outputName, overwrite);
}
export async function rewriteFileToPrivate(sourceUri: string, bucket: "data" | "video" | "pic", outputName: string, overwrite = false) {
  if (!isAndroidStorageAvailable()) throw new Error("应用私有目录导入仅支持 Android");
  return QEncryptStorage.rewriteToPrivate(sourceUri, bucket, outputName, overwrite);
}
export async function searchStorageTree(root: string, extension: string, onProgress?: (count: number) => void) {
  if (!isAndroidStorageAvailable() || !extension.trim()) return [] as StorageEntry[];
  const result = (await QEncryptStorage.searchFiles(root, extension)).map(toStorageEntry);
  onProgress?.(result.length);
  return result;
}
export async function requestStorageDirectory() {
  await requestAllFilesAccess();
  return getStorageRoot();
}
export async function ensurePrivateDirectories() {
  if (Platform.OS === "android") return QEncryptStorage.privateDirectories();
  const base = FileSystem.documentDirectory;
  if (!base) return null;
  const paths = { data: `${base}data/`, video: `${base}video/`, pic: `${base}pic/` };
  await Promise.all(Object.values(paths).map((uri) => FileSystem.makeDirectoryAsync(uri, { intermediates: true }).catch(() => undefined)));
  return paths;
}
