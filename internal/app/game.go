package app

import (
	"fmt"
	"image/color"
	"os"
	"path/filepath"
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
	controlY = 122
	controlW = 76
	controlH = 34
	defaultFrameDuration = 100 * time.Millisecond
)

type Game struct {
	tick uint64
	loaded bool
	status string
	source string
	sprite *ebiten.Image
	frameInfo string
	library *wil.Library
	frameIndex int
	frameCount int
	clip *animation.Clip
	player *animation.Player
	playing bool
	mode animation.PlaybackMode
	speed float64
	lastUpdate time.Time
}

func New() *Game {
	return &Game{status: "Searching for a WIL/WIX pair...", speed: 1, mode: animation.Loop, lastUpdate: time.Now()}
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
	if g.library == nil {
		return nil
	}

	if inpututil.IsKeyJustPressed(ebiten.KeyArrowLeft) || inpututil.IsKeyJustPressed(ebiten.KeyA) {
		g.playing = false
		g.selectFrame(g.frameIndex - 1)
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyArrowRight) || inpututil.IsKeyJustPressed(ebiten.KeyD) {
		g.playing = false
		g.selectFrame(g.frameIndex + 1)
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyHome) {
		g.resetPlayback()
	}
	if inpututil.IsKeyJustPressed(ebiten.KeySpace) {
		g.playing = !g.playing
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyM) {
		g.toggleMode()
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyEqual) || inpututil.IsKeyJustPressed(ebiten.KeyKPAdd) {
		g.adjustSpeed(0.25)
	}
	if inpututil.IsKeyJustPressed(ebiten.KeyMinus) || inpututil.IsKeyJustPressed(ebiten.KeyKPSubtract) {
		g.adjustSpeed(-0.25)
	}
	if inpututil.IsMouseButtonJustPressed(ebiten.MouseButtonLeft) {
		x, y := ebiten.CursorPosition()
		g.handleControlPress(x, y)
	}
	for _, id := range ebiten.TouchIDs() {
		if inpututil.IsTouchJustPressed(id) {
			x, y := ebiten.TouchPosition(id)
			g.handleControlPress(x, y)
		}
	}
	if g.playing && g.player != nil {
		scaled := time.Duration(float64(delta) * g.speed)
		if err := g.player.Advance(scaled); err != nil {
			g.status = "Playback error: " + err.Error()
			g.playing = false
		} else if frame, ok := g.player.Current(); ok && frame.SpriteIndex != g.frameIndex {
			g.selectFrame(frame.SpriteIndex)
		}
		if g.mode == animation.Once && g.player.Finished() {
			g.playing = false
		}
	}
	return nil
}

func (g *Game) loadFirstLibrary() {
	dirs := []string{desktopAssetDir, androidDataDir}
	if _, err := os.Stat(androidDataDir); err == nil {
		dirs = []string{androidDataDir, desktopAssetDir}
	}
	for _, dir := range dirs {
		entries, err := os.ReadDir(dir)
		if err != nil {
			continue
		}
		for _, entry := range entries {
			if entry.IsDir() || !strings.EqualFold(filepath.Ext(entry.Name()), ".wil") {
				continue
			}
			wilPath := filepath.Join(dir, entry.Name())
			wixPath := filepath.Join(dir, strings.TrimSuffix(entry.Name(), filepath.Ext(entry.Name()))+".wix")
			wilBytes, err := os.ReadFile(wilPath)
			if err != nil {
				g.status = "Cannot read " + wilPath + ": " + err.Error()
				continue
			}
			wixBytes, err := os.ReadFile(wixPath)
			if err != nil {
				g.status = "Missing companion WIX: " + wixPath
				continue
			}
			library, err := wil.Open(wilBytes, wixBytes)
			if err != nil {
				g.status = "Cannot open " + entry.Name() + ": " + err.Error()
				continue
			}
			count := int(library.Header.ImageCount)
			if len(library.Index.Offsets) < count {
				count = len(library.Index.Offsets)
			}
			if count == 0 {
				g.status = entry.Name() + " contains no indexed images"
				continue
			}
			g.library = library
			g.frameCount = count
			g.source = wilPath
			g.buildClip()
			g.selectFrame(0)
			return
		}
	}
	if g.status == "Searching for a WIL/WIX pair..." {
		g.status = "No WIL/WIX pair found. Put paired files in ./assets/ or /storage/emulated/0/mir/Data/."
	}
}

func (g *Game) buildClip() {
	frames := make([]animation.Frame, g.frameCount)
	for i := range frames {
		frames[i] = animation.Frame{SpriteIndex: i, Duration: defaultFrameDuration}
	}
	clip, err := animation.NewClip(frames)
	if err != nil {
		g.status = "Cannot create preview timeline: " + err.Error()
		return
	}
	g.clip = clip
	g.player, err = animation.NewPlayer(clip, g.mode)
	if err != nil {
		g.status = "Cannot start preview timeline: " + err.Error()
	}
}

