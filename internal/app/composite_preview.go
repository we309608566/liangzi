package app

import (
    "fmt"
    "path/filepath"
    "strings"
    "time"

    "github.com/hajimehoshi/ebiten/v2"
    "github.com/we309608566/liangzi/internal/animation"
    "github.com/we309608566/liangzi/internal/composite"
    "github.com/we309608566/liangzi/internal/wil"
)

type originalPreviewMode int

const (
    previewRaw originalPreviewMode = iota
    previewHuman
    previewMonster
)

var humanPreviewActions = []string{
    "stand", "walk", "run", "rush_left", "rush_right", "war",
    "hit", "heavy_hit", "big_hit", "fire_hit_ready", "spell", "sit_down", "struck", "die", "death_pose",
}

var monsterPreviewActions = []string{
    "stand", "walk", "attack", "critical", "struck", "die", "death", "death_pose",
}

func (g *Game) findOriginalLibrary(baseName, requiredFolder string) *wil.Library {
    // Prefer the Delphi resource folder, but do not reject an exact basename
    // when a user's resource pack is rooted one directory higher/lower.
    var fallback *wil.Library
    for _, entry := range g.libraries {
        base := strings.TrimSuffix(filepath.Base(entry.WILPath), filepath.Ext(entry.WILPath))
        if !strings.EqualFold(base, baseName) { continue }
        if requiredFolder == "" { return entry.Library }
        path := strings.ToLower(filepath.ToSlash(entry.WILPath))
        folder := "/" + strings.ToLower(strings.Trim(requiredFolder, "/")) + "/"
        if strings.Contains(path, folder) { return entry.Library }
        if fallback == nil { fallback = entry.Library }
    }
    return fallback
}

func (g *Game) findMonsterLibrary(appearance int) *wil.Library {
    name := composite.MonsterLibraryName(appearance)
    if name == "" { return nil }
    aliases := []string{name}
    switch name {
    case "Mon1": aliases = append(aliases, "WMon", "WMonImg")
    case "Dragon": aliases = append(aliases, "WDragon", "WDragonImg")
    case "Effect": aliases = append(aliases, "WEffect", "WEffectImg")
    default:
        if strings.HasPrefix(name, "Mon") {
            suffix := strings.TrimPrefix(name, "Mon")
            aliases = append(aliases, "WMon"+suffix)
        }
    }
    for _, alias := range aliases {
        if lib := g.findOriginalLibrary(alias, "Data"); lib != nil { return lib }
    }
    return nil
}

func (g *Game) setOriginalPreviewMode(mode originalPreviewMode) {
    g.previewMode = mode
    g.previewFrame = 0
    g.previewElapsed = 0
    g.previewActionIndex = 0
    g.previewDirection = 0
    g.playing = false
    if mode == previewRaw { g.selectFrame(g.frameIndex); return }
    g.renderOriginalPreview()
}

func (g *Game) originalActionNames() []string {
    if g.previewMode == previewHuman { return humanPreviewActions }
    if g.previewMode == previewMonster {
        libraryName := composite.MonsterLibraryName(g.monsterAppearance)
        lib := g.findMonsterLibrary(g.monsterAppearance)
        if lib == nil { return nil }
        imageCount := int(lib.Header.ImageCount)
        if len(lib.Index.Offsets) < imageCount { imageCount = len(lib.Index.Offsets) }
        out := make([]string, 0, len(monsterPreviewActions))
        for _, name := range monsterPreviewActions {
            if composite.MonsterActionFits(g.monsterRace, g.monsterAppearance, name, imageCount) {
                out = append(out, name)
            }
        }
        return out
    }
    return nil
}

func (g *Game) currentOriginalAction() string {
    names := g.originalActionNames()
    if len(names) == 0 { return "" }
    if g.previewActionIndex < 0 { g.previewActionIndex = 0 }
    if g.previewActionIndex >= len(names) { g.previewActionIndex = len(names)-1 }
    return names[g.previewActionIndex]
}

