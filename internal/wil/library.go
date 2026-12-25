package wil

import (
	"encoding/binary"
	"errors"
	"fmt"

	"github.com/we309608566/liangzi/internal/wix"
)

var (
	ErrWIXMissing = errors.New("WIX index data is missing")
	ErrImageIndexOutOfRange = errors.New("WIL image index out of range")
	ErrWIXIndexIncomplete = errors.New("WIX index does not contain this image")
	ErrNegativeImageOffset = errors.New("WIX contains a negative image offset")
)

type Library struct {
	Header Header
	Palette []Color
	Index *wix.Index
	wilData []byte
}

// Open joins a WIL image library and its companion WIX index. Version
// detection mirrors the original Delphi loader: VerFlag == 0 selects the
// legacy header/frame layout and causes the WIX version field to be omitted.
func Open(wilData, wixData []byte) (*Library, error) {
	if len(wilData) < CurrentHeaderSize {
		return nil, fmt.Errorf("%w: cannot inspect version flag", ErrHeaderTooShort)
	}
	legacy := binary.LittleEndian.Uint32(wilData[56:60]) == 0
	header, err := ParseHeader(wilData, legacy)
	if err != nil { return nil, err }
	palette, err := ParseEmbeddedPalette(wilData, legacy)
	if err != nil { return nil, err }
	if len(wixData) == 0 { return nil, ErrWIXMissing }
	index, err := wix.Parse(wixData, legacy)
	if err != nil { return nil, fmt.Errorf("parse companion WIX: %w", err) }
	for i, offset := range index.Offsets {
		if offset < 0 {
			return nil, fmt.Errorf("%w at index %d: %d", ErrNegativeImageOffset, i, offset)
		}
	}
	return &Library{Header:header, Palette:palette, Index:index, wilData:append([]byte(nil), wilData...)}, nil
}

// Frame decodes the indexed frame using a caller-selected row stride.
// Use 0 for the packed width*height data layout used by Delphi LoadAllData.
func (l *Library) Frame(index int, rowStride int) (Frame, error) {
	if l == nil || index < 0 || int64(index) >= int64(l.Header.ImageCount) {
		return Frame{}, ErrImageIndexOutOfRange
	}
	if index >= len(l.Index.Offsets) { return Frame{}, ErrWIXIndexIncomplete }
	offset := int64(l.Index.Offsets[index])
	if offset == 0 {
		return Frame{}, fmt.Errorf("%w: WIX entry %d is zero", ErrInvalidFrame, index)
	}
	if rowStride == 0 {
		// Delphi's cached DirectDraw path reads WidthBytes(width) bytes per row
		// (8-bit rows are DWORD-aligned). Its bulk-load path reads packed rows.
		// Infer which layout this entry uses from the next absolute WIX offset.
		headerSize := int64(12)
		if l.Header.Legacy { headerSize = 8 }
		if offset >= 0 && offset+headerSize <= int64(len(l.wilData)) {
			start := int(offset)
			width := int(int16(binary.LittleEndian.Uint16(l.wilData[start:start+2])))
			height := int(int16(binary.LittleEndian.Uint16(l.wilData[start+2:start+4])))
			if width > 0 && height > 0 {
				packedSize := headerSize + int64(width)*int64(height)
				alignedWidth := (width + 3) &^ 3
				alignedSize := headerSize + int64(alignedWidth)*int64(height)
				var span int64
				if index+1 < len(l.Index.Offsets) {
					next := int64(l.Index.Offsets[index+1])
					if next > offset { span = next-offset }
				} else {
					span = int64(len(l.wilData))-offset
				}
				if span == alignedSize && alignedWidth != width {
					rowStride = alignedWidth
				} else if span == packedSize {
					rowStride = width
				} else if span == alignedSize && alignedWidth == width {
					rowStride = width
				} else {
					// Unknown padding/layout: use Delphi's packed bulk-load form
					// rather than silently consuming bytes from the next record.
					rowStride = width
				}
			}
		}
	}
	return ParseFrame(l.wilData, offset, l.Header.Legacy, rowStride)
}
