import { useCallback, useEffect, useState } from "react";
import { ActivityIndicator, Alert, FlatList, Pressable, SafeAreaView, StyleSheet, Text, TextInput, View } from "react-native";
import { QEncryptStorage, type NativeFileEntry } from "../modules/qencrypt-storage";

type Bucket = "data" | "video" | "pic";

export default function HomeScreen() {
  const [path, setPath] = useState("");
  const [items, setItems] = useState<NativeFileEntry[]>([]);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("正在检查 Android 文件访问权限…");
  const [extension, setExtension] = useState("vmp");
  const [searchMode, setSearchMode] = useState(false);
  const [bucket, setBucket] = useState<Bucket | null>(null);

  const load = useCallback(async (target?: string) => {
    setBusy(true);
    try {
      const root = target ?? (await QEncryptStorage.primaryStorageRoot());
      const rows = await QEncryptStorage.listDirectory(root);
      setPath(root); setItems(rows); setMessage(""); setSearchMode(false); setBucket(null);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : String(error));
    } finally { setBusy(false); }
  }, []);

  const search = useCallback(async () => {
    if (!extension.trim()) { setMessage("请输入扩展名，例如 wil、wix、jpg 或 vmp。"); return; }
    setBusy(true);
    try {
      const root = await QEncryptStorage.primaryStorageRoot();
      const rows = await QEncryptStorage.searchFiles(root, extension.trim());
      setPath(root); setItems(rows); setSearchMode(true); setBucket(null);
      setMessage(`扫描完成：找到 ${rows.length} 个 .${extension.trim().replace(/^\./, "")} 文件`);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : String(error));
    } finally { setBusy(false); }
  }, [extension]);

  const loadPrivate = useCallback(async (name: Bucket) => {
    setBusy(true);
    try {
      const rows = await QEncryptStorage.listPrivateDirectory(name);
      const dirs = await QEncryptStorage.privateDirectories();
      setPath(dirs[name]); setItems(rows); setBucket(name); setSearchMode(false); setMessage(`应用私有目录 · ${name} · ${rows.length} 项`);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : String(error));
    } finally { setBusy(false); }
  }, []);

  useEffect(() => {
    void QEncryptStorage.hasAllFilesAccess().then((allowed) => {
      if (allowed) void load();
      else setMessage("需要授予“所有文件访问权限”后，才能浏览共享存储素材。");
    }).catch((error) => setMessage(String(error)));
  }, [load]);

  const requestAccess = async () => {
    await QEncryptStorage.requestAllFilesAccess();
    setMessage("请在系统设置中允许访问所有文件，然后返回本应用并点击刷新。");
  };

  const parent = path ? path.substring(0, path.lastIndexOf("/")) || "/" : "";
  const openItem = (item: NativeFileEntry) => {
    if (item.isDirectory) void load(item.path);
    else Alert.alert(item.name, `类型：${item.kind}\n大小：${item.size}\n路径：${item.path}`);
  };

  return <SafeAreaView style={styles.root}>
    <View style={styles.header}>
      <Text style={styles.title}>素材测试</Text>
      <Text style={styles.subtitle}>本机素材浏览 · 扩展名扫描 · 私有目录检查</Text>
    </View>
    <View style={styles.path}><Text numberOfLines={2} style={styles.pathText}>{path || "尚未选择目录"}</Text></View>
    <View style={styles.actions}>
      <Pressable style={styles.button} onPress={() => void requestAccess()}><Text style={styles.buttonText}>授权访问</Text></Pressable>
      <Pressable style={styles.buttonSecondary} onPress={() => void load(path || undefined)}><Text style={styles.secondaryText}>刷新</Text></Pressable>
      <Pressable disabled={!path || path === "/"} style={styles.buttonSecondary} onPress={() => void load(parent)}><Text style={styles.secondaryText}>上一级</Text></Pressable>
    </View>
    <View style={styles.searchBox}>
      <TextInput value={extension} onChangeText={setExtension} autoCapitalize="none" placeholder="扩展名：wil / wix / jpg / vmp" style={styles.input}/>
      <Pressable style={styles.searchButton} onPress={() => void search()}><Text style={styles.buttonText}>全盘扫描</Text></Pressable>
    </View>
    <View style={styles.buckets}>
      {(["data","video","pic"] as Bucket[]).map((name) => <Pressable key={name} style={[styles.bucketButton,bucket===name&&styles.bucketActive]} onPress={() => void loadPrivate(name)}><Text style={[styles.bucketText,bucket===name&&styles.bucketTextActive]}>{name}</Text></Pressable>)}
    </View>
    {busy ? <ActivityIndicator style={{ marginTop: 16 }} /> : null}
    {message ? <Text style={styles.message}>{message}</Text> : null}
    {searchMode ? <Pressable style={styles.backToFolder} onPress={() => void load()}><Text style={styles.secondaryText}>返回共享存储根目录</Text></Pressable> : null}
    <FlatList data={items} keyExtractor={(item) => item.path} contentContainerStyle={styles.list}
      renderItem={({ item }) => <Pressable style={styles.row} onPress={() => openItem(item)}>
        <Text style={styles.kind}>{item.isDirectory ? "📁" : item.kind === "image" ? "🖼" : item.kind === "video" ? "🎞" : "📄"}</Text>
        <View style={{ flex: 1 }}><Text numberOfLines={1} style={styles.name}>{item.name}</Text><Text style={styles.meta}>{item.isDirectory ? "文件夹" : item.size}</Text><Text numberOfLines={1} style={styles.filePath}>{item.path}</Text></View>
        {item.isDirectory ? <Text style={styles.chevron}>›</Text> : null}
      </Pressable>}
      ListEmptyComponent={!busy && !message ? <Text style={styles.empty}>此目录为空</Text> : null}
    />
  </SafeAreaView>;
}

