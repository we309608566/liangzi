package app

import (
	"fmt"
	"image/color"
	"path/filepath"
	"sort"
	"strings"
	"time"

	"github.com/hajimehoshi/ebiten/v2"
	"github.com/hajimehoshi/ebiten/v2/ebitenutil"
	"github.com/hajimehoshi/ebiten/v2/inpututil"
	"github.com/we309608566/liangzi/internal/animation"
	"github.com/we309608566/liangzi/internal/render"
	"github.com/we309608566/liangzi/internal/wil"
)

const (
	androidDataDir = "/storage/emulated/0/mir/Data"
	desktopAssetDir = "./assets"
	controlY = 92
	layerControlY = 132
	libraryControlY = 172
	controlW = 54
	controlH = 34
	defaultFrameDuration = 100 * time.Millisecond
)

type Game struct {
	tick uint64
	loaded bool
	status string
	source string
	sprite *ebiten.Image
	spriteOffsetX int
	spriteOffsetY int
	frameInfo string
	previewMode originalPreviewMode
	humanSex int
	humanDress int
	humanHair int
	humanWeapon int
	humanEffect int
	humanSelector int
	monsterRace int
	monsterAppearance int
	monsterSelector int
	previewActionIndex int
	previewDirection int
	previewFrame int
	previewElapsed time.Duration
	library *wil.Library
	libraries []wil.LibraryEntry
	layerLibraries []int
	layerSpeeds []float64
	layerStarts []int
	layerEnds []int
	multiPlayer *animation.MultiTrackPlayer
	frameIndex int
	frameCount int
	layerFrames []int
	activeLayer int
	clip *animation.Clip
	player *animation.Player
	playing bool
	mode animation.PlaybackMode
	speed float64
	lastUpdate time.Time
}

func New() *Game {
	return &Game{status: "Searching for a WIL/WIX pair...", speed: 1, mode: animation.Loop, humanHair: 1, monsterRace: 9, layerFrames: []int{0}, layerLibraries: []int{0}, layerSpeeds: []float64{1}, layerStarts: []int{0}, layerEnds: []int{0}, lastUpdate: time.Now()}
}

func (g *Game) Update() error {
	now := time.Now()
	delta := now.Sub(g.lastUpdate)
	g.lastUpdate = now
	g.tick++
	if !g.loaded {
		g.loaded = true
		g.loadFirstLibrary()
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyH) { g.setOriginalPreviewMode(previewHuman) }
	if inpututil.IsKeyJustPressed(ebiten.KeyG) { g.setOriginalPreviewMode(previewMonster) }
	if inpututil.IsKeyJustPressed(ebiten.KeyC) { g.setOriginalPreviewMode(previewRaw) }
	if inpututil.IsKeyJustPressed(ebiten.KeyQ) && g.previewMode != previewRaw { g.adjustOriginalAction(-1) }
	if inpututil.IsKeyJustPressed(ebiten.KeyE) && g.previewMode != previewRaw { g.adjustOriginalAction(1) }
	if inpututil.IsKeyJustPressed(ebiten.KeyZ) && g.previewMode != previewRaw { g.adjustOriginalDirection(-1) }
	if inpututil.IsKeyJustPressed(ebiten.KeyX) && g.previewMode != previewRaw { g.adjustOriginalDirection(1) }
	if inpututil.IsKeyJustPressed(ebiten.KeyArrowLeft) || inpututil.IsKeyJustPressed(ebiten.KeyA) {
		g.playing = false
		if g.previewMode == previewRaw { g.selectFrame(g.frameIndex - 1) } else { g.adjustOriginalFrame(-1) }
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyArrowRight) || inpututil.IsKeyJustPressed(ebiten.KeyD) {
		g.playing = false
		if g.previewMode == previewRaw { g.selectFrame(g.frameIndex + 1) } else { g.adjustOriginalFrame(1) }
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyHome) {
		if g.previewMode == previewRaw { g.resetPlayback() } else { g.previewFrame = 0; g.previewElapsed = 0; g.renderOriginalPreview() }
	}
	if inpututil.IsKeyJustPressed(ebiten.KeySpace) { g.playing = !g.playing }
	if inpututil.IsKeyJustPressed(ebiten.KeyM) { g.toggleMode() }
	if inpututil.IsKeyJustPressed(ebiten.KeyR) { g.reloadLibraries() }
	if inpututil.IsKeyJustPressed(ebiten.KeyEqual) || inpututil.IsKeyJustPressed(ebiten.KeyKPAdd) { g.adjustSpeed(0.25) }
	if inpututil.IsKeyJustPressed(ebiten.KeyMinus) || inpututil.IsKeyJustPressed(ebiten.KeyKPSubtract) { g.adjustSpeed(-0.25) }
	if inpututil.IsMouseButtonJustPressed(ebiten.MouseButtonLeft) {
		x, y := ebiten.CursorPosition()
		g.handleControlPress(x, y)
	}
	for _, id := range inpututil.AppendJustPressedTouchIDs(nil) {
		x, y := ebiten.TouchPosition(id)
		g.handleControlPress(x, y)
	}
	if len(g.libraries) == 0 || g.library == nil { return nil }
	if g.previewMode != previewRaw {
		if g.playing { g.advanceOriginalPreview(delta) }
		return nil
	}
	if g.playing && g.multiPlayer != nil {
		scaled := time.Duration(float64(delta) * g.speed)
		if err := g.multiPlayer.Advance(scaled); err != nil {
			g.status = "Playback error: " + err.Error()
			g.playing = false
		} else {
			g.syncTrackFrames()
			g.renderLayers()
		}
		if g.mode == animation.Once && g.multiPlayer.Finished() { g.playing = false }
	}
	return nil
}

