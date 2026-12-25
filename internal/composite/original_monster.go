// Package composite reproduces original Delphi monster frame addressing.
// Data copied from lzxsz/MIR2 GameOfMir/Client/Actor.pas at
// 98711dad31567d9a7e272956f6c5a2487000848.
package composite

import (
 "fmt"
 "sort"
)

var monsterActions = map[int]map[string]Action{
9: {Stand: Action{Start:0, Frames:1, Skip:7, FrameMS:200}, Walk: Action{Start:64, Frames:6, Skip:2, FrameMS:120}, Attack: Action{Start:64, Frames:6, Skip:2, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:64, Frames:6, Skip:2, FrameMS:100}, Die: Action{Start:0, Frames:1, Skip:7, FrameMS:140}, Death: Action{Start:0, Frames:1, Skip:7, FrameMS:0}},
10: {Stand: Action{Start:0, Frames:4, Skip:4, FrameMS:200}, Walk: Action{Start:64, Frames:6, Skip:2, FrameMS:120}, Attack: Action{Start:128, Frames:4, Skip:4, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:192, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:208, Frames:4, Skip:4, FrameMS:140}, Death: Action{Start:272, Frames:1, Skip:0, FrameMS:0}},
11: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:120}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:140}, Death: Action{Start:340, Frames:1, Skip:0, FrameMS:0}},
12: {Stand: Action{Start:0, Frames:4, Skip:4, FrameMS:200}, Walk: Action{Start:64, Frames:6, Skip:2, FrameMS:120}, Attack: Action{Start:128, Frames:6, Skip:2, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:192, Frames:2, Skip:0, FrameMS:150}, Die: Action{Start:208, Frames:4, Skip:4, FrameMS:160}, Death: Action{Start:272, Frames:1, Skip:0, FrameMS:0}},
13: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:10, Frames:8, Skip:2, FrameMS:160}, Attack: Action{Start:30, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:110, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:130, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:20, Frames:9, Skip:0, FrameMS:150}},
14: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:340, Frames:10, Skip:0, FrameMS:100}},
15: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:1, Frames:1, Skip:0, FrameMS:100}},
16: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:160}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:4, Skip:6, FrameMS:160}, Death: Action{Start:0, Frames:1, Skip:0, FrameMS:160}},
17: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:60}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:100}, Death: Action{Start:340, Frames:1, Skip:0, FrameMS:140}},
19: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:140}, Death: Action{Start:340, Frames:1, Skip:0, FrameMS:140}},
20: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:100}, Death: Action{Start:340, Frames:10, Skip:0, FrameMS:170}},
21: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:10, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:20, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:30, Frames:10, Skip:0, FrameMS:160}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
22: {Stand: Action{Start:80, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:160, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:240, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:320, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:340, Frames:10, Skip:0, FrameMS:160}, Death: Action{Start:0, Frames:6, Skip:4, FrameMS:170}},
23: {Stand: Action{Start:20, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:100, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:180, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:260, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:280, Frames:10, Skip:0, FrameMS:160}, Death: Action{Start:0, Frames:20, Skip:0, FrameMS:100}},
24: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:240, Frames:6, Skip:4, FrameMS:100}, Struck: Action{Start:320, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:340, Frames:10, Skip:0, FrameMS:140}, Death: Action{Start:420, Frames:1, Skip:0, FrameMS:140}},
25: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:70, Frames:10, Skip:0, FrameMS:200}, Attack: Action{Start:20, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:10, Frames:6, Skip:4, FrameMS:120}, Struck: Action{Start:50, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:60, Frames:10, Skip:0, FrameMS:200}, Death: Action{Start:80, Frames:10, Skip:0, FrameMS:200}},
26: {Stand: Action{Start:0, Frames:1, Skip:7, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:160}, Attack: Action{Start:56, Frames:6, Skip:2, FrameMS:500}, Critical: Action{Start:64, Frames:6, Skip:2, FrameMS:500}, Struck: Action{Start:0, Frames:4, Skip:4, FrameMS:100}, Die: Action{Start:24, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:150}},
27: {Stand: Action{Start:0, Frames:1, Skip:7, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:160}, Attack: Action{Start:0, Frames:0, Skip:0, FrameMS:250}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:250}, Struck: Action{Start:0, Frames:0, Skip:0, FrameMS:100}, Die: Action{Start:0, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:150}},
28: {Stand: Action{Start:80, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:160, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:0, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:0, Frames:10, Skip:0, FrameMS:100}},
29: {Stand: Action{Start:80, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:160, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:240, Frames:6, Skip:4, FrameMS:100}, Critical: Action{Start:0, Frames:10, Skip:0, FrameMS:100}, Struck: Action{Start:320, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:340, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:0, Frames:10, Skip:0, FrameMS:100}},
30: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:10, Skip:0, FrameMS:200}, Attack: Action{Start:10, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:10, Frames:6, Skip:4, FrameMS:120}, Struck: Action{Start:20, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:30, Frames:20, Skip:0, FrameMS:150}, Death: Action{Start:0, Frames:10, Skip:0, FrameMS:200}},
31: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:10, Skip:0, FrameMS:200}, Attack: Action{Start:10, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:0, Frames:6, Skip:4, FrameMS:120}, Struck: Action{Start:0, Frames:2, Skip:8, FrameMS:100}, Die: Action{Start:20, Frames:10, Skip:0, FrameMS:200}, Death: Action{Start:0, Frames:10, Skip:0, FrameMS:200}},
32: {Stand: Action{Start:0, Frames:1, Skip:9, FrameMS:200}, Walk: Action{Start:0, Frames:6, Skip:4, FrameMS:200}, Attack: Action{Start:0, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:0, Frames:6, Skip:4, FrameMS:120}, Struck: Action{Start:0, Frames:2, Skip:8, FrameMS:100}, Die: Action{Start:80, Frames:10, Skip:0, FrameMS:80}, Death: Action{Start:80, Frames:10, Skip:0, FrameMS:200}},
33: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:200}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:340, Frames:6, Skip:4, FrameMS:120}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:200}, Death: Action{Start:260, Frames:10, Skip:0, FrameMS:200}},
34: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:200}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:320, Frames:6, Skip:4, FrameMS:120}, Struck: Action{Start:400, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:420, Frames:20, Skip:0, FrameMS:200}, Death: Action{Start:420, Frames:20, Skip:0, FrameMS:200}},
35: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:30, Frames:10, Skip:0, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:0, Frames:1, Skip:9, FrameMS:0}, Die: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
36: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:30, Frames:20, Skip:0, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:0, Frames:1, Skip:9, FrameMS:0}, Die: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
37: {Stand: Action{Start:30, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:30, Frames:4, Skip:6, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:0, Frames:1, Skip:9, FrameMS:0}, Die: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
38: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:80, Frames:6, Skip:4, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Die: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
39: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:300}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:10, Frames:6, Skip:4, FrameMS:150}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:20, Frames:2, Skip:0, FrameMS:150}, Die: Action{Start:30, Frames:10, Skip:0, FrameMS:80}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
40: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:250}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:210}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:110}, Critical: Action{Start:580, Frames:20, Skip:0, FrameMS:135}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:120}, Die: Action{Start:260, Frames:20, Skip:0, FrameMS:130}, Death: Action{Start:260, Frames:20, Skip:0, FrameMS:130}},
41: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Die: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
42: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:10, Frames:8, Skip:2, FrameMS:160}, Attack: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Die: Action{Start:30, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:30, Frames:10, Skip:0, FrameMS:150}},
43: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:160}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:160}, Critical: Action{Start:160, Frames:6, Skip:4, FrameMS:160}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:150}, Die: Action{Start:260, Frames:10, Skip:0, FrameMS:120}, Death: Action{Start:340, Frames:10, Skip:0, FrameMS:100}},
44: {Stand: Action{Start:0, Frames:10, Skip:0, FrameMS:300}, Walk: Action{Start:10, Frames:6, Skip:4, FrameMS:150}, Attack: Action{Start:20, Frames:6, Skip:4, FrameMS:150}, Critical: Action{Start:40, Frames:10, Skip:0, FrameMS:150}, Struck: Action{Start:40, Frames:2, Skip:8, FrameMS:150}, Die: Action{Start:30, Frames:6, Skip:4, FrameMS:150}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
45: {Stand: Action{Start:0, Frames:10, Skip:0, FrameMS:300}, Walk: Action{Start:0, Frames:10, Skip:0, FrameMS:300}, Attack: Action{Start:10, Frames:10, Skip:0, FrameMS:300}, Critical: Action{Start:10, Frames:10, Skip:0, FrameMS:100}, Struck: Action{Start:0, Frames:1, Skip:9, FrameMS:300}, Die: Action{Start:0, Frames:1, Skip:9, FrameMS:300}, Death: Action{Start:0, Frames:1, Skip:9, FrameMS:300}},
46: {Stand: Action{Start:0, Frames:20, Skip:0, FrameMS:100}, Walk: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Attack: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Critical: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Struck: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Die: Action{Start:0, Frames:0, Skip:0, FrameMS:0}, Death: Action{Start:0, Frames:0, Skip:0, FrameMS:0}},
47: {Stand: Action{Start:0, Frames:4, Skip:6, FrameMS:200}, Walk: Action{Start:80, Frames:6, Skip:4, FrameMS:200}, Attack: Action{Start:160, Frames:6, Skip:4, FrameMS:120}, Critical: Action{Start:260, Frames:6, Skip:4, FrameMS:120}, Struck: Action{Start:240, Frames:2, Skip:0, FrameMS:100}, Die: Action{Start:524, Frames:6, Skip:0, FrameMS:200}, Death: Action{Start:524, Frames:6, Skip:0, FrameMS:200}},
}

