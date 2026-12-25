package render

import "testing"

func TestSpritePlacementCentersZeroBasedComposition(t *testing.T) {
	x, y, scale := SpritePlacement(360, 800, 120, 160)
	if x < 0 || y < 314 || scale != 1 || x+120 > 360 || y+160 > 788 {
		t.Fatalf("sprite placement outside preview area: (%v,%v)", x, y)
	}
}

func TestSpritePlacementFitsNarrowViewport(t *testing.T) {
	x, y, scale := SpritePlacement(360, 800, 600, 900)
	if x < 0 || y < 314 || scale <= 0 || x+600*scale > 360 || y+900*scale > 788 {
		t.Fatalf("scaled sprite placement outside preview area: (%v,%v)", x, y)
	}
}