func (g *Game) loadFirstLibrary() {
	// Android users may keep the same resource set under either the historical
	// /mir/Data folder or the newer lowercase /mir2/data layout.
	dirs := []string{
		"/storage/emulated/0/mir2",
		androidDataDir,
		"/storage/emulated/0/mir2/data",
		"/storage/emulated/0/Mir/Data",
		"/storage/emulated/0/Mir2/Data",
		"/storage/emulated/0/Mir2/data",
		"/storage/emulated/0/mir2/Data",
		"/storage/emulated/0/Mir2",
		"/sdcard/mir/Data",
		desktopAssetDir,
	}
	var scanNotes []string
	byPath := make(map[string]wil.LibraryEntry)
	for _, dir := range dirs {
		found, diagnostics, err := wil.ScanTree(dir)
		if err != nil {
			scanNotes = append(scanNotes, fmt.Sprintf("%s: %v", dir, err))
			continue
		}
		scanNotes = append(scanNotes, diagnostics...)
		for _, entry := range found {
			key := strings.ToLower(filepath.Clean(entry.WILPath))
			byPath[key] = entry
		}
	}
	g.libraries = g.libraries[:0]
	for _, entry := range byPath { g.libraries = append(g.libraries, entry) }
	sort.Slice(g.libraries, func(i, j int) bool {
		return strings.ToLower(g.libraries[i].WILPath) < strings.ToLower(g.libraries[j].WILPath)
	})
	if len(g.libraries) > 0 {
		preferred := 0
		for i, entry := range g.libraries {
			if strings.EqualFold(strings.TrimSuffix(filepath.Base(entry.WILPath), filepath.Ext(entry.WILPath)), "Hum") {
				preferred = i
				break
			}
		}
		selected, firstFrame, visible := g.findFirstRenderableFrame(preferred)
		g.library = g.libraries[selected].Library
		g.source = g.libraries[selected].WILPath
		g.frameCount = g.libraryImageCount(selected)
		g.layerFrames = []int{firstFrame}
		g.layerLibraries = []int{selected}
		g.layerStarts = []int{0}
		g.layerEnds = []int{g.frameCount - 1}
		g.rebuildMultiTrack()
		g.selectFrame(firstFrame)
		if warning := firstWILIDiagnostic(scanNotes); warning != "" {
			// Keep unsupported WILI visible even when other standard libraries
			// loaded successfully; otherwise the scanner silently hides the reason
			// Hum.wil was skipped.
			g.status = warning
		} else if !visible {
			g.status = fmt.Sprintf("Libraries found, but no visible decoded pixels in the first %d frames of each library", 256)
		} else if len(scanNotes) > 0 {
			g.status = fmt.Sprintf("Loaded %d libraries across resource roots (%d scan notes)", len(g.libraries), len(scanNotes))
		} else {
			g.status = fmt.Sprintf("Loaded %d libraries across resource roots", len(g.libraries))
		}
		return
	}
	if len(scanNotes) > 0 {
		g.status = "No valid WIL/WIX library. " + strings.Join(scanNotes, " | ")
	} else {
		g.status = "No WIL/WIX pair found. Expected paired .wil + .wix files under /storage/emulated/0/mir2 or /storage/emulated/0/mir/Data."
	}
}

