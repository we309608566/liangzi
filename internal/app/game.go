package app

import (
	"fmt"
	"image/color"
	"os"
	"path/filepath"
	"strings"

	"github.com/hajimehoshi/ebiten/v2"
	"github.com/hajimehoshi/ebiten/v2/ebitenutil"
	"github.com/we309608566/liangzi/internal/render"
	"github.com/we309608566/liangzi/internal/wil"
)

const (
	androidDataDir = "/storage/emulated/0/mir/Data"
	desktopAssetDir = "./assets"
)

type Game struct {
	tick uint64
	loaded bool
	status string
	source string
	sprite *ebiten.Image
	frameInfo string
}

func New() *Game {
	return &Game{status:"Searching for a WIL/WIX pair..."}
}

func (g *Game) Update() error {
	g.tick++
	if !g.loaded {
		g.loaded = true
		g.loadFirstSprite()
	}
	return nil
}

func (g *Game) loadFirstSprite() {
	dirs := []string{desktopAssetDir, androidDataDir}
	if _, err := os.Stat(androidDataDir); err == nil {
		dirs = []string{androidDataDir, desktopAssetDir}
	}
	for _, dir := range dirs {
		entries, err := os.ReadDir(dir)
		if err != nil { continue }
		for _, entry := range entries {
			if entry.IsDir() || !strings.EqualFold(filepath.Ext(entry.Name()), ".wil") { continue }
			wilPath := filepath.Join(dir, entry.Name())
			wixPath := filepath.Join(dir, strings.TrimSuffix(entry.Name(), filepath.Ext(entry.Name()))+".wix")
			wilBytes, err := os.ReadFile(wilPath)
			if err != nil { g.status = "Cannot read "+wilPath+": "+err.Error(); continue }
			wixBytes, err := os.ReadFile(wixPath)
			if err != nil { g.status = "Missing companion WIX: "+wixPath; continue }
			library, err := wil.Open(wilBytes, wixBytes)
			if err != nil { g.status = "Cannot open "+entry.Name()+": "+err.Error(); continue }
			if library.Header.ImageCount == 0 { g.status = entry.Name()+" contains no images"; continue }
			frame, err := library.Frame(0, 0)
			if err != nil { g.status = "Cannot decode first frame: "+err.Error(); continue }
			rgba, err := render.ToRGBA(frame, library.Palette, false)
			if err != nil { g.status = "Cannot render first frame: "+err.Error(); continue }
			g.sprite = ebiten.NewImageFromImage(rgba)
			g.source = wilPath
			g.frameInfo = fmt.Sprintf("Frame 0  %dx%d  offset (%d,%d)", frame.Width, frame.Height, frame.OffsetX, frame.OffsetY)
			g.status = "Loaded first indexed sprite"
			return
		}
	}
	if g.status == "Searching for a WIL/WIX pair..." {
		g.status = "No WIL/WIX pair found. Put paired files in ./assets/ or /storage/emulated/0/mir/Data/."
	}
}

func (g *Game) Draw(screen *ebiten.Image) {
	screen.Fill(color.RGBA{R:24, G:27, B:31, A:255})
	ebitenutil.DebugPrintAt(screen, "wiltester", 24, 20)
	ebitenutil.DebugPrintAt(screen, "WIX / WIL indexed sprite preview", 24, 44)
	ebitenutil.DebugPrintAt(screen, g.status, 24, 76)
	if g.source != "" {
		ebitenutil.DebugPrintAt(screen, filepath.Base(g.source), 24, 100)
		ebitenutil.DebugPrintAt(screen, g.frameInfo, 24, 120)
	}
	if g.sprite != nil {
		bounds := g.sprite.Bounds()
		scaleX := 1.0
		scaleY := 1.0
		if bounds.Dx() > 0 && bounds.Dy() > 0 {
			scaleX = minFloat(420.0/float64(bounds.Dx()), 1.0)
			scaleY = minFloat(320.0/float64(bounds.Dy()), 1.0)
		}
		scale := minFloat(scaleX, scaleY)
		op := &ebiten.DrawImageOptions{}
		op.GeoM.Scale(scale, scale)
		op.GeoM.Translate(24, 160)
		screen.DrawImage(g.sprite, op)
	} else {
		ebitenutil.DebugPrintAt(screen, "Waiting for valid indexed sprite data...", 24, 160)
	}
	ebitenutil.DebugPrintAt(screen, fmt.Sprintf("Update: %d", g.tick), 24, 12)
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
