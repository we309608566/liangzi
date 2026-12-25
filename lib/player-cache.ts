import { Platform } from "react-native";
import * as FileSystem from "expo-file-system/legacy";
import { decryptedName, encryptedName } from "@/lib/quantum-cipher";
import { ensurePrivateDirectories } from "@/lib/storage";
import { QEncryptStorage } from "@/modules/qencrypt-storage";

const VIDEO_EXT = /\.(mp4|mov|mkv|avi|webm|m4v|3gp)$/i;
const IMAGE_EXT = /\.(jpg|jpeg|png|gif|webp|heic|bmp)$/i;
async function transform(sourceUri: string, password: string, bucket: "data" | "video" | "pic", outputName: string, overrideDir?: string, taskId = `media-${Date.now()}`): Promise<string> {
  if (!password.trim()) throw new Error("加密密码不能为空");
  if (Platform.OS === "android") {
    const dirs = await ensurePrivateDirectories();
    const dir = overrideDir || dirs?.[bucket];
    if (!dir) throw new Error("目标目录不可用");
    const item = await QEncryptStorage.transformFile(sourceUri, dir, outputName, password, taskId);
    return item.uri;
  }
  throw new Error("当前平台未实现与 Android 原生文件格式一致的流式处理");
}
export async function decryptVideoToPlayerCache(uri: string, name: string, password: string) {
  const dirs = await ensurePrivateDirectories();
  return transform(uri, password, "video", `.play-${Date.now()}-${decryptedName(name)}`, dirs?.video);
}
export async function decryptToPrivateMedia(uri: string, name: string, password: string, taskId?: string) {
  const clear = decryptedName(name);
  const bucket = VIDEO_EXT.test(clear) ? "video" : IMAGE_EXT.test(clear) ? "pic" : "data";
  return transform(uri, password, bucket, clear, undefined, taskId);
}
export async function encryptToPrivateData(uri: string, name: string, password: string, taskId?: string) {
  return transform(uri, password, "data", encryptedName(name), undefined, taskId);
}
export async function encryptToExternalDirectory(uri: string, name: string, password: string, directory: string, taskId?: string) {
  return transform(uri, password, "data", encryptedName(name), directory, taskId);
}
export async function clearPlayerCache() {
  if (Platform.OS !== "android") return;
  const dirs = await ensurePrivateDirectories();
  if (!dirs?.video) return;
  const files = await QEncryptStorage.listPrivateDirectory("video");
  await Promise.all(files.filter((item) => item.name.startsWith(".play-")).map((item) => QEncryptStorage.deleteFile(item.path)));
}