// firstWILIDiagnostic promotes the WILI-specific scanner warning to the
// visible status line, even if other standard WIL/WIX libraries were loaded.
func firstWILIDiagnostic(notes []string) string {
	for _, note := range notes {
		if !strings.Contains(note, "detected signature WILI") {
			continue
		}
		path := strings.SplitN(note, ": invalid WIL/WIX pair:", 2)[0]
		name := filepath.Base(path)
		if name == "." || name == string(filepath.Separator) || name == "" {
			name = "unknown WIL"
		}
		return fmt.Sprintf("WILI signature in %s; separate WILI parser required", name)
	}
	return ""
}

func (g *Game) reloadLibraries() {
	g.loaded = true
	g.libraries = nil
	g.library = nil
	g.source = ""
	g.sprite = nil
	g.spriteOffsetX, g.spriteOffsetY = 0, 0
	g.frameInfo = ""
	g.previewMode = previewRaw
	g.frameCount = 0
	g.frameIndex = 0
	g.layerFrames = []int{0}
	g.layerLibraries = []int{0}
	g.layerStarts = []int{0}
	g.layerEnds = []int{0}
	g.multiPlayer = nil
	g.playing = false
	g.status = "Rescanning WIL/WIX folders..."
	g.loadFirstLibrary()
}

// findFirstRenderableFrame avoids selecting an empty/invalid frame zero.
 // It prefers Hum when available, then probes every other standard WIL library.
 // The bounded probe keeps startup responsive on large resource packs.
func (g *Game) findFirstRenderableFrame(preferred int) (libraryIndex, frameIndex int, visible bool) {
	if len(g.libraries) == 0 { return 0, 0, false }
	order := make([]int, 0, len(g.libraries))
	if preferred >= 0 && preferred < len(g.libraries) { order = append(order, preferred) }
	for i := range g.libraries { if i != preferred { order = append(order, i) } }
	firstDecodedLibrary, firstDecodedFrame := -1, -1
	for _, library := range order {
		count := g.libraryImageCount(library)
		if count > 256 { count = 256 }
		for frameIndex := 0; frameIndex < count; frameIndex++ {
			frame, err := g.libraries[library].Library.Frame(frameIndex, 0)
			if err != nil { continue }
			rgba, err := render.ToRGBA(frame, g.libraries[library].Library.Palette, false)
			if err != nil { continue }
			if firstDecodedLibrary < 0 {
				firstDecodedLibrary, firstDecodedFrame = library, frameIndex
			}
			for alpha := 3; alpha < len(rgba.Pix); alpha += 4 {
				if rgba.Pix[alpha] != 0 { return library, frameIndex, true }
			}
		}
	}
	if firstDecodedLibrary >= 0 { return firstDecodedLibrary, firstDecodedFrame, false }
	return preferred, 0, false
}

func (g *Game) libraryImageCount(index int) int {
	if index < 0 || index >= len(g.libraries) || g.libraries[index].Library == nil {
		return 0
	}
	lib := g.libraries[index].Library
	count := int(lib.Header.ImageCount)
	if len(lib.Index.Offsets) < count {
		count = len(lib.Index.Offsets)
	}
	return count
}

