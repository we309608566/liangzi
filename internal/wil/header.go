// Package wil reads Delphi WIL library metadata and indexed sprite frames.
package wil

import (
	"encoding/binary"
	"errors"
	"fmt"
	"io"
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
	ErrInvalidFrame = errors.New("invalid WIL frame")
	ErrFrameTruncated = errors.New("WIL frame pixels are truncated")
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

type Frame struct {
	Width int
	Height int
	OffsetX int
	OffsetY int
	RowStride int
	Pixels []byte
}

// ParseHeader reads TWMImageHeader. The original client treats VerFlag == 0
// as the legacy layout and seeks back four bytes before reading the palette.
func ParseHeader(data []byte, legacy bool) (Header, error) {
	size := CurrentHeaderSize
	if legacy { size = LegacyHeaderSize }
	if len(data) < size {
		return Header{}, fmt.Errorf("%w: got %d bytes, need %d", ErrHeaderTooShort, len(data), size)
	}
	titleLength := int(data[0])
	if titleLength > 40 { return Header{}, fmt.Errorf("invalid WIL title length %d", titleLength) }
	count := int32(binary.LittleEndian.Uint32(data[44:48]))
	if count < 0 { return Header{}, fmt.Errorf("%w: %d", ErrInvalidImageCount, count) }
	h := Header{
		Title: string(data[1:1+titleLength]),
		ImageCount: count,
		ColorCount: int32(binary.LittleEndian.Uint32(data[48:52])),
		DeclaredPaletteSize: int32(binary.LittleEndian.Uint32(data[52:56])),
		Legacy: legacy,
	}
	if !legacy { h.VersionFlag = int32(binary.LittleEndian.Uint32(data[56:60])) }
	return h, nil
}

// ParseEmbeddedPalette reads 256 RGBQUAD entries immediately after the
// version-dependent header. Each entry is stored B, G, R, reserved.
func ParseEmbeddedPalette(data []byte, legacy bool) ([]Color, error) {
	headerSize := CurrentHeaderSize
	if legacy { headerSize = LegacyHeaderSize }
	if len(data) < headerSize { return nil, ErrHeaderTooShort }
	if len(data)-headerSize < PaletteSize {
		return nil, fmt.Errorf("%w: got %d bytes, need %d", ErrPaletteTruncated, len(data)-headerSize, PaletteSize)
	}
	colors := make([]Color, PaletteEntries)
	for i := range colors {
		offset := headerSize + i*PaletteEntrySize
		colors[i] = Color{Blue:data[offset], Green:data[offset+1], Red:data[offset+2], Reserved:data[offset+3]}
	}
	return colors, nil
}

// ParseFrame reads one indexed frame at an absolute WIL file offset.
// Delphi TWMImageInfo is four SmallInt fields plus a pointer. The legacy
// loader reads the full 12-byte record; the current loader reads SizeOf-4,
// i.e. only the four SmallInt fields (8 bytes).
// rowStride is the byte distance between pixel rows; pass 0 for the packed
// width*height layout used by the original LoadAllData path.
func ParseFrame(data []byte, offset int64, legacy bool, rowStride int) (Frame, error) {
	headerSize := 8
	if legacy { headerSize = 12 }
	if offset < 0 || offset > int64(len(data)) || int64(headerSize) > int64(len(data))-offset {
		return Frame{}, fmt.Errorf("%w: frame header at offset %d", ErrFrameTruncated, offset)
	}
	start := int(offset)
	width := int(int16(binary.LittleEndian.Uint16(data[start:start+2])))
	height := int(int16(binary.LittleEndian.Uint16(data[start+2:start+4])))
	px := int(int16(binary.LittleEndian.Uint16(data[start+4:start+6])))
	py := int(int16(binary.LittleEndian.Uint16(data[start+6:start+8])))
	if width <= 0 || height <= 0 {
		return Frame{}, fmt.Errorf("%w: dimensions %dx%d", ErrInvalidFrame, width, height)
	}
	if rowStride == 0 { rowStride = width }
	if rowStride < width {
		return Frame{}, fmt.Errorf("%w: row stride %d smaller than width %d", ErrInvalidFrame, rowStride, width)
	}
	pixelLength := int64(rowStride) * int64(height)
	pixelStart := int64(start + headerSize)
	if pixelLength < 0 || pixelStart > int64(len(data)) || pixelLength > int64(len(data))-pixelStart {
		return Frame{}, fmt.Errorf("%w: need %d pixel bytes", ErrFrameTruncated, pixelLength)
	}
	pixels := append([]byte(nil), data[int(pixelStart):int(pixelStart+pixelLength)]...)
	return Frame{Width:width, Height:height, OffsetX:px, OffsetY:py, RowStride:rowStride, Pixels:pixels}, nil
}

// DetectWilSignature identifies a WIL container variant and restores the
// reader position. WILI is a separate format and must never enter ParseFrame.
func DetectWilSignature(reader io.ReadSeeker) (string, error) {
    if _, err := reader.Seek(0, io.SeekStart); err != nil { return "", err }
    sig := make([]byte, 4)
    n, err := io.ReadFull(reader, sig)
    if err != nil {
        if _, seekErr := reader.Seek(0, io.SeekStart); seekErr != nil { return "", seekErr }
        return "", fmt.Errorf("read WIL signature (%d/4 bytes): %w", n, err)
    }
    if _, err := reader.Seek(0, io.SeekStart); err != nil { return "", err }
    return string(sig), nil
}