func (g *Game) originalFrameSpec() (int, time.Duration, error) {
    action := g.currentOriginalAction()
    if action == "" { return 0, defaultFrameDuration, fmt.Errorf("no action available for this original actor") }
    if g.previewMode == previewHuman {
        spec, ok := composite.HumanActions[action]
        if !ok { return 0, defaultFrameDuration, fmt.Errorf("missing original human action %s", action) }
        return spec.Frames, time.Duration(spec.FrameMS)*time.Millisecond, nil
    }
    spec, err := composite.MonsterActionSpec(g.monsterRace, g.monsterAppearance, action)
    if err != nil { return 0, defaultFrameDuration, err }
    return spec.Frames, time.Duration(spec.FrameMS)*time.Millisecond, nil
}

func (g *Game) renderOriginalPreview() {
    switch g.previewMode {
    case previewHuman:
        bodyFileIndex := (g.humanDress-g.humanSex)/2
        weaponFileIndex := (g.humanWeapon-g.humanSex)/2
        libs := composite.HumanLibraries{
            Hair: g.findOriginalLibrary(composite.HumanHairBaseFile, "Data"),
            HairImageCount: 0,
            Wing: g.findOriginalLibrary(composite.HumanWingBaseFile, "Data"),
            Effect: g.findOriginalLibrary(composite.HumanSpecialEffectBaseFile, "Data"),
            BodyVariants: make(map[int]*wil.Library),
            WeaponVariants: make(map[int]*wil.Library),
        }
        if libs.Hair != nil { libs.HairImageCount = int(libs.Hair.Header.ImageCount) }
        if bodyFileIndex >= 50 {
            libs.BodyVariants[bodyFileIndex] = g.findOriginalLibrary(composite.HumanBodyVariantFile(bodyFileIndex), "Graphics/Human")
        } else {
            libs.BodyBase = g.findOriginalLibrary(composite.HumanBodyBaseFile, "Data")
        }
        if weaponFileIndex >= 100 {
            libs.WeaponVariants[weaponFileIndex] = g.findOriginalLibrary(composite.HumanWeaponVariantFile(weaponFileIndex), "Graphics/Weapon")
        } else {
            libs.WeaponBase = g.findOriginalLibrary(composite.HumanWeaponBaseFile, "Data")
        }
        image, origin, refs, err := composite.DecodeHumanFrameWithEffect(
            libs, g.humanSex, g.humanDress, g.humanHair, g.humanWeapon, g.humanEffect, g.previewFrame,
            g.currentOriginalAction(), g.previewDirection, g.previewFrame,
        )
        if err != nil {
            g.sprite = nil
            g.spriteOffsetX, g.spriteOffsetY = 0, 0
            g.frameInfo = ""
            g.status = "Original human composite: " + err.Error()
            return
        }
        g.sprite = ebiten.NewImageFromImage(image)
        g.spriteOffsetX, g.spriteOffsetY = origin.X, origin.Y
        g.frameInfo = fmt.Sprintf(
            "ORIGINAL HUMAN | sex %d dress %d hair %d weapon %d effect %d | %s dir %d frame %d | layers %d",
            g.humanSex, g.humanDress, g.humanHair, g.humanWeapon, g.humanEffect,
            g.currentOriginalAction(), g.previewDirection, g.previewFrame, len(refs),
        )
        g.status = "Delphi human composition: Hum + Hair + Weapon + HumEffect/Effect with WORDER draw order"
    case previewMonster:
        libraryName := composite.MonsterLibraryName(g.monsterAppearance)
        lib := g.findMonsterLibrary(g.monsterAppearance)
        image, origin, index, err := composite.DecodeMonsterFrame(
            lib, g.monsterRace, g.monsterAppearance, g.currentOriginalAction(),
            g.previewDirection, g.previewFrame,
        )
        if err != nil {
            g.sprite = nil
            g.spriteOffsetX, g.spriteOffsetY = 0, 0
            g.frameInfo = ""
            g.status = "Original monster composite: " + err.Error()
            return
        }
        g.sprite = ebiten.NewImageFromImage(image)
        g.spriteOffsetX, g.spriteOffsetY = origin.X, origin.Y
        g.frameInfo = fmt.Sprintf(
            "ORIGINAL MONSTER | race %d appearance %d | %s dir %d frame %d | %s[%d]",
            g.monsterRace, g.monsterAppearance, g.currentOriginalAction(),
            g.previewDirection, g.previewFrame, libraryName, index,
        )
        g.status = "Delphi monster frame: GetRaceByPM + GetOffset + MonN/Dragon/Effect"
    }
}

