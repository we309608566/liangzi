package composite

import "testing"

func TestHumanFrameUsesOriginalDirectionStride(t *testing.T) {
    got, err := HumanFrame("walk", 7, 5)
    if err != nil { t.Fatal(err) }
    if got != 125 { t.Fatalf("walk frame = %d, want 125", got) }
}

func TestHumanLayersUse600FrameEquipmentBlocks(t *testing.T) {
    layers, err := HumanLayers(0, 2, 1, 3, 3600, "stand", 0, 0)
    if err != nil { t.Fatal(err) }
    if len(layers) != 3 { t.Fatalf("got %d layers, want 3", len(layers)) }
    // Stand frame zero is WORDER=0 for male: weapon is behind body.
    want := []LayerFrame{
        {Kind: Weapon, FileIndex: 1, Index: 1800, DrawOrder: 0},
        {Kind: Body, FileIndex: 1, Index: 1200, DrawOrder: 1},
        {Kind: Hair, FileIndex: -1, Index: 1200, DrawOrder: 2},
    }
    for i := range want {
        if layers[i] != want[i] { t.Fatalf("layer %d = %+v, want %+v", i, layers[i], want[i]) }
    }
}

func TestHumanLayersApplyWeaponOrderTable(t *testing.T) {
    // The male walk direction-one frame is 72; the original WORDER table marks it front-facing.
    layers, err := HumanLayers(0, 1, 0, 2, 3600, "walk", 1, 0)
    if err != nil { t.Fatal(err) }
    if len(layers) != 2 { t.Fatalf("got %d layers, want body and weapon", len(layers)) }
    if layers[0].Kind != Body || layers[1].Kind != Weapon {
        t.Fatalf("unexpected draw order: %+v", layers)
    }
}

func TestHumanFrameRejectsInvalidActionCoordinates(t *testing.T) {
    if _, err := HumanFrame("unknown", 0, 0); err == nil { t.Fatal("expected unknown action error") }
    if _, err := HumanFrame("stand", 8, 0); err == nil { t.Fatal("expected direction error") }
    if _, err := HumanFrame("stand", 0, 4); err == nil { t.Fatal("expected ordinal error") }
}

func TestHumanLayersSelectExternalWILByOriginalFileIndex(t *testing.T) {
    layers, err := HumanLayers(1, 101, 1, 201, 3600, "stand", 0, 0)
    if err != nil { t.Fatal(err) }
    var body, hair, weapon LayerFrame
    for _, layer := range layers {
        switch layer.Kind { case Body: body=layer; case Hair: hair=layer; case Weapon: weapon=layer }
    }
    if body.FileIndex!=50 || body.Index!=600 { t.Fatalf("external body ref=%+v, want file 50 frame 600",body) }
    if weapon.FileIndex!=100 || weapon.Index!=600 { t.Fatalf("external weapon ref=%+v, want file 100 frame 600",weapon) }
    if hair.FileIndex!=-1 || hair.Index!=1800 { t.Fatalf("hair ref=%+v, want global hair frame 1800",hair) }
}

func TestHumanDeathPoseUsesLastDirectionalDeathFrame(t *testing.T) {
    got,err:=HumanFrame("death_pose",7,0)
    if err!=nil { t.Fatal(err) }
    if got!=595 { t.Fatalf("death pose frame=%d, want 595",got) }
}

func TestHumanWingLayerUsesOriginalDirectionDependentDrawOrder(t *testing.T) {
    behind,err:=HumanLayersWithEffect(0,2,1,3,1,3600,0,"stand",3,0)
    if err!=nil { t.Fatal(err) }
    if behind[0].Kind!=Wing || behind[0].Index!=24 { t.Fatalf("back-facing wing layer=%+v, want HumEffect frame 24 first",behind[0]) }
    front,err:=HumanLayersWithEffect(0,2,1,3,1,3600,0,"stand",0,0)
    if err!=nil { t.Fatal(err) }
    if front[len(front)-1].Kind!=Wing || front[len(front)-1].Index!=0 { t.Fatalf("front-facing wing layer=%+v, want HumEffect frame 0 last",front[len(front)-1]) }
}

func TestHumanSpecialEffectUsesEffectLibraryOffset(t *testing.T) {
    layers,err:=HumanLayersWithEffect(0,2,1,0,50,3600,7,"stand",0,0)
    if err!=nil { t.Fatal(err) }
    last:=layers[len(layers)-1]
    if last.Kind!=SpecialEffect || last.Index!=359 { t.Fatalf("special effect layer=%+v, want Effect frame 359 last",last) }
}
