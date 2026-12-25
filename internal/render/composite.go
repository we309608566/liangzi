package render

import (
	"errors"
	"image"
	"image/draw"
)

var (
	ErrNoLayers = errors.New("no sprite layers to compose")
	ErrNilLayer = errors.New("sprite layer image is nil")
	ErrLayerBounds = errors.New("composed sprite bounds are invalid")
)

// Layer places one decoded sprite image at an offset relative to the
// composition origin. Offsets may be negative; Compose preserves all pixels.
type Layer struct {
	Image image.Image
	OffsetX int
	OffsetY int
}

// Compose alpha-composites layers in slice order (back to front). The returned
// image uses a zero-based canvas; origin reports the source-space coordinate
// represented by its top-left pixel.
func Compose(layers []Layer) (*image.RGBA, image.Point, error) {
	if len(layers) == 0 {
		return nil, image.Point{}, ErrNoLayers
	}
	minX, minY := 0, 0
	maxX, maxY := 0, 0
	for i, layer := range layers {
		if layer.Image == nil {
			return nil, image.Point{}, ErrNilLayer
		}
		b := layer.Image.Bounds()
		x0, y0 := layer.OffsetX, layer.OffsetY
		x1, y1 := x0+b.Dx(), y0+b.Dy()
		if i == 0 {
			minX, minY, maxX, maxY = x0, y0, x1, y1
		} else {
			if x0 < minX { minX = x0 }
			if y0 < minY { minY = y0 }
			if x1 > maxX { maxX = x1 }
			if y1 > maxY { maxY = y1 }
		}
	}
	if maxX <= minX || maxY <= minY {
		return nil, image.Point{}, ErrLayerBounds
	}
	out := image.NewRGBA(image.Rect(0, 0, maxX-minX, maxY-minY))
	for _, layer := range layers {
		b := layer.Image.Bounds()
		dst := image.Rect(layer.OffsetX-minX, layer.OffsetY-minY,
			layer.OffsetX-minX+b.Dx(), layer.OffsetY-minY+b.Dy())
		draw.Draw(out, dst, layer.Image, b.Min, draw.Over)
	}
	return out, image.Pt(minX, minY), nil
}