func (g *Game) rebuildMultiTrack() {
	if len(g.layerLibraries) == 0 {
		g.multiPlayer = nil
		return
	}
	specs := make([]animation.TrackSpec, 0, len(g.layerLibraries))
	for _, libraryIndex := range g.layerLibraries {
		count := g.libraryImageCount(libraryIndex)
		if count <= 0 {
			g.multiPlayer = nil
			g.status = fmt.Sprintf("Selected layer library %d has no indexed frames", libraryIndex)
			return
		}
		start, end := 0, count-1
		if len(g.layerStarts) > len(specs) { start = g.layerStarts[len(specs)] }
		if len(g.layerEnds) > len(specs) { end = g.layerEnds[len(specs)] }
		if start < 0 { start = 0 }
		if start >= count { start = count-1 }
		if end < start { end = start }
		if end >= count { end = count-1 }
		if len(g.layerStarts) > len(specs) { g.layerStarts[len(specs)] = start }
		if len(g.layerEnds) > len(specs) { g.layerEnds[len(specs)] = end }
		frames := make([]animation.Frame, end-start+1)
		for i := range frames {
			frames[i] = animation.Frame{SpriteIndex: start+i, Duration: defaultFrameDuration}
		}
		clip, err := animation.NewClip(frames)
		if err != nil {
			g.multiPlayer = nil
			g.status = "Cannot create layer timeline: " + err.Error()
			return
		}
		speed := 1.0
		if len(g.layerSpeeds) > len(specs) { speed = g.layerSpeeds[len(specs)] }
		specs = append(specs, animation.TrackSpec{Clip: clip, Mode: g.mode, Speed: speed})
	}
	player, err := animation.NewMultiTrackPlayer(specs)
	if err != nil {
		g.multiPlayer = nil
		g.status = "Cannot start multi-track playback: " + err.Error()
		return
	}
	g.multiPlayer = player
	g.syncTrackFrames()
}

func (g *Game) syncTrackFrames() {
	if g.multiPlayer == nil {
		return
	}
	frames := g.multiPlayer.Current()
	if len(g.layerFrames) != len(frames) {
		g.layerFrames = make([]int, len(frames))
	}
	for i, frame := range frames {
		g.layerFrames[i] = frame.SpriteIndex
	}
	if len(g.layerFrames) > 0 {
		g.frameIndex = g.layerFrames[0]
	}
}

func (g *Game) selectFrame(index int) {
	start, end := 0, g.frameCount-1
	if len(g.layerStarts) > 0 { start = g.layerStarts[0] }
	if len(g.layerEnds) > 0 { end = g.layerEnds[0] }
	if index < start { index = start }
	if index > end { index = end }
	g.renderFrame(index)
}

func (g *Game) renderFrame(index int) {
	if g.library == nil || g.frameCount == 0 { return }
	start, end := 0, g.frameCount-1
	if len(g.layerStarts) > 0 { start = g.layerStarts[0] }
	if len(g.layerEnds) > 0 { end = g.layerEnds[0] }
	if index < start { index = start }
	if index > end { index = end }
	if g.multiPlayer != nil {
		if err := g.multiPlayer.SeekSprite(0, index); err != nil {
			g.status = "Cannot seek base layer: " + err.Error()
			return
		}
		g.syncTrackFrames()
	} else if len(g.layerFrames) > 0 {
		g.layerFrames[0] = index
	}
	g.frameIndex = index
	g.renderLayers()
}

