package composite

import "testing"

func TestMonsterOffsetMatchesOriginalAppearanceGroups(t *testing.T) {
    cases := map[int]int{0:0, 11:600, 42:720, 132:720, 173:920, 181:520, 196:2390, 207:3060, 216:2440, 229:2700, 245:3100, 268:3150, 277:2720, 801:80, 902:184, 1001:0}
    for appearance, want := range cases {
        if got:=MonsterOffset(appearance); got!=want { t.Errorf("MonsterOffset(%d)=%d, want %d",appearance,got,want) }
    }
}

func TestMonsterFrameIndexUsesRaceActionAndAppearanceOffset(t *testing.T) {
    got,err:=MonsterFrameIndex(9, 11, "walk", 1, 0)
    if err!=nil { t.Fatal(err) }
    // MA9 walk: start 64, 6 frames + 2 skipped per direction; appearance 11 offset 280.
    if got!=352 { t.Fatalf("frame index=%d, want 352",got) }
}

func TestMonsterFrameIndexUsesAppearanceSpecificRace50Table(t *testing.T) {
    got,err:=MonsterFrameIndex(50, 23, "stand", 0, 0)
    if err!=nil { t.Fatal(err) }
    if got!=0 { t.Fatalf("frame index=%d, want 0",got) }
}

func TestMonsterFrameIndexRejectsUnsupportedOrEmptyAction(t *testing.T) {
    if _,err:=MonsterFrameIndex(999,0,"stand",0,0); err==nil { t.Fatal("expected unsupported race error") }
    if _,err:=MonsterFrameIndex(43,0,"walk",0,0); err==nil { t.Fatal("expected empty walk action error") }
}

func TestMonsterLibraryNamesFollowOriginalGroups(t *testing.T) {
    cases:=map[int]string{0:"WMon",10:"WMon2",270:"WMon28",800:"WDragon",900:"WEffect"}
    for appearance,want:=range cases {
        if got:=MonsterLibraryName(appearance); got!=want { t.Errorf("MonsterLibraryName(%d)=%q, want %q",appearance,got,want) }
    }
}
