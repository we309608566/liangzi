package composite

import "testing"

func TestMonsterOffsetMatchesOriginalAppearanceGroups(t *testing.T) {
    cases := map[int]int{0:0, 11:230, 42:720, 132:440, 173:1050, 181:520, 196:2390, 207:3060, 216:2440, 229:0, 245:3100, 268:3150, 277:2720, 801:80, 902:184, 1001:0}
    for appearance, want := range cases {
        if got:=MonsterOffset(appearance); got!=want { t.Errorf("MonsterOffset(%d)=%d, want %d",appearance,got,want) }
    }
}

func TestMonsterFrameIndexUsesRaceActionAndAppearanceOffset(t *testing.T) {
    got,err:=MonsterFrameIndex(9, 11, "walk", 1, 0)
    if err!=nil { t.Fatal(err) }
    // MA9 walk: start 64, 6 frames + 2 skipped per direction; appearance 11 offset 280.
    if got!=302 { t.Fatalf("frame index=%d, want 302",got) }
}

func TestMonsterFrameIndexUsesAppearanceSpecificRace50Table(t *testing.T) {
    got,err:=MonsterFrameIndex(50, 23, "stand", 0, 0)
    if err!=nil { t.Fatal(err) }
    if got!=1080 { t.Fatalf("frame index=%d, want 1080",got) }
}

func TestMonsterFrameIndexRejectsUnsupportedOrEmptyAction(t *testing.T) {
    if _,err:=MonsterFrameIndex(999,0,"stand",0,0); err==nil { t.Fatal("expected unsupported race error") }
    if _,err:=MonsterFrameIndex(43,0,"walk",0,0); err==nil { t.Fatal("expected empty walk action error") }
}

func TestMonsterLibraryNamesFollowOriginalGroups(t *testing.T) {
    cases:=map[int]string{0:"Mon1",10:"Mon2",270:"Mon28",800:"Dragon",900:"Effect"}
    for appearance,want:=range cases {
        if got:=MonsterLibraryName(appearance); got!=want { t.Errorf("MonsterLibraryName(%d)=%q, want %q",appearance,got,want) }
    }
}

func TestMonsterDeathAndSkeletonUseOriginalSpecialDirectionStride(t *testing.T) {
    death,err:=MonsterFrameIndex(42,10,"death",1,0)
    if err!=nil { t.Fatal(err) }
    if death!=341 { t.Fatalf("skeleton direction frame=%d, want 341",death) }
    pose,err:=MonsterFrameIndex(42,10,"death_pose",1,0)
    if err!=nil { t.Fatal(err) }
    if pose!=279 { t.Fatalf("static death pose frame=%d, want 279",pose) }
}

func TestMonsterActionFitsRequiresAllDirectionsAndFrames(t *testing.T) {
    // MA9 walk uses 6 frames + 2 skipped frames per direction, beginning at 64.
    // Its last displayed frame is 64 + 7*8 + 5 = 125.
    if !MonsterActionFits(9, 0, "walk", 126) {
        t.Fatal("complete MA9 walk should fit in 126 frames")
    }
    if MonsterActionFits(9, 0, "walk", 125) {
        t.Fatal("partial MA9 walk must be rejected")
    }
    if MonsterActionFits(9, 0, "critical", 1000) {
        t.Fatal("zero-frame action must be rejected")
    }
}