func (g *Game) renderLayers() {
	if len(g.layerFrames) == 0 { return }
	layers := make([]render.Layer, 0, len(g.layerFrames))
	var activeFrameData wil.Frame
	for i, frameIndex := range g.layerFrames {
		libraryIndex := 0
		if i < len(g.layerLibraries) { libraryIndex = g.layerLibraries[i] }
		if libraryIndex < 0 || libraryIndex >= len(g.libraries) {
			g.status = fmt.Sprintf("Layer %d has invalid library selection %d", i, libraryIndex)
			return
		}
		lib := g.libraries[libraryIndex].Library
		frameCount := g.libraryImageCount(libraryIndex)
		if frameIndex < 0 || frameIndex >= frameCount {
			g.status = fmt.Sprintf("Layer %d frame %d outside library %s", i, frameIndex, g.libraries[libraryIndex].Name)
			return
		}
		frame, err := lib.Frame(frameIndex, 0)
		if err != nil { g.status = fmt.Sprintf("Layer %d (%s) frame %d decode failed: %v", i, g.libraries[libraryIndex].Name, frameIndex, err); return }
		rgba, err := render.ToRGBA(frame, lib.Palette, false)
		if err != nil { g.status = fmt.Sprintf("Layer %d frame %d render failed: %v", i, frameIndex, err); return }
		if i == g.activeLayer { activeFrameData = frame }
		layers = append(layers, render.Layer{Image: rgba, OffsetX: frame.OffsetX, OffsetY: frame.OffsetY})
	}
	composed, origin, err := render.Compose(layers)
	if err != nil { g.status = "Layer composition failed: " + err.Error(); return }
	g.sprite = ebiten.NewImageFromImage(composed)
	g.spriteOffsetX, g.spriteOffsetY = origin.X, origin.Y
	activeLibrary := 0
	if g.activeLayer >= 0 && g.activeLayer < len(g.layerLibraries) { activeLibrary = g.layerLibraries[g.activeLayer] }
	activeName := "unknown"
	activeCount := 0
	if activeLibrary >= 0 && activeLibrary < len(g.libraries) {
		activeName = g.libraries[activeLibrary].Name
		activeCount = g.libraryImageCount(activeLibrary)
	}
	activeFrame := 0
	if g.activeLayer >= 0 && g.activeLayer < len(g.layerFrames) { activeFrame = g.layerFrames[g.activeLayer] }
	activeSpeed := 1.0
	if g.activeLayer >= 0 && g.activeLayer < len(g.layerSpeeds) { activeSpeed = g.layerSpeeds[g.activeLayer] }
	rangeStart, rangeEnd := 0, activeCount-1
	if g.activeLayer >= 0 && g.activeLayer < len(g.layerStarts) { rangeStart = g.layerStarts[g.activeLayer] }
	if g.activeLayer >= 0 && g.activeLayer < len(g.layerEnds) { rangeEnd = g.layerEnds[g.activeLayer] }
	g.frameInfo = fmt.Sprintf("LIB %d/%d %s | LAYER %d/%d | FRAME %d/%d | RANGE %d-%d | SPEED %.2fx | %dx%d | origin (%d,%d)", activeLibrary+1, len(g.libraries), activeName, g.activeLayer+1, len(g.layerFrames), activeFrame, activeCount-1, rangeStart, rangeEnd, activeSpeed, activeFrameData.Width, activeFrameData.Height, origin.X, origin.Y)
	g.status = fmt.Sprintf("%d libraries loaded | multi-track composite", len(g.libraries))
}

func (g *Game) handleLayerControlPress(x int) {
	switch {
	case x >= 12 && x < 12+controlW: // Add an overlay using the active layer's library.
		if len(g.layerFrames) < 8 {
			sourceLibrary := 0
			if g.activeLayer >= 0 && g.activeLayer < len(g.layerLibraries) { sourceLibrary = g.layerLibraries[g.activeLayer] }
			g.layerFrames = append(g.layerFrames, 0)
			g.layerLibraries = append(g.layerLibraries, sourceLibrary)
			g.layerSpeeds = append(g.layerSpeeds, 1)
			g.layerStarts = append(g.layerStarts, 0)
			g.layerEnds = append(g.layerEnds, g.libraryImageCount(sourceLibrary)-1)
			g.activeLayer = len(g.layerFrames)-1
			g.rebuildMultiTrack()
			g.renderLayers()
		}
	case x >= 70 && x < 70+controlW: // Remove the selected overlay layer.
		if g.activeLayer == 0 {
			g.status = "The base playback layer cannot be removed"
		} else if g.activeLayer < len(g.layerFrames) {
			g.layerFrames = append(g.layerFrames[:g.activeLayer], g.layerFrames[g.activeLayer+1:]...)
			g.layerLibraries = append(g.layerLibraries[:g.activeLayer], g.layerLibraries[g.activeLayer+1:]...)
			g.layerSpeeds = append(g.layerSpeeds[:g.activeLayer], g.layerSpeeds[g.activeLayer+1:]...)
			g.layerStarts = append(g.layerStarts[:g.activeLayer], g.layerStarts[g.activeLayer+1:]...)
			g.layerEnds = append(g.layerEnds[:g.activeLayer], g.layerEnds[g.activeLayer+1:]...)
			if g.activeLayer >= len(g.layerFrames) { g.activeLayer = len(g.layerFrames)-1 }
			g.rebuildMultiTrack()
			g.renderLayers()
		}
	case x >= 128 && x < 128+controlW: g.adjustLayerFrame(-1)
	case x >= 186 && x < 186+controlW: g.adjustLayerFrame(1)
	case x >= 244 && x < 244+controlW:
		if g.activeLayer > 0 { g.activeLayer--; g.renderLayers() }
	case x >= 302 && x < 302+controlW:
		if g.activeLayer+1 < len(g.layerFrames) { g.activeLayer++; g.renderLayers() }
	}
}

