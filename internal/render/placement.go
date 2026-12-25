package render

// SpritePlacement returns a centered, aspect-preserving placement inside the
// preview area below the application's controls. The composition image is
// already zero-based, so source-space offsets must not be applied here.
func SpritePlacement(viewWidth, viewHeight, spriteWidth, spriteHeight int) (float64, float64, float64) {
	areaTop := 314.0
	areaBottom := float64(viewHeight - 12)
	areaHeight := areaBottom - areaTop
	if areaHeight < 1 {
		areaHeight = 1
	}
	scale := 1.0
	if spriteWidth > 0 && spriteHeight > 0 {
		maxWidth := float64(viewWidth - 24)
		if maxWidth < 1 {
			maxWidth = 1
		}
		scale = minFloat(maxWidth/float64(spriteWidth), areaHeight/float64(spriteHeight))
		if scale > 1 {
			scale = 1
		}
	}
	drawWidth := float64(spriteWidth) * scale
	drawHeight := float64(spriteHeight) * scale
	drawX := (float64(viewWidth) - drawWidth) / 2
	drawY := areaTop + (areaHeight-drawHeight)/2
	return drawX, drawY, scale
}

func minFloat(a, b float64) float64 {
	if a < b {
		return a
	}
	return b
}
