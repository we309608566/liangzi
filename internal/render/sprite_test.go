package render

import (
	"errors"
	"testing"

	"github.com/we309608566/liangzi/internal/wil"
)

func testPalette() []wil.Color {
	p := make([]wil.Color, wil.PaletteEntries)
	p[1] = wil.Color{Blue: 30, Green: 20, Red: 10}
	p[2] = wil.Color{Blue: 60, Green: 50, Red: 40}
	return p
}

func TestToRGBAUsesRGBQUADAndTransparentZero(t *testing.T) {
	frame := wil.Frame{Width: 2, Height: 2, RowStride: 2, Pixels: []byte{0, 1, 2, 1}}
	img, err := ToRGBA(frame, testPalette(), false)
	if err != nil {
		t.Fatal(err)
	}
	if got := img.RGBAAt(0, 0); got.A != 0 {
		t.Fatalf("index zero alpha = %d", got.A)
	}
	if got := img.RGBAAt(1, 0); got.R != 10 || got.G != 20 || got.B != 30 || got.A != 255 {
		t.Fatalf("unexpected RGBQUAD conversion: %+v", got)
	}
}

func TestToRGBAHonorsStrideAndVerticalFlip(t *testing.T) {
	frame := wil.Frame{Width: 2, Height: 2, RowStride: 3, Pixels: []byte{1, 2, 99, 2, 1, 99}}
	img, err := ToRGBA(frame, testPalette(), true)
	if err != nil {
		t.Fatal(err)
	}
	if got := img.RGBAAt(0, 0); got.R != 40 {
		t.Fatalf("flipped first pixel = %+v", got)
	}
	if got := img.RGBAAt(1, 1); got.R != 40 {
		t.Fatalf("flipped last pixel = %+v", got)
	}
}

func TestToRGBARejectsInvalidInput(t *testing.T) {
	if _, err := ToRGBA(wil.Frame{}, testPalette(), false); !errors.Is(err, ErrInvalidFrame) {
		t.Fatalf("invalid frame error = %v", err)
	}
	if _, err := ToRGBA(wil.Frame{Width: 1, Height: 1, RowStride: 1, Pixels: []byte{1}}, nil, false); !errors.Is(err, ErrPaletteMissing) {
		t.Fatalf("missing palette error = %v", err)
	}
	if _, err := ToRGBA(wil.Frame{Width: 2, Height: 1, RowStride: 2, Pixels: []byte{1}}, testPalette(), false); !errors.Is(err, ErrPixelBufferSize) {
		t.Fatalf("short pixel buffer error = %v", err)
	}
}
