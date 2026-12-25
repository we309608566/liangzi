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
        {Kind: Weapon, Index: 1800, DrawOrder: 0},
        {Kind: Body, Index: 1200, DrawOrder: 1},
        {Kind: Hair, Index: 1200, DrawOrder: 2},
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
