// Package render converts indexed WIL frames into standard Go images.
package render

import (
	"errors"
	"fmt"
	"image"
	"image/color"

	"github.com/we309608566/liangzi/internal/wil"
)

var (
	ErrInvalidFrame = errors.New("invalid indexed sprite frame")
	ErrPaletteMissing = errors.New("sprite palette is missing")
	ErrPixelBufferSize = errors.New("sprite pixel buffer does not match dimensions")
)

// ToRGBA expands an 8-bit indexed WIL frame through its embedded RGBQUAD
// palette. Palette index zero is transparent, matching the Delphi client.
// flipY is explicit because the original client has separate DIB and
// DirectDraw upload paths with different row-copy behavior.
func ToRGBA(frame wil.Frame, palette []wil.Color, flipY bool) (*image.RGBA, error) {
	if frame.Width <= 0 || frame.Height <= 0 || frame.RowStride < frame.Width {
		return nil, fmt.Errorf("%w: dimensions=%dx%d stride=%d", ErrInvalidFrame, frame.Width, frame.Height, frame.RowStride)
	}
	if len(palette) != wil.PaletteEntries {
		return nil, fmt.Errorf("%w: got %d entries, need %d", ErrPaletteMissing, len(palette), wil.PaletteEntries)
	}
	required := frame.RowStride * frame.Height
	if required < 0 || len(frame.Pixels) != required {
		return nil, fmt.Errorf("%w: got %d bytes, need %d", ErrPixelBufferSize, len(frame.Pixels), required)
	}
	out := image.NewRGBA(image.Rect(0, 0, frame.Width, frame.Height))
	for y := 0; y < frame.Height; y++ {
		sourceY := y
		if flipY { sourceY = frame.Height - 1 - y }
		for x := 0; x < frame.Width; x++ {
			index := frame.Pixels[sourceY*frame.RowStride+x]
			if index == 0 {
				out.SetRGBA(x, y, color.RGBA{})
				continue
			}
			entry := palette[index]
			out.SetRGBA(x, y, color.RGBA{R:entry.Red, G:entry.Green, B:entry.Blue, A:255})
		}
	}
	return out, nil
}
