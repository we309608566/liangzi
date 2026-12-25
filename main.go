package main

import (
	"log"

	"github.com/hajimehoshi/ebiten/v2"
	"github.com/we309608566/liangzi/internal/app"
)

func main() {
	ebiten.SetWindowTitle("wiltester")
	ebiten.SetWindowSize(1100, 720)
	ebiten.SetWindowResizingMode(ebiten.WindowResizingModeEnabled)

	game := app.New()
	if err := ebiten.RunGame(game); err != nil {
		log.Fatal(err)
	}
}