var monsterRaceActions = map[int]int{
 9:9, 10:10, 11:11, 12:12, 13:14, 14:14, 15:15, 16:16,
 17:14, 18:14, 19:19, 20:19, 21:19, 22:15, 23:14, 24:12,
 30:17, 31:17, 32:24, 33:25, 34:30, 35:31, 36:32, 37:19,
 40:19, 41:20, 42:20, 43:21, 45:19, 47:22, 48:23, 49:23,
 52:19, 53:19, 54:28, 55:29, 60:33, 61:33, 62:33, 63:34,
 64:19, 65:19, 66:19, 67:19, 68:19, 69:19, 70:33, 71:33,
 72:33, 73:19, 74:19, 75:39, 76:38, 77:39, 78:40, 79:19,
 80:42, 81:43, 83:44, 84:45, 85:45, 86:45, 87:45, 88:45,
 89:45, 90:30, 98:27, 99:26,
}

var race50AppearanceActions = map[int]int{
 23:36, 24:37, 25:37, 26:35, 27:37, 28:35, 29:35, 30:35,
 31:35, 32:37, 33:35, 34:35, 35:41, 36:41, 37:41, 38:41,
 39:41, 40:41, 41:41, 42:46, 43:46, 44:46, 45:46, 46:46,
 47:46, 48:41, 49:41, 50:41, 51:35, 52:41, 53:41,
}