func (g *Game) adjustOriginalAction(delta int) {
    names := g.originalActionNames()
    if len(names) == 0 { return }
    g.previewActionIndex = (g.previewActionIndex + delta) % len(names)
    if g.previewActionIndex < 0 { g.previewActionIndex += len(names) }
    g.previewFrame = 0
    g.previewElapsed = 0
    g.renderOriginalPreview()
}

func (g *Game) adjustOriginalDirection(delta int) {
    g.previewDirection = (g.previewDirection + delta) % 8
    if g.previewDirection < 0 { g.previewDirection += 8 }
    g.previewFrame = 0
    g.renderOriginalPreview()
}

func (g *Game) adjustOriginalFrame(delta int) {
    count, _, err := g.originalFrameSpec()
    if err != nil { g.status = err.Error(); return }
    g.previewFrame += delta
    if g.previewFrame < 0 { g.previewFrame = count-1 }
    if g.previewFrame >= count { g.previewFrame = 0 }
    g.previewElapsed = 0
    g.renderOriginalPreview()
}

// nextHumanVariant returns the next source-backed value for one original
// equipment selector. wrapped is true when the scan crossed the end.
func (g *Game) nextHumanVariant(selector, current int) (next int, changed, wrapped bool) {
    limit := 255
    if selector == 0 { limit = 1 }
    for step := 1; step <= limit+1; step++ {
        candidate := (current + step) % (limit + 1)
        if !g.humanVariantAvailable(selector, candidate) { continue }
        return candidate, candidate != current, candidate <= current
    }
    return current, false, false
}

// advanceHumanVariantSweep walks the actual combinations present in the
// scanned WIL set. Dress is the fastest-changing selector, followed by hair,
// weapon, effects and sex, matching an odometer rather than inventing missing assets.
func (g *Game) firstHumanVariant(selector int) int {
    for candidate := 0; candidate <= 255; candidate++ {
        if g.humanVariantAvailable(selector, candidate) { return candidate }
    }
    return 0
}

func (g *Game) advanceHumanVariantSweep() {
    values := []*int{&g.humanDress, &g.humanHair, &g.humanWeapon, &g.humanEffect, &g.humanSex}
    selectors := []int{1, 2, 3, 4, 0}
    for i, selector := range selectors {
        next, changed, wrapped := g.nextHumanVariant(selector, *values[i])
        if changed { *values[i] = next }
        if changed && !wrapped {
            if selector == 0 {
                // Sex-specific body and weapon variants can have different
                // availability. Rebase dependent selectors before decoding.
                g.humanDress = g.firstHumanVariant(1)
                g.humanHair = g.firstHumanVariant(2)
                g.humanWeapon = g.firstHumanVariant(3)
                g.humanEffect = g.firstHumanVariant(4)
            }
            return
        }
    }
}

// advanceOriginalSequence visits every action in the current action table,
// all eight directions, then advances to the next available appearance or
// human equipment combination. Every displayed frame still goes through the
// Delphi-derived frame resolver and layer compositor.
func (g *Game) advanceOriginalSequence() {
    g.previewElapsed = 0
    names := g.originalActionNames()
    if len(names) == 0 { return }
    g.previewFrame = 0
    if g.previewActionIndex+1 < len(names) {
        g.previewActionIndex++
        g.renderOriginalPreview()
        return
    }
    g.previewActionIndex = 0
    g.previewDirection++
    if g.previewDirection < 8 {
        g.renderOriginalPreview()
        return
    }
    g.previewDirection = 0
    if g.previewMode == previewHuman {
        g.advanceHumanVariantSweep()
    } else if g.previewMode == previewMonster {
        g.advanceMonsterCatalog()
    }
    g.renderOriginalPreview()
}