func (g *Game) selectFrame(index int) {
	if g.library == nil || g.frameCount == 0 {
		return
	}
	if index < 0 {
		index = 0
	}
	if index >= g.frameCount {
		index = g.frameCount - 1
	}
	frame, err := g.library.Frame(index, 0)
	if err != nil {
		g.status = fmt.Sprintf("Frame %d decode failed: %v", index, err)
		return
	}
	rgba, err := render.ToRGBA(frame, g.library.Palette, false)
	if err != nil {
		g.status = fmt.Sprintf("Frame %d render failed: %v", index, err)
		return
	}
	g.sprite = ebiten.NewImageFromImage(rgba)
	g.frameIndex = index
	g.frameInfo = fmt.Sprintf("Frame %d / %d   %dx%d   offset (%d,%d)", index, g.frameCount-1, frame.Width, frame.Height, frame.OffsetX, frame.OffsetY)
	g.status = "Loaded indexed sprite"
}

func (g *Game) resetPlayback() {
	g.playing = false
	if g.player != nil {
		g.player.Reset()
	}
	g.selectFrame(0)
}

func (g *Game) toggleMode() {
	if g.mode == animation.Loop {
		g.mode = animation.Once
	} else {
		g.mode = animation.Loop
	}
	if g.clip != nil {
		g.player, _ = animation.NewPlayer(g.clip, g.mode)
	}
	g.playing = false
	g.selectFrame(0)
}

func (g *Game) adjustSpeed(delta float64) {
	g.speed += delta
	if g.speed < 0.25 {
		g.speed = 0.25
	}
	if g.speed > 4 {
		g.speed = 4
	}
}

func (g *Game) handleControlPress(x, y int) {
	if y < controlY || y >= controlY+controlH {
		return
	}
	switch {
	case x >= 24 && x < 24+controlW:
		g.playing = false
		g.selectFrame(g.frameIndex - 1)
	case x >= 108 && x < 108+controlW:
		g.playing = false
		g.selectFrame(g.frameIndex + 1)
	case x >= 192 && x < 192+controlW:
		g.resetPlayback()
	case x >= 276 && x < 276+controlW:
		g.playing = !g.playing
	case x >= 360 && x < 360+controlW:
		g.toggleMode()
	case x >= 444 && x < 444+controlW:
		if g.speed >= 4 { g.speed = 0.25 } else { g.adjustSpeed(0.25) }
	}
}

func (g *Game) Draw(screen *ebiten.Image) {
	screen.Fill(color.RGBA{R: 24, G: 27, B: 31, A: 255})
	ebitenutil.DebugPrintAt(screen, "wiltester", 24, 20)
	ebitenutil.DebugPrintAt(screen, "WIX / WIL indexed sprite preview", 24, 44)
	ebitenutil.DebugPrintAt(screen, g.status, 24, 76)
	if g.source != "" {
		ebitenutil.DebugPrintAt(screen, filepath.Base(g.source), 24, 98)
	}
	labels := []string{"PREV", "NEXT", "RESET", playLabel(g.playing), modeLabel(g.mode), fmt.Sprintf("%.2fx", g.speed)}
	for i, label := range labels {
		drawControl(screen, 24+i*84, controlY, label)
	}
	if g.frameInfo != "" {
		ebitenutil.DebugPrintAt(screen, g.frameInfo, 24, 170)
	}
	if g.sprite != nil {
		bounds := g.sprite.Bounds()
		scale := 1.0
		if bounds.Dx() > 0 && bounds.Dy() > 0 {
			scale = minFloat(420.0/float64(bounds.Dx()), 320.0/float64(bounds.Dy()))
			if scale > 1 { scale = 1 }
		}
		op := &ebiten.DrawImageOptions{}
		op.GeoM.Scale(scale, scale)
		op.GeoM.Translate(24, 198)
		screen.DrawImage(g.sprite, op)
	} else {
		ebitenutil.DebugPrintAt(screen, "Waiting for valid indexed sprite data...", 24, 198)
	}
	ebitenutil.DebugPrintAt(screen, "Keys: Left/Right browse  Space play  M loop/once  +/- speed  Home reset", 24, 12)
	ebitenutil.DebugPrintAt(screen, fmt.Sprintf("Update: %d", g.tick), 24, 58)
}

func playLabel(playing bool) string {
	if playing { return "PAUSE" }
	return "PLAY"
}

func modeLabel(mode animation.PlaybackMode) string {
	if mode == animation.Once { return "ONCE" }
	return "LOOP"
}

func drawControl(screen *ebiten.Image, x, y int, label string) {
	ebitenutil.DrawRect(screen, float64(x), float64(y), controlW, controlH, color.RGBA{R: 65, G: 72, B: 82, A: 255})
	ebitenutil.DebugPrintAt(screen, label, x+10, y+11)
}

func minFloat(a, b float64) float64 {
	if a < b { return a }
	return b
}

func (g *Game) Layout(outsideWidth, outsideHeight int) (int, int) {
	if outsideWidth < 1 { outsideWidth = 1 }
	if outsideHeight < 1 { outsideHeight = 1 }
	return outsideWidth, outsideHeight
}