// MonsterOffset is the original GetOffset(m_wAppearance) lookup.
func MonsterOffset(appearance int) int {
 if appearance >= 1000 { return 0 }
 group, pos := appearance/10, appearance%10
 switch group {
 case 0: return pos*280
 case 1: return pos*230
 case 2,3,7,8,9,10,11,12,14,15,16: return pos*360
 case 4: if pos==1{return 600}; return pos*360
 case 5: return pos*430
 case 6: return pos*440
 case 13: if v,ok:=map[int]int{0:0,1:360,2:440,3:550}[pos]; ok{return v}; return pos*360
 case 17: if pos==2{return 920}; return pos*350
 case 18: return map[int]int{0:0,1:520,2:950}[pos]
 case 19: return map[int]int{0:0,1:370,2:810,3:1250,4:1630,5:2010,6:2390}[pos]
 case 20: return map[int]int{0:0,1:360,2:720,3:1080,4:1440,5:1800,6:2350,7:3060}[pos]
 case 21: return map[int]int{0:0,1:460,2:820,3:1180,4:1540,5:1900,6:2440,7:2570,8:2700}[pos]
 case 22: return map[int]int{0:0,1:430,2:1290,3:1810}[pos]
 case 23: return map[int]int{0:0,1:440,2:820,3:1360,4:1420,5:1450,6:1560,7:1670,8:2270,9:2700}[pos]
 case 24: return map[int]int{0:0,1:350,2:700,3:1050,4:1650,5:3100,6:3450,7:3880,8:4230,9:4580}[pos]
 case 25: return map[int]int{0:0,1:350,2:700,3:1050,4:1400,5:1750,6:2180,7:2530,8:3000,9:3810}[pos]
 case 26: return map[int]int{0:0,1:370,2:720,3:1080,4:1430,5:1780,6:2290,7:2720,8:3150,9:4000}[pos]
 case 27: return map[int]int{0:0,1:350,2:700,3:1210,4:1720,5:2170,6:2250,7:2720}[pos]
 case 80: return map[int]int{0:0,1:80,2:300,3:301,4:302,5:320,6:321,7:322,8:321}[pos]
 case 90: return map[int]int{0:80,1:168,2:184,3:200}[pos]
 }
 return 0
}