func (g *Game) advanceOriginalPreview(delta time.Duration) {
    count, frameDuration, err := g.originalFrameSpec()
    if err != nil || count <= 0 { return }
    if frameDuration <= 0 { frameDuration = defaultFrameDuration }
    g.previewElapsed += time.Duration(float64(delta) * g.speed)
    advanced := false
    for g.previewElapsed >= frameDuration {
        g.previewElapsed -= frameDuration
        g.previewFrame++
        advanced = true
        if g.previewFrame >= count {
            if g.mode == animation.Once {
                g.previewFrame = count-1
                g.playing = false
                break
            }
            g.advanceOriginalSequence()
            // Action frame counts and timings differ; begin the next action
            // on the next update instead of applying the old action's count.
            break
        }
    }
    if advanced { g.renderOriginalPreview() }
}

func (g *Game) adjustOriginalSelector(delta int) {
    if g.previewMode == previewHuman {
        g.humanSelector = (g.humanSelector + delta) % 5
        if g.humanSelector < 0 { g.humanSelector += 5 }
    } else if g.previewMode == previewMonster {
        g.monsterSelector = (g.monsterSelector + delta) % 2
        if g.monsterSelector < 0 { g.monsterSelector += 2 }
    }
    g.renderOriginalPreview()
}

func (g *Game) humanVariantAvailable(selector, value int) bool {
    frame, frameErr := composite.HumanFrame(g.currentOriginalAction(), g.previewDirection, 0)
    if frameErr != nil { return false }
    switch selector {
    case 0:
        return value >= 0 && value <= 1
    case 1:
        fileIndex := (value-g.humanSex)/2
        lib := g.findOriginalLibrary(composite.HumanBodyBaseFile, "Data")
        index := composite.HumanFrameCount*value + frame
        if fileIndex >= 50 {
            lib = g.findOriginalLibrary(composite.HumanBodyVariantFile(fileIndex), "Graphics/Human")
            index = composite.HumanFrameCount*g.humanSex + frame
        }
        return lib != nil && index >= 0 && index < int(lib.Header.ImageCount)
    case 2:
        hair := g.findOriginalLibrary(composite.HumanHairBaseFile, "Data")
        if hair == nil { return value == 0 }
        count := int(hair.Header.ImageCount)/composite.HumanFrameCount/2
        index := composite.HumanFrameCount*(value*2+g.humanSex)+frame
        return value >= 0 && value < count && index < int(hair.Header.ImageCount)
    case 3:
        if value < 2 { return value >= 0 }
        fileIndex := (value-g.humanSex)/2
        lib := g.findOriginalLibrary(composite.HumanWeaponBaseFile, "Data")
        index := composite.HumanFrameCount*value + frame
        if fileIndex >= 100 {
            lib = g.findOriginalLibrary(composite.HumanWeaponVariantFile(fileIndex), "Graphics/Weapon")
            index = composite.HumanFrameCount*g.humanSex + frame
        }
        return lib != nil && index >= 0 && index < int(lib.Header.ImageCount)
    case 4:
        if value == 0 { return true }
        frame, err := composite.HumanFrame(g.currentOriginalAction(), g.previewDirection, 0)
        if err != nil { return false }
        if value == 50 {
            lib := g.findOriginalLibrary(composite.HumanSpecialEffectBaseFile, "Data")
            index := 352 + g.previewFrame%20
            return lib != nil && index >= 0 && index < int(lib.Header.ImageCount) && frame <= 536
        }
        if value < 1 || value >= 50 { return false }
        lib := g.findOriginalLibrary(composite.HumanWingBaseFile, "Data")
        index := (value-1)*composite.HumanFrameCount + frame
        if frame < 64 { index = (value-1)*composite.HumanFrameCount + g.previewDirection*8 + g.previewFrame%8 }
        return lib != nil && index >= 0 && index < int(lib.Header.ImageCount)
    }
    return false
}

func (g *Game) stepMonsterAppearance(delta int) bool {
    if delta == 0 { return true }
    candidates := make([]int, 0, 301)
    for value:=0; value<=279; value++ { candidates=append(candidates,value) }
    for value:=800; value<=808; value++ { candidates=append(candidates,value) }
    for value:=900; value<=903; value++ { candidates=append(candidates,value) }
    current := -1
    for i,value := range candidates { if value==g.monsterAppearance { current=i; break } }
    if current < 0 { current=len(candidates)-1 }
    for tries:=0; tries<len(candidates); tries++ {
        current = (current + delta) % len(candidates)
        if current < 0 { current += len(candidates) }
        candidate := candidates[current]
        if candidate == g.monsterAppearance { continue }
        lib := g.findMonsterLibrary(candidate)
        if lib == nil { continue }
        imageCount := int(lib.Header.ImageCount)
        if len(lib.Index.Offsets) < imageCount { imageCount = len(lib.Index.Offsets) }
        found := false
        for _, action := range monsterPreviewActions {
            if composite.MonsterActionFits(g.monsterRace, candidate, action, imageCount) {
                found = true
                break
            }
        }
        if found { g.monsterAppearance = candidate; return true }
    }
    return false
}

