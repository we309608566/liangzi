// Package composite reproduces the original Delphi human sprite frame addressing
// and draw-order rules. Source: lzxsz/MIR2 GameOfMir/Client/Actor.pas at
// 98711dad31567d9a7e272956f6c5a2487000848.
package composite

import "fmt"

const HumanFrameCount = 600

// OriginalHumanBaseFiles are the exact base WIL names configured by MShare.pas.
const (
    HumanBodyBaseFile = "Hum"
    HumanHairBaseFile = "Hair"
    HumanWeaponBaseFile = "Weapon"
    HumanWingBaseFile = "HumEffect"
    HumanSpecialEffectBaseFile = "Effect"
)

// HumanBodyVariantFile and HumanWeaponVariantFile return the numeric WIL base
// name used by ClMain.GetWHumImg and ClMain.GetWWeaponImg respectively.
func HumanBodyVariantFile(fileIndex int) string { return fmt.Sprintf("%d", fileIndex) }
func HumanWeaponVariantFile(fileIndex int) string { return fmt.Sprintf("%d", fileIndex) }


type Action struct {
    Start int
    Frames int
    Skip int
    FrameMS int
}

var HumanActions = map[string]Action{
    "stand": {0,4,4,200},
    "walk": {64,6,2,90},
    "run": {128,6,2,120},
    "rush_left": {128,3,5,120},
    "rush_right": {131,3,5,120},
    "war": {192,1,0,200},
    "hit": {200,6,2,85},
    "heavy_hit": {264,6,2,90},
    "big_hit": {328,8,0,70},
    "fire_hit_ready": {192,6,4,70},
    "spell": {392,6,2,60},
    "sit_down": {456,2,0,300},
    "struck": {472,3,5,70},
    "die": {536,4,4,120},
    "death_pose": {539,1,7,0},
}

type LayerKind string
const (
    Body LayerKind = "body"
    Hair LayerKind = "hair"
    Weapon LayerKind = "weapon"
    Wing LayerKind = "wing"
    Effect LayerKind = "effect"
    Wing LayerKind = "wing"
    SpecialEffect LayerKind = "special_effect"
)

type LayerFrame struct {
    Kind LayerKind
    FileIndex int // Delphi external-library selector; -1 means the global/base WIL.
    Index int
    DrawOrder int
}

// HumanFrame computes the source frame index for one action/direction/frame
// using the exact THumActor.CalcActorFrame formula.
func HumanFrame(action string, direction, ordinal int) (int, error) {
    a, ok := HumanActions[action]
    if !ok { return 0, fmt.Errorf("unknown original human action %q", action) }
    if direction < 0 || direction > 7 { return 0, fmt.Errorf("direction %d outside 0..7", direction) }
    if ordinal < 0 || ordinal >= a.Frames { return 0, fmt.Errorf("frame %d outside action frame count %d", ordinal, a.Frames) }
    return a.Start + direction*(a.Frames+a.Skip) + ordinal, nil
}

// HumanLayers returns the original body/hair/weapon frame references.
// hairImageCount is the image count of WHairImg.wil (the original global hair library).
// The caller decodes each referenced frame and composites using its own px/py offsets.
func HumanLayers(sex, dress, hair, weapon, hairImageCount int, action string, direction, ordinal int) ([]LayerFrame, error) {
    return HumanLayersWithEffect(sex, dress, hair, weapon, 0, hairImageCount, action, direction, ordinal)
}

// HumanLayersWithEffect includes the original HumEffect / Effect overlay.
// For directions 3..5 Delphi draws the wing behind the actor; for the other
// directions it draws the overlay after the body, hair, and weapon.
func HumanLayersWithEffect(sex, dress, hair, weapon, effect, hairImageCount int, action string, direction, ordinal int) ([]LayerFrame, error) {
    if sex < 0 || sex > 1 { return nil, fmt.Errorf("sex %d outside 0..1", sex) }
    frame, err := HumanFrame(action, direction, ordinal)
    if err != nil { return nil, err }
    layers := make([]LayerFrame, 0, 3)
    bodyFileIndex := (dress-sex)/2
    bodyIndex := HumanFrameCount*dress + frame
    if bodyFileIndex >= 50 { bodyIndex = HumanFrameCount*sex + frame }
    weaponFileIndex := (weapon-sex)/2
    weaponIndex := HumanFrameCount*weapon + frame
    if weaponFileIndex >= 100 { weaponIndex = HumanFrameCount*sex + frame }
    hairCount := hairImageCount / HumanFrameCount / 2
    if hairCount < 1 { hairCount = 1 }
    if hair > hairCount-1 { hair = hairCount-1 }
    hairType := hair*2
    hairIndex := -1
    if hairType > 1 { hairIndex = HumanFrameCount*(hairType+sex)+frame }

    // WORDER is indexed by sex and the current human action frame.
    behind := WeaponBehind(sex, frame)
    wingBehind := direction >= 3 && direction <= 5
    if effect > 0 && wingBehind {
        if effect == 50 {
            layers = append(layers, LayerFrame{Kind: Effect, FileIndex: -1, Index: 352 + ordinal%20, DrawOrder: 0})
        } else {
            effectIndex := (effect-1)*HumanFrameCount + frame
            if frame < 64 { effectIndex = (effect-1)*HumanFrameCount + direction*8 + ordinal%8 }
            layers = append(layers, LayerFrame{Kind: Wing, FileIndex: -1, Index: effectIndex, DrawOrder: 0})
        }
    }
    if weapon >= 2 && behind {
        layers = append(layers, LayerFrame{Kind: Weapon, FileIndex: weaponFileIndex, Index: weaponIndex, DrawOrder: 0})
    }
    layers = append(layers, LayerFrame{Kind: Body, FileIndex: bodyFileIndex, Index: bodyIndex, DrawOrder: 1})
    if hairIndex >= 0 {
        layers = append(layers, LayerFrame{Kind: Hair, FileIndex: -1, Index: hairIndex, DrawOrder: 2})
    }
    if weapon >= 2 && !behind {
        layers = append(layers, LayerFrame{Kind: Weapon, FileIndex: weaponFileIndex, Index: weaponIndex, DrawOrder: 3})
    }
    if effect > 0 && !wingBehind {
        if effect == 50 {
            layers = append(layers, LayerFrame{Kind: Effect, FileIndex: -1, Index: 352 + ordinal%20, DrawOrder: 4})
        } else {
            effectIndex := (effect-1)*HumanFrameCount + frame
            if frame < 64 { effectIndex = (effect-1)*HumanFrameCount + direction*8 + ordinal%8 }
            layers = append(layers, LayerFrame{Kind: Wing, FileIndex: -1, Index: effectIndex, DrawOrder: 4})
        }
    }
    return layers, nil
}

// HumanLayersWithEffect adds the original wing/effect layer. Ordinary wings
// use HumEffect.wil and are drawn behind the body for directions 3..5; other
// directions draw them above the body. Effect feature 50 uses Effect.wil.
func HumanLayersWithEffect(sex, dress, hair, weapon, effect, hairImageCount, wingFrame int, action string, direction, ordinal int) ([]LayerFrame, error) {
    layers, err := HumanLayers(sex, dress, hair, weapon, hairImageCount, action, direction, ordinal)
    if err != nil { return nil, err }
    if effect == 0 { return layers, nil }
    frame, err := HumanFrame(action, direction, ordinal)
    if err != nil { return nil, err }
    var overlay LayerFrame
    if effect == 50 {
        if frame > 536 { return layers, nil }
        overlay = LayerFrame{Kind: SpecialEffect, FileIndex: -1, Index: 352 + wingFrame%20, DrawOrder: 4}
    } else {
        if effect < 0 { return nil, fmt.Errorf("invalid human effect %d", effect) }
        index := HumanFrameCount*(effect-1) + frame
        if frame < 64 { index = HumanFrameCount*(effect-1) + direction*8 + wingFrame%8 }
        overlay = LayerFrame{Kind: Wing, FileIndex: -1, Index: index, DrawOrder: 4}
    }
    if effect != 50 && direction >= 3 && direction <= 5 {
        return append([]LayerFrame{overlay}, layers...), nil
    }
    return append(layers, overlay), nil
}

// Original WORDER[sex][frame], copied from the fixed Delphi source.
var weaponOrder = [2][HumanFrameCount]byte{
    {0,0,0,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,0,0,0,0,0,0,0,0,0,1,1,1,1,0,0,0,0,1,1,1,1,0,0,0,0,1,1,1,1,0,0,0,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,1,1,1,1,1,1,0,0,1,1,1,0,0,1,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,1,0,1,1,1,0,0,0,0,1,1,1,0,0,0,1,1,1,1,1,0,0,0,0,0,1,1,1,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,0,0,0,0,0,0,0,0,0,0,1,1,1,1,0,0,1,1,0,1,1,0,0,0,1,1,0,1,1,0,0,0,1,1,1,1,1,0,0,0,0,0,1,1,1,0,0,1,1,1,1,1,1,1,1,1,1,1,0,1,1,1,1,1,1,1,0,0,0,1,1,1,0,0,0,1,1,1,1,0,1,1,1,1,0,1,0,0,0,0,1,1,0,0,0,0,0,0,1,1,1,1,1,0,0,0,1,1,0,0,1,0,0,0,1,1,1,0,0,0,0,1,0,1,1,0,0,0,0,0,0,0,0,0,1,1,1,0,1,1,1,1,1,0,0,0,0,0,0,0,0,0,1,1,0,0,0,0,0,0,1,1,0,0,0,0,0,0,1,1,1,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,0,1,1,1,1,1,1,1,0,0,1,1,0,0,1,1,0,0,0,1,0,0,1,1,0,0,1,0,1,1,1,1,1,1,0,0,0,1,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,1,1,1,1,1,1,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1},
    {0,0,0,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,0,0,0,0,0,0,0,0,0,1,1,1,1,0,0,0,0,1,1,1,1,0,0,0,0,1,1,1,1,0,0,0,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,1,1,1,1,1,1,0,0,1,1,1,0,0,1,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,1,1,1,1,1,0,0,0,0,1,1,1,0,0,0,1,1,1,1,1,0,0,0,0,0,1,1,1,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,0,0,0,0,0,0,0,0,0,0,1,1,1,1,0,0,1,1,0,1,1,0,0,0,1,1,0,1,1,0,0,0,1,1,1,1,1,0,0,0,0,0,1,1,1,0,0,1,1,1,1,1,1,1,1,1,1,1,0,1,1,1,1,1,1,1,0,0,0,1,1,1,0,0,0,1,1,1,1,0,1,1,1,1,0,1,0,0,0,0,1,1,0,0,0,0,0,0,1,1,1,1,1,0,0,0,1,1,0,0,1,0,0,0,1,1,1,0,0,0,0,1,0,1,1,0,0,0,0,0,0,0,0,0,1,1,1,0,1,1,1,1,1,0,0,0,0,0,0,0,0,0,1,1,0,0,0,0,0,0,1,1,0,0,0,0,0,0,1,1,1,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,0,1,1,1,1,1,1,1,0,0,1,1,0,0,1,1,0,0,0,1,0,0,1,1,0,0,1,0,1,1,1,1,1,1,0,0,0,1,0,0,0,0,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,1,1,1,1,1,1,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1,0,0,0,1,1,1,1,1},
}

func WeaponBehind(sex, frame int) bool {
    if sex < 0 || sex > 1 || frame < 0 || frame >= HumanFrameCount { return false }
    return weaponOrder[sex][frame] == 0
}