func (g *Game) adjustLayerFrame(delta int) {
	if g.activeLayer < 0 || g.activeLayer >= len(g.layerFrames) { return }
	g.playing = false
	index := g.layerFrames[g.activeLayer] + delta
	layerCount := g.frameCount
	if g.activeLayer < len(g.layerLibraries) {
		layerCount = g.libraryImageCount(g.layerLibraries[g.activeLayer])
	}
	start, end := 0, layerCount-1
	if g.activeLayer < len(g.layerStarts) { start = g.layerStarts[g.activeLayer] }
	if g.activeLayer < len(g.layerEnds) { end = g.layerEnds[g.activeLayer] }
	if index < start { index = start }
	if index > end { index = end }
	if g.activeLayer == 0 { g.selectFrame(index); return }
	g.layerFrames[g.activeLayer] = index
	if g.multiPlayer != nil {
		if err := g.multiPlayer.SeekSprite(g.activeLayer, index); err != nil {
			g.status = "Cannot seek selected layer: " + err.Error()
			return
		}
	}
	g.renderLayers()
}

func (g *Game) resetPlayback() {
	g.playing = false
	if g.multiPlayer != nil { g.multiPlayer.Reset(); g.syncTrackFrames() }
	start := 0
	if len(g.layerStarts) > 0 { start = g.layerStarts[0] }
	g.selectFrame(start)
}

func (g *Game) toggleMode() {
	if g.mode == animation.Loop { g.mode = animation.Once } else { g.mode = animation.Loop }
	g.playing = false
	if g.previewMode != previewRaw { g.previewFrame = 0; g.previewElapsed = 0; g.renderOriginalPreview(); return }
	g.rebuildMultiTrack()
	start := 0
	if len(g.layerStarts) > 0 { start = g.layerStarts[0] }
	g.selectFrame(start)
}

func (g *Game) adjustSpeed(delta float64) {
	g.speed += delta
	if g.speed < 0.25 { g.speed = 0.25 }
	if g.speed > 4 { g.speed = 4 }
}

func (g *Game) adjustLayerRange(delta int) {
	if g.activeLayer < 0 || g.activeLayer >= len(g.layerStarts) || g.activeLayer >= len(g.layerEnds) { return }
	count := g.libraryImageCount(g.layerLibraries[g.activeLayer])
	if count <= 0 { return }
	if delta < 0 {
		if g.layerStarts[g.activeLayer] < g.layerEnds[g.activeLayer] { g.layerStarts[g.activeLayer]++ }
	} else if g.layerEnds[g.activeLayer] > g.layerStarts[g.activeLayer] {
		g.layerEnds[g.activeLayer]--
	}
	g.playing = false
	current := g.layerFrames[g.activeLayer]
	g.rebuildMultiTrack()
	if current < g.layerStarts[g.activeLayer] { current = g.layerStarts[g.activeLayer] }
	if current > g.layerEnds[g.activeLayer] { current = g.layerEnds[g.activeLayer] }
	if g.multiPlayer != nil { _ = g.multiPlayer.SeekSprite(g.activeLayer, current) }
	g.syncTrackFrames()
	g.renderLayers()
}

func (g *Game) adjustLayerSpeed(delta float64) {
	if g.activeLayer < 0 || g.activeLayer >= len(g.layerSpeeds) {
		return
	}
	speed := g.layerSpeeds[g.activeLayer] + delta
	if speed < 0.25 { speed = 0.25 }
	if speed > 4 { speed = 4 }
	g.layerSpeeds[g.activeLayer] = speed
	if g.multiPlayer != nil {
		if err := g.multiPlayer.SetSpeed(g.activeLayer, speed); err != nil {
			g.status = "Cannot change selected layer speed: " + err.Error()
			return
		}
	}
	g.status = fmt.Sprintf("Layer %d speed %.2fx", g.activeLayer+1, speed)
}

