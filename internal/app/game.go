package app

import (
	"fmt"
	"image/color"

	"github.com/hajimehoshi/ebiten/v2"
	"github.com/hajimehoshi/ebiten/v2/ebitenutil"
)

type Game struct {
	tick uint64
}

func New() *Game {
	return &Game{}
}

func (g *Game) Update() error {
	g.tick++
	return nil
}

func (g *Game) Draw(screen *ebiten.Image) {
	screen.Fill(color.RGBA{R: 24, G: 27, B: 31, A: 255})
	ebitenutil.DebugPrintAt(screen, "wiltester", 24, 24)
	ebitenutil.DebugPrintAt(screen, "WIX / WIL / PAL asset laboratory", 24, 52)
	ebitenutil.DebugPrintAt(screen, "Project shell is active. Asset parsers are added only after format verification.", 24, 92)
	ebitenutil.DebugPrintAt(screen, fmt.Sprintf("Update: %d", g.tick), 24, 124)
}

func (g *Game) Layout(outsideWidth, outsideHeight int) (int, int) {
	if outsideWidth < 1 {
		outsideWidth = 1
	}
	if outsideHeight < 1 {
		outsideHeight = 1
	}
	return outsideWidth, outsideHeight
}
