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
	return ParseFrame(l.wilData, int64(l.Index.Offsets[index]), l.Header.Legacy, rowStride)
}
