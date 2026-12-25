import { useState } from "react";
import { SafeAreaView, View, Text, Pressable, StyleSheet, ScrollView } from "react-native";

const tabs = ["文件", "任务", "记录", "设置"] as const;
type Tab = typeof tabs[number];
export default function Home() {
  const [tab, setTab] = useState<Tab>("文件");
  return <SafeAreaView style={s.safe}><View style={s.header}><Text style={s.title}>素材测试</Text><Text style={s.sub}>MaterialTester · Android</Text></View>
    <View style={s.nav}>{tabs.map(t=><Pressable key={t} onPress={()=>setTab(t)} style={[s.navItem,tab===t&&s.active]}><Text style={[s.navText,tab===t&&s.activeText]}>{t}</Text></Pressable>)}</View>
    <ScrollView contentContainerStyle={s.body}><Text style={s.heading}>{tab}管理</Text><View style={s.panel}><Text style={s.panelTitle}>{tab==="文件"?"素材文件":tab==="任务"?"处理队列":tab==="记录"?"操作记录":"应用设置"}</Text><Text style={s.desc}>{tab==="文件"?"选择设备中的素材目录，浏览、筛选并预览文件。":tab==="任务"?"查看文件处理任务及其进度。":tab==="记录"?"查看最近的文件操作记录。":"配置存储授权、缓存和应用行为。"}</Text></View><Text style={s.note}>当前为项目基础界面。完整文件浏览、加解密、任务控制及媒体预览模块正在按原始源码恢复。</Text></ScrollView>
  </SafeAreaView>;
}
const s=StyleSheet.create({safe:{flex:1,backgroundColor:"#f3f5f8"},header:{paddingHorizontal:22,paddingTop:18,paddingBottom:20,backgroundColor:"#fff"},title:{fontSize:26,fontWeight:"800",color:"#182230"},sub:{fontSize:12,color:"#7b8794",marginTop:4},nav:{flexDirection:"row",backgroundColor:"#fff",paddingHorizontal:12,paddingBottom:12,gap:8},navItem:{flex:1,paddingVertical:10,borderRadius:10,alignItems:"center",backgroundColor:"#f1f3f6"},active:{backgroundColor:"#203b63"},navText:{fontWeight:"600",color:"#566273"},activeText:{color:"#fff"},body:{padding:18,gap:14},heading:{fontSize:20,fontWeight:"700",color:"#1c2938"},panel:{padding:18,borderRadius:14,backgroundColor:"#fff",gap:8},panelTitle:{fontSize:17,fontWeight:"700",color:"#26384d"},desc:{fontSize:14,lineHeight:21,color:"#667386"},note:{fontSize:12,lineHeight:18,color:"#7c8794"}});