func (g *Game) handleLibraryControlPress(x int) {
	if g.activeLayer < 0 || g.activeLayer >= len(g.layerLibraries) || len(g.libraries) == 0 {
		return
	}
	current := g.layerLibraries[g.activeLayer]
	switch {
	case x >= 12 && x < 12+controlW:
		current--
	case x >= 70 && x < 70+controlW:
		current++
	case x >= 128 && x < 128+controlW:
		g.adjustLayerSpeed(-0.25)
		return
	case x >= 186 && x < 186+controlW:
		g.adjustLayerSpeed(0.25)
		return
	case x >= 244 && x < 244+controlW:
		g.adjustLayerRange(-1)
		return
	case x >= 302 && x < 302+controlW:
		g.adjustLayerRange(1)
		return
	default:
		return
	}
	if current < 0 { current = len(g.libraries)-1 }
	if current >= len(g.libraries) { current = 0 }
	g.layerLibraries[g.activeLayer] = current
	g.layerFrames[g.activeLayer] = 0
	if g.activeLayer < len(g.layerStarts) { g.layerStarts[g.activeLayer] = 0 }
	if g.activeLayer < len(g.layerEnds) { g.layerEnds[g.activeLayer] = g.libraryImageCount(current)-1 }
	if g.activeLayer == 0 {
		g.library = g.libraries[current].Library
		g.source = g.libraries[current].WILPath
		g.frameCount = g.libraryImageCount(current)
	}
	g.rebuildMultiTrack()
	g.renderLayers()
}

func (g *Game) handleControlPress(x, y int) {
	if y >= 12 && y < 50 && x >= 12 && x < 112 {
		g.reloadLibraries()
		return
	}
	if y >= 212 && y < 246 { g.handleOriginalTopControl(x); return }
	if y >= 252 && y < 286 { g.handleOriginalBottomControl(x); return }
	if y >= libraryControlY && y < libraryControlY+controlH {
		g.handleLibraryControlPress(x)
		return
	}
	if y >= layerControlY && y < layerControlY+controlH {
		g.handleLayerControlPress(x)
		return
	}
	if y < controlY || y >= controlY+controlH { return }
	switch {
	case x >= 12 && x < 12+controlW:
		g.playing = false
		if g.previewMode == previewRaw { g.selectFrame(g.frameIndex-1) } else { g.adjustOriginalFrame(-1) }
	case x >= 70 && x < 70+controlW:
		g.playing = false
		if g.previewMode == previewRaw { g.selectFrame(g.frameIndex+1) } else { g.adjustOriginalFrame(1) }
	case x >= 128 && x < 128+controlW:
		if g.previewMode == previewRaw { g.resetPlayback() } else { g.previewFrame=0; g.previewElapsed=0; g.renderOriginalPreview() }
	case x >= 186 && x < 186+controlW: g.playing = !g.playing
	case x >= 244 && x < 244+controlW: g.toggleMode()
	case x >= 302 && x < 302+controlW:
		if g.speed >= 4 { g.speed = 0.25 } else { g.adjustSpeed(0.25) }
	}
}

