package render

import (
	"errors"
	"image"
	"image/color"
	"testing"
)

func TestComposeLayersPreservesOffsetsAndOrder(t *testing.T) {
	back := image.NewRGBA(image.Rect(0, 0, 2, 2))
	back.SetRGBA(0, 0, color.RGBA{R: 10, A: 255})
	front := image.NewRGBA(image.Rect(0, 0, 2, 1))
	front.SetRGBA(0, 0, color.RGBA{B: 20, A: 255})
	img, origin, err := Compose([]Layer{
		{Image: back, OffsetX: 0, OffsetY: 0},
		{Image: front, OffsetX: -1, OffsetY: 1},
	})
	if err != nil { t.Fatal(err) }
	if origin != image.Pt(-1, 0) { t.Fatalf("origin = %v", origin) }
	if got := img.RGBAAt(0, 1); got.B != 20 || got.A != 255 {
		t.Fatalf("front layer pixel = %+v", got)
	}
	if got := img.RGBAAt(1, 0); got.R != 10 || got.A != 255 {
		t.Fatalf("back layer pixel = %+v", got)
	}
}

func TestComposeRejectsInvalidLayers(t *testing.T) {
	if _, _, err := Compose(nil); !errors.Is(err, ErrNoLayers) {
		t.Fatalf("empty layers error = %v", err)
	}
	if _, _, err := Compose([]Layer{{}}); !errors.Is(err, ErrNilLayer) {
		t.Fatalf("nil layer error = %v", err)
	}
}
