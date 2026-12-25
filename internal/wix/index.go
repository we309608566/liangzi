// Package wix reads the index companion used by the Delphi WIL image library.
package wix

import (
	"encoding/binary"
	"errors"
	"fmt"
)

const (
	legacyHeaderSize = 48
	currentHeaderSize = 52
)

var (
	ErrHeaderTooShort = errors.New("WIX header is too short")
	ErrInvalidCount = errors.New("invalid WIX index count")
	ErrTruncatedOffsets = errors.New("WIX offset table is truncated")
)

type Header struct {
	Title string
	IndexCount int32
	VersionFlag int32
	Legacy bool
}

type Index struct {
	Header Header
	Offsets []int32
}

// Parse reads the Delphi TWMIndexHeader and its following 32-bit position table.
// The legacy flag must be derived from the paired WIL header's VerFlag rule:
// the original client treats VerFlag == 0 as the legacy layout.
func Parse(data []byte, legacy bool) (*Index, error) {
	headerSize := currentHeaderSize
	if legacy {
		headerSize = legacyHeaderSize
	}
	if len(data) < headerSize {
		return nil, fmt.Errorf("%w: got %d bytes, need %d", ErrHeaderTooShort, len(data), headerSize)
	}

	titleLength := int(data[0])
	if titleLength > 40 {
		return nil, fmt.Errorf("invalid WIX title length %d", titleLength)
	}
	title := string(data[1 : 1+titleLength])
	count := int32(binary.LittleEndian.Uint32(data[44:48]))
	if count < 0 {
		return nil, fmt.Errorf("%w: %d", ErrInvalidCount, count)
	}
	versionFlag := int32(0)
	if !legacy {
		versionFlag = int32(binary.LittleEndian.Uint32(data[48:52]))
	}

	remaining := len(data) - headerSize
	if int64(count) > int64(remaining)/4 {
		return nil, fmt.Errorf("%w: count=%d remaining=%d", ErrTruncatedOffsets, count, remaining)
	}

	offsets := make([]int32, int(count))
	for i := range offsets {
		start := headerSize + i*4
		offsets[i] = int32(binary.LittleEndian.Uint32(data[start : start+4]))
	}
	return &Index{
		Header: Header{Title: title, IndexCount: count, VersionFlag: versionFlag, Legacy: legacy},
		Offsets: offsets,
	}, nil
}