func (g *Game) Draw(screen *ebiten.Image) {
	screen.Fill(color.RGBA{R:24, G:27, B:31, A:255})
	width := screen.Bounds().Dx()
	ebitenutil.DebugPrintAt(screen, "wiltester", 12, 20)
	ebitenutil.DebugPrintAt(screen, "WIX / WIL sprite preview", 12, 44)
	for i, line := range wrapStatus(g.status, maxInt(24, (width-24)/6)) {
		if i >= 3 { break }
		ebitenutil.DebugPrintAt(screen, line, 12, 76+i*14)
	}
	if g.source != "" { ebitenutil.DebugPrintAt(screen, filepath.Base(g.source), 12, 98) }
	labels := []string{"PREV","NEXT","RESET",playLabel(g.playing),modeLabel(g.mode),fmt.Sprintf("%.2fx",g.speed)}
	for i, label := range labels { drawControl(screen, 12+i*58, controlY, label) }
	layerLabels := []string{"ADD","DEL","IDX-","IDX+","LYR-","LYR+"}
	for i, label := range layerLabels { drawControl(screen, 12+i*58, layerControlY, label) }
	libraryLabels := []string{"LIB-","LIB+","SPD-","SPD+","RNG-","RNG+"}
	for i, label := range libraryLabels { if label != "" { drawControl(screen, 12+i*58, libraryControlY, label) } }
	topLabels := []string{"RAW","HUM","MON","ACT-","ACT+","DIR+"}
	for i, label := range topLabels { drawControl(screen, 12+i*58, 212, label) }
	bottomLabels := []string{"SEL-","SEL+","VAR-","VAR+","FR-","FR+"}
	if g.previewMode == previewHuman { bottomLabels[0] = "SEL:"+[]string{"SEX","DRESS","HAIR","WEAP","EFF"}[g.humanSelector] }
	if g.previewMode == previewMonster { bottomLabels[0] = "SEL:"+[]string{"RACE","APPR"}[g.monsterSelector] }
	for i, label := range bottomLabels { drawControl(screen, 12+i*58, 252, label) }
	if g.frameInfo != "" { ebitenutil.DebugPrintAt(screen, g.frameInfo, 12, 294) }
	if g.sprite != nil {
		bounds := g.sprite.Bounds()
		// Compose() has already rebased the image to a zero-based canvas.
		// spriteOffset is source-origin metadata, not a second draw translation.
		drawX, drawY, scale := spritePlacement(width, screen.Bounds().Dy(), bounds.Dx(), bounds.Dy())
		op := &ebiten.DrawImageOptions{}
		op.GeoM.Scale(scale, scale)
		op.GeoM.Translate(drawX, drawY)
		screen.DrawImage(g.sprite, op)
	} else {
        ebitenutil.DebugPrintAt(screen, "NO COMPOSITE FRAME", 12, 322)
        detail := g.status
        if detail == "" { detail = "No decoded frame. Check WIL/WIX pair and original layer libraries." }
        for i, line := range wrapStatus(detail, maxInt(20, (width-24)/6)) {
            if i >= 7 { break }
            ebitenutil.DebugPrintAt(screen, line, 12, 344+i*14)
        }
    }
	ebitenutil.DebugPrintAt(screen, "H human | G monster | C raw | Q/E action | Z/X direction | R rescan", 12, 12)
	drawControl(screen, 12, 12, "SCAN")
	_ = width
}

func wrapStatus(value string, maxChars int) []string {
	if maxChars < 12 { maxChars = 12 }
	var lines []string
	for _, part := range strings.Split(value, " | ") {
		for len(part) > maxChars {
			cut := maxChars
			if index := strings.LastIndex(part[:maxChars], " "); index > 0 { cut = index }
			lines = append(lines, part[:cut])
			part = strings.TrimSpace(part[cut:])
		}
		if part != "" { lines = append(lines, part) }
	}
	return lines
}

func maxInt(a, b int) int { if a > b { return a }; return b }

func playLabel(playing bool) string { if playing { return "PAUSE" }; return "PLAY" }
func modeLabel(mode animation.PlaybackMode) string { if mode == animation.Once { return "ONCE" }; return "LOOP" }

func drawControl(screen *ebiten.Image, x, y int, label string) {
	ebitenutil.DrawRect(screen, float64(x), float64(y), controlW, controlH, color.RGBA{R:65,G:72,B:82,A:255})
	ebitenutil.DebugPrintAt(screen, label, x+5, y+11)
}

func spritePlacement(viewWidth, viewHeight, spriteWidth, spriteHeight int) (float64, float64, float64) {
	areaTop := 314.0
	areaBottom := float64(viewHeight - 12)
	areaHeight := areaBottom - areaTop
	if areaHeight < 1 { areaHeight = 1 }
	scale := 1.0
	if spriteWidth > 0 && spriteHeight > 0 {
		maxWidth := float64(viewWidth - 24)
		if maxWidth < 1 { maxWidth = 1 }
		scale = minFloat(maxWidth/float64(spriteWidth), areaHeight/float64(spriteHeight))
		if scale > 1 { scale = 1 }
	}
	drawWidth := float64(spriteWidth) * scale
	drawHeight := float64(spriteHeight) * scale
	drawX := (float64(viewWidth) - drawWidth) / 2
	drawY := areaTop + (areaHeight-drawHeight)/2
	return drawX, drawY, scale
}

func minFloat(a,b float64) float64 { if a < b { return a }; return b }

func (g *Game) Layout(outsideWidth, outsideHeight int) (int,int) {
	if outsideWidth < 1 { outsideWidth = 1 }
	if outsideHeight < 1 { outsideHeight = 1 }
	return outsideWidth, outsideHeight
}