// advanceMonsterCatalog moves through every source-backed appearance for the
// current race, then advances through the original race/action table.
func (g *Game) advanceMonsterCatalog() {
    if g.stepMonsterAppearance(1) { return }
    races := composite.KnownMonsterRaces()
    current := 0
    for i, race := range races { if race == g.monsterRace { current = i; break } }
    for step:=1; step<=len(races); step++ {
        g.monsterRace = races[(current+step)%len(races)]
        g.monsterAppearance = -1
        if g.stepMonsterAppearance(1) { return }
    }
    g.monsterAppearance = 0
    g.status = "No source-backed monster appearance found in the scanned libraries"
}

func (g *Game) adjustOriginalVariant(delta int) {
    if g.previewMode == previewHuman {
        switch g.humanSelector {
        case 0:
            g.humanSex = (g.humanSex + delta) % 2
            if g.humanSex < 0 { g.humanSex += 2 }
        case 1,2,3,4:
            current := g.humanDress
            if g.humanSelector == 2 { current = g.humanHair }
            if g.humanSelector == 3 { current = g.humanWeapon }
            if g.humanSelector == 4 { current = g.humanEffect }
            for tries:=0; tries<256; tries++ {
                next := current + delta
                if next < 0 { next = 255 }
                if next > 255 { next = 0 }
                if g.humanVariantAvailable(g.humanSelector, next) {
                    if g.humanSelector == 1 { g.humanDress = next }
                    if g.humanSelector == 2 { g.humanHair = next }
                    if g.humanSelector == 3 { g.humanWeapon = next }
                    if g.humanSelector == 4 { g.humanEffect = next }
                    break
                }
                current = next
            }
        }
    } else if g.previewMode == previewMonster {
        if g.monsterSelector == 0 {
            races := composite.KnownMonsterRaces()
            if len(races) > 0 {
                current := 0
                for i, race := range races { if race == g.monsterRace { current = i; break } }
                current = (current + delta) % len(races)
                if current < 0 { current += len(races) }
                g.monsterRace = races[current]
            }
        } else if !g.stepMonsterAppearance(delta) {
            g.status = "No matching original monster appearance/library found for this race"
        }
    }
    g.previewFrame = 0
    g.previewActionIndex = 0
    g.previewElapsed = 0
    g.renderOriginalPreview()
}

func (g *Game) handleOriginalTopControl(x int) {
    switch {
    case x >= 12 && x < 70: g.setOriginalPreviewMode(previewRaw)
    case x >= 70 && x < 128: g.setOriginalPreviewMode(previewHuman)
    case x >= 128 && x < 186: g.setOriginalPreviewMode(previewMonster)
    case x >= 186 && x < 244: if g.previewMode != previewRaw { g.adjustOriginalAction(-1) }
    case x >= 244 && x < 302: if g.previewMode != previewRaw { g.adjustOriginalAction(1) }
    case x >= 302 && x < 360: if g.previewMode != previewRaw { g.adjustOriginalDirection(1) }
    }
}

func (g *Game) handleOriginalBottomControl(x int) {
    if g.previewMode == previewRaw { return }
    switch {
    case x >= 12 && x < 70: g.adjustOriginalSelector(-1)
    case x >= 70 && x < 128: g.adjustOriginalSelector(1)
    case x >= 128 && x < 186: g.adjustOriginalVariant(-1)
    case x >= 186 && x < 244: g.adjustOriginalVariant(1)
    case x >= 244 && x < 302: g.adjustOriginalFrame(-1)
    case x >= 302 && x < 360: g.adjustOriginalFrame(1)
    }
}
