package app

import "testing"

func TestSpritePlacementDoesNotApplySourceOriginTwice(t *testing.T) {
	// The render composition canvas is already rebased to (0,0). A source
	// origin such as (-80,-120) must not move its pixels off-screen.
	x, y := spritePlacement(360, 800, 120, 160)
	if x < 0 || y < 314 || x+120 > 360 || y+160 > 788 {
		t.Fatalf("sprite placement outside preview area: (%v,%v)", x, y)
	}
}

func TestSpritePlacementFitsNarrowViewport(t *testing.T) {
	x, y := spritePlacement(360, 800, 600, 900)
	if x < 0 || y < 314 || x+240 > 360 || y+360 > 788 {
		t.Fatalf("scaled sprite placement outside preview area: (%v,%v)", x, y)
	}
}
