import { useCallback, useEffect, useState } from "react";
import { ActivityIndicator, FlatList, Pressable, SafeAreaView, StyleSheet, Text, View } from "react-native";
import { QEncryptStorage, type NativeFileEntry } from "../modules/qencrypt-storage";

export default function HomeScreen() {
  const [path, setPath] = useState("");
  const [items, setItems] = useState<NativeFileEntry[]>([]);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("正在检查 Android 文件访问权限…");

  const load = useCallback(async (target?: string) => {
    setBusy(true);
    try {
      const root = target ?? (await QEncryptStorage.primaryStorageRoot());
      const rows = await QEncryptStorage.listDirectory(root);
      setPath(root); setItems(rows); setMessage("");
    } catch (error) {
      setMessage(error instanceof Error ? error.message : String(error));
    } finally { setBusy(false); }
  }, []);

  useEffect(() => {
    void QEncryptStorage.hasAllFilesAccess().then((allowed) => {
      if (allowed) void load();
      else setMessage("需要授予“所有文件访问权限”后，才能浏览本机素材目录。");
    }).catch((error) => setMessage(String(error)));
  }, [load]);

  const requestAccess = async () => {
    await QEncryptStorage.requestAllFilesAccess();
    setMessage("请在系统设置中允许访问所有文件，然后返回本应用并点击刷新。");
  };

  const parent = path ? path.substring(0, path.lastIndexOf("/")) || "/" : "";
  return <SafeAreaView style={styles.root}>
    <View style={styles.header}>
      <Text style={styles.title}>素材测试</Text>
      <Text style={styles.subtitle}>Android 本地素材目录浏览器</Text>
    </View>
    <View style={styles.path}><Text numberOfLines={2} style={styles.pathText}>{path || "尚未选择目录"}</Text></View>
    <View style={styles.actions}>
      <Pressable style={styles.button} onPress={() => void requestAccess()}><Text style={styles.buttonText}>授权文件访问</Text></Pressable>
      <Pressable style={styles.buttonSecondary} onPress={() => void load(path || undefined)}><Text style={styles.secondaryText}>刷新</Text></Pressable>
      <Pressable disabled={!path || path === "/"} style={styles.buttonSecondary} onPress={() => void load(parent)}><Text style={styles.secondaryText}>上一级</Text></Pressable>
    </View>
    {busy ? <ActivityIndicator style={{ marginTop: 24 }} /> : null}
    {message ? <Text style={styles.message}>{message}</Text> : null}
    <FlatList data={items} keyExtractor={(item) => item.path} contentContainerStyle={styles.list}
      renderItem={({ item }) => <Pressable style={styles.row} disabled={!item.isDirectory} onPress={() => void load(item.path)}>
        <Text style={styles.kind}>{item.isDirectory ? "📁" : item.kind === "image" ? "🖼" : item.kind === "video" ? "🎞" : "📄"}</Text>
        <View style={{ flex: 1 }}><Text numberOfLines={1} style={styles.name}>{item.name}</Text><Text style={styles.meta}>{item.isDirectory ? "文件夹" : item.size}</Text></View>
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
  secondaryText:{color:"#245b9e",fontWeight:"700",fontSize:13},message:{margin:18,color:"#9a5a13",fontSize:14,lineHeight:21},
  list:{padding:14},row:{backgroundColor:"#fff",borderRadius:10,padding:13,marginBottom:8,flexDirection:"row",alignItems:"center",gap:12},
  kind:{fontSize:20},name:{fontSize:14,fontWeight:"600",color:"#20334b"},meta:{fontSize:11,color:"#8291a3",marginTop:3},
  chevron:{fontSize:24,color:"#9aa8b8"},empty:{textAlign:"center",color:"#8b98a8",marginTop:36}
});