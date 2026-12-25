// Package mobile exposes the wiltester game to Ebitengine's Android binding.
package mobile

import (
	"github.com/hajimehoshi/ebiten/v2/mobile"
	"github.com/we309608566/liangzi/internal/app"
)

func init() {
	mobile.SetGame(app.New())
}

// Dummy is required by gomobile so the package has an exported symbol.
func Dummy() {}