// MonsterLibraryName follows aGetMonImg: appearance div 10 selects WMon,
// WMon2..WMon28, WDragon, or WEffect.
func MonsterLibraryName(appearance int) string {
 group:=appearance/10
 if group==80{return "WDragon"}
 if group==90{return "WEffect"}
 if group==0{return "WMon"}
 if group>=1 && group<=27{return fmt.Sprintf("WMon%d",group+1)}
 return ""
}

// MonsterFrameIndex resolves one original monster animation frame.
// race selects GetRaceByPM's action table; appearance selects both image
// library and GetOffset; direction/ordinal use the selected action's stride.
func MonsterFrameIndex(race, appearance int, action string, direction, ordinal int) (int,error) {
 tableID,ok:=monsterRaceActions[race]
 if race==50 {
   tableID,ok=race50AppearanceActions[appearance]
   if !ok { tableID,ok=35,true }
 }
 if !ok { return 0,fmt.Errorf("unsupported original monster race %d",race) }
 table,ok:=monsterActions[tableID]
 if !ok { return 0,fmt.Errorf("missing original monster action table MA%d",tableID) }
 a,ok:=table[action]
 if !ok { return 0,fmt.Errorf("unknown original monster action %q",action) }
 if a.Frames<=0 { return 0,fmt.Errorf("monster race %d action %s has no frames",race,action) }
 if direction<0 || direction>7 { return 0,fmt.Errorf("direction %d outside 0..7",direction) }
 if ordinal<0 || ordinal>=a.Frames { return 0,fmt.Errorf("frame %d outside action frame count %d",ordinal,a.Frames) }
 return MonsterOffset(appearance)+a.Start+direction*(a.Frames+a.Skip)+ordinal,nil
}

// KnownMonsterRaces returns races with an explicit GetRaceByPM entry.
func KnownMonsterRaces() []int {
 out:=make([]int,0,len(monsterRaceActions)+1)
 for race:=range monsterRaceActions { out=append(out,race) }
 out=append(out,50)
 sort.Ints(out)
 return out
}