const styles = StyleSheet.create({
  root:{flex:1,backgroundColor:"#f4f7fb"},header:{paddingHorizontal:20,paddingTop:20,paddingBottom:14,backgroundColor:"#fff"},
  title:{fontSize:25,fontWeight:"800",color:"#13243a"},subtitle:{marginTop:4,fontSize:13,color:"#718096"},
  path:{margin:14,padding:12,borderRadius:10,backgroundColor:"#e8eef6"},pathText:{fontSize:12,color:"#3b5069"},
  actions:{flexDirection:"row",gap:8,paddingHorizontal:14},button:{backgroundColor:"#245b9e",paddingVertical:11,paddingHorizontal:13,borderRadius:8},
  buttonText:{color:"#fff",fontWeight:"700",fontSize:13},buttonSecondary:{backgroundColor:"#fff",paddingVertical:11,paddingHorizontal:13,borderRadius:8},
  secondaryText:{color:"#245b9e",fontWeight:"700",fontSize:13},searchBox:{flexDirection:"row",gap:8,marginHorizontal:14,marginTop:12},
  input:{flex:1,backgroundColor:"#fff",borderRadius:8,paddingHorizontal:12,paddingVertical:10,color:"#20334b"},
  searchButton:{backgroundColor:"#245b9e",paddingHorizontal:13,justifyContent:"center",borderRadius:8},
  buckets:{flexDirection:"row",gap:8,paddingHorizontal:14,marginTop:10},bucketButton:{paddingVertical:7,paddingHorizontal:14,backgroundColor:"#e8eef6",borderRadius:20},
  bucketActive:{backgroundColor:"#245b9e"},bucketText:{color:"#52677f",fontWeight:"600"},bucketTextActive:{color:"#fff"},
  message:{marginHorizontal:18,marginTop:12,color:"#9a5a13",fontSize:13,lineHeight:20},backToFolder:{marginHorizontal:14,marginTop:10,padding:8},
  list:{padding:14},row:{backgroundColor:"#fff",borderRadius:10,padding:13,marginBottom:8,flexDirection:"row",alignItems:"center",gap:12},
  kind:{fontSize:20},name:{fontSize:14,fontWeight:"600",color:"#20334b"},meta:{fontSize:11,color:"#8291a3",marginTop:3},
  filePath:{fontSize:10,color:"#a0acb9",marginTop:2},chevron:{fontSize:24,color:"#9aa8b8"},empty:{textAlign:"center",color:"#8b98a8",marginTop:36}
});
