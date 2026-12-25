import { Platform } from "react-native";
import { EventEmitter, requireNativeModule } from "expo-modules-core";

export type NativeFileEntry = {
  id: string; name: string; path: string; uri: string;
  kind: "folder" | "image" | "video" | "document"; isDirectory: boolean;
  sizeBytes: number; size: string; modified: string;
  canRead: boolean; canWrite: boolean; encrypted: boolean;
};
type NativeApi = {
  hasAllFilesAccess(): Promise<boolean>; requestAllFilesAccess(): Promise<boolean>;
  primaryStorageRoot(): Promise<string>; listDirectory(path: string): Promise<NativeFileEntry[]>;
  getFileInfo(path: string): Promise<NativeFileEntry>; searchFiles(root: string, extension: string): Promise<NativeFileEntry[]>;
  cancelSearch(): Promise<void>; privateDirectories(): Promise<Record<"data"|"video"|"pic",string>>;
  listPrivateDirectory(name: "data"|"video"|"pic"): Promise<NativeFileEntry[]>;
  rewriteToPrivate(source: string,bucket:"data"|"video"|"pic",name:string,overwrite:boolean):Promise<NativeFileEntry>;
  rewriteToDirectory(source:string,directory:string,name:string,overwrite:boolean):Promise<NativeFileEntry>;
  deleteFile(path:string):Promise<boolean>;
  transformFile(source:string,directory:string,name:string,password:string,taskId:string):Promise<NativeFileEntry>;
  pauseTransform(id:string):Promise<boolean>; resumeTransform(id:string):Promise<boolean>; stopTransform(id:string):Promise<boolean>;
};
function native(): NativeApi {
  if (Platform.OS !== "android") throw new Error("此功能需要 Android 原生模块");
  return requireNativeModule<NativeApi>("QencryptStorage");
}
export const QEncryptStorage = {
  hasAllFilesAccess:()=>native().hasAllFilesAccess(), requestAllFilesAccess:()=>native().requestAllFilesAccess(),
  primaryStorageRoot:()=>native().primaryStorageRoot(), listDirectory:(p:string)=>native().listDirectory(p),
  getFileInfo:(p:string)=>native().getFileInfo(p), searchFiles:(r:string,e:string)=>native().searchFiles(r,e),
  cancelSearch:()=>native().cancelSearch(), privateDirectories:()=>native().privateDirectories(),
  listPrivateDirectory:(n:"data"|"video"|"pic")=>native().listPrivateDirectory(n),
  rewriteToPrivate:(s:string,b:"data"|"video"|"pic",n:string,o:boolean)=>native().rewriteToPrivate(s,b,n,o),
  rewriteToDirectory:(s:string,d:string,n:string,o:boolean)=>native().rewriteToDirectory(s,d,n,o),
  deleteFile:(p:string)=>native().deleteFile(p), transformFile:(s:string,d:string,n:string,p:string,id:string)=>native().transformFile(s,d,n,p,id),
  pauseTransform:(id:string)=>native().pauseTransform(id),resumeTransform:(id:string)=>native().resumeTransform(id),stopTransform:(id:string)=>native().stopTransform(id),
  addProgressListener:(listener:(e:{taskId:string;progress:number;processedBytes:number;totalBytes:number})=>void)=>{
    const emitter = new EventEmitter(requireNativeModule("QencryptStorage") as never);
    return emitter.addListener("onTransformProgress", listener);
  }
};