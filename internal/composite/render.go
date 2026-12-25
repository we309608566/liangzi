package composite

import (
    "fmt"
    "image"

    "github.com/we309608566/liangzi/internal/render"
    "github.com/we309608566/liangzi/internal/wil"
)

type HumanLibraries struct {
    BodyBase *wil.Library
    BodyVariants map[int]*wil.Library // keyed by Delphi (dress-sex)/2
    Hair *wil.Library
    WeaponBase *wil.Library
    WeaponVariants map[int]*wil.Library // keyed by Delphi (weapon-sex)/2
    Wing *wil.Library
    Effect *wil.Library
    HairImageCount int
}

// DecodeHumanFrame loads the exact body/hair/weapon indices selected by the
// original Delphi frame rules, then composites them using each WIL frame's px/py.
func DecodeHumanFrame(libs HumanLibraries, sex, dress, hair, weapon int, action string, direction, ordinal int) (*image.RGBA, image.Point, []LayerFrame, error) {
    return DecodeHumanFrameWithEffect(libs, sex, dress, hair, weapon, 0, 0, action, direction, ordinal)
}

func DecodeHumanFrameWithEffect(libs HumanLibraries, sex, dress, hair, weapon, effect, wingFrame int, action string, direction, ordinal int) (*image.RGBA, image.Point, []LayerFrame, error) {
    refs, err := HumanLayersWithEffect(sex, dress, hair, weapon, effect, libs.HairImageCount, wingFrame, action, direction, ordinal)
    if err != nil { return nil, image.Point{}, nil, err }
    layers := make([]render.Layer, 0, len(refs))
    for _, ref := range refs {
        var lib *wil.Library
        switch ref.Kind {
        case Body:
            if ref.FileIndex >= 50 { lib = libs.BodyVariants[ref.FileIndex] } else { lib = libs.BodyBase }
        case Hair: lib = libs.Hair
        case Wing: lib = libs.Wing
        case SpecialEffect: lib = libs.Effect
        case Weapon:
            if ref.FileIndex >= 100 { lib = libs.WeaponVariants[ref.FileIndex] } else { lib = libs.WeaponBase }
        default: return nil, image.Point{}, nil, fmt.Errorf("unknown human layer %q", ref.Kind)
        }
        if lib == nil { return nil, image.Point{}, nil, fmt.Errorf("missing %s WIL library", ref.Kind) }
        frame, frameErr := lib.Frame(ref.Index, 0)
        if frameErr != nil { return nil, image.Point{}, nil, fmt.Errorf("%s frame %d: %w", ref.Kind, ref.Index, frameErr) }
        rgba, rgbaErr := render.ToRGBA(frame, lib.Palette, false)
        if rgbaErr != nil { return nil, image.Point{}, nil, fmt.Errorf("%s frame %d conversion: %w", ref.Kind, ref.Index, rgbaErr) }
        layers = append(layers, render.Layer{Image: rgba, OffsetX: frame.OffsetX, OffsetY: frame.OffsetY})
    }
    composed, origin, err := render.Compose(layers)
    if err != nil { return nil, image.Point{}, nil, err }
    return composed, origin, refs, nil
}

// DecodeMonsterFrame uses the original race action table and appearance offset
// to load one complete monster body frame from its corresponding WMon library.
func DecodeMonsterFrame(lib *wil.Library, race, appearance int, action string, direction, ordinal int) (*image.RGBA, image.Point, int, error) {
    if lib == nil { return nil, image.Point{}, 0, fmt.Errorf("missing %s WIL library", MonsterLibraryName(appearance)) }
    index, err := MonsterFrameIndex(race, appearance, action, direction, ordinal)
    if err != nil { return nil, image.Point{}, 0, err }
    frame, err := lib.Frame(index, 0)
    if err != nil { return nil, image.Point{}, index, fmt.Errorf("monster frame %d: %w", index, err) }
    rgba, err := render.ToRGBA(frame, lib.Palette, false)
    if err != nil { return nil, image.Point{}, index, fmt.Errorf("monster frame %d conversion: %w", index, err) }
    return rgba, image.Pt(frame.OffsetX, frame.OffsetY), index, nil
}
