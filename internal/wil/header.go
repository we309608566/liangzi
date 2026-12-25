// Package wil reads the Delphi WIL library header and embedded palette.
package wil

import (
	"encoding/binary"
	"errors"
	"fmt"
)

const (
	LegacyHeaderSize = 56
	CurrentHeaderSize = 60
	PaletteEntries = 256
	PaletteEntrySize = 4
	PaletteSize = PaletteEntries * PaletteEntrySize
)

var (
	ErrHeaderTooShort = errors.New("WIL header is too short")
	ErrInvalidImageCount = errors.New("invalid WIL image count")
	ErrPaletteTruncated = errors.New("WIL embedded palette is truncated")
)

type Header struct {
	Title string
	ImageCount int32
	ColorCount int32
	DeclaredPaletteSize int32
	VersionFlag int32
	Legacy bool
}

type Color struct {
	Blue byte
	Green byte
	Red byte
	Reserved byte
}

// ParseHeader reads the TWMImageHeader record. The legacy choice follows the
// original client rule: VerFlag == 0 means the final 4-byte field is absent.
func ParseHeader(data []byte, legacy bool) (Header, error) {
	size := CurrentHeaderSize
	if legacy { size = LegacyHeaderSize }
	if len(data) < size {
		return Header{}, fmt.Errorf("%w: got %d bytes, need %d", ErrHeaderTooShort, len(data), size)
	}
	titleLength := int(data[0])
	if titleLength > 40 {
		return Header{}, fmt.Errorf("invalid WIL title length %d", titleLength)
	}
	count := int32(binary.LittleEndian.Uint32(data[44:48]))
	if count < 0 {
		return Header{}, fmt.Errorf("%w: %d", ErrInvalidImageCount, count)
	}
	h := Header{
		Title: string(data[1:1+titleLength]),
		ImageCount: count,
		ColorCount: int32(binary.LittleEndian.Uint32(data[48:52])),
		DeclaredPaletteSize: int32(binary.LittleEndian.Uint32(data[52:56])),
		Legacy: legacy,
	}
	if !legacy {
		h.VersionFlag = int32(binary.LittleEndian.Uint32(data[56:60]))
	}
	return h, nil
}

// ParseEmbeddedPalette returns the 256 RGBQUAD entries immediately following
// the version-dependent WIL header. RGBQUAD byte order is B, G, R, reserved.
func ParseEmbeddedPalette(data []byte, legacy bool) ([]Color, error) {
	headerSize := CurrentHeaderSize
	if legacy { headerSize = LegacyHeaderSize }
	if len(data) < headerSize {
		return nil, ErrHeaderTooShort
	}
	if len(data)-headerSize < PaletteSize {
		return nil, fmt.Errorf("%w: got %d bytes, need %d", ErrPaletteTruncated, len(data)-headerSize, PaletteSize)
	}
	colors := make([]Color, PaletteEntries)
	for i := range colors {
		offset := headerSize + i*PaletteEntrySize
		colors[i] = Color{
			Blue: data[offset],
			Green: data[offset+1],
			Red: data[offset+2],
			Reserved: data[offset+3],
		}
	}
	return colors, nil
}
