package wil

import (
	"encoding/binary"
	"errors"
	"fmt"
	"os"

	"github.com/we309608566/liangzi/internal/wix"
)

var (
	ErrWIXMissing = errors.New("WIX index data is missing")
	ErrUnsupportedWILVariant = errors.New("unsupported WILI format: detected signature WILI; a separate WILI parser is required")
	ErrImageIndexOutOfRange = errors.New("WIL image index out of range")
	ErrWIXIndexIncomplete = errors.New("WIX index does not contain this image")
	ErrNegativeImageOffset = errors.New("WIX contains a negative image offset")
)

type Library struct {
	Header Header
	Palette []Color
	Index *wix.Index
	wilData []byte
	wilPath string
	wilSize int64
}

// Open joins a WIL image library and its companion WIX index. Version
// detection mirrors the original Delphi loader: VerFlag == 0 selects the
// legacy header/frame layout and causes the WIX version field to be omitted.
func Open(wilData, wixData []byte) (*Library, error) {
	if len(wilData) >= 4 && string(wilData[:4]) == "WILI" { return nil, ErrUnsupportedWILVariant }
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

// OpenFile opens a WIL/WIX pair without retaining the complete WIL file in RAM.
// Only the header and embedded palette are read during catalog scanning; frame
// bytes are loaded on demand by Frame.
func OpenFile(wilPath string, wixData []byte) (*Library, error) {
	file, err := os.Open(wilPath)
	if err != nil { return nil, fmt.Errorf("open WIL: %w", err) }
	defer file.Close()
	info, err := file.Stat()
	if err != nil { return nil, fmt.Errorf("stat WIL: %w", err) }
    // Detect the container signature before applying any standard-WIL
    // minimum-size or header assumptions. WILI must never fall through.
    signature := make([]byte, 4)
    if _, err := file.ReadAt(signature, 0); err != nil {
        return nil, fmt.Errorf("%s: read WIL signature: %w", wilPath, err)
    }
    if string(signature) == "WILI" {
        return nil, fmt.Errorf("%s: detected signature WILI: %w; needs a separate WILI parser, current standard WIL loader refuses to parse it", wilPath, ErrUnsupportedWILVariant)
    }
    if info.Size() < LegacyHeaderSize+PaletteSize {
        return nil, fmt.Errorf("%s: %w: WIL file has only %d bytes", wilPath, ErrHeaderTooShort, info.Size())
    }
    probe := make([]byte, CurrentHeaderSize)
    if _, err := file.ReadAt(probe, 0); err != nil {
        return nil, fmt.Errorf("%s: read WIL header probe: %w", wilPath, err)
    }
	legacy := binary.LittleEndian.Uint32(probe[56:60]) == 0
	headerSize := CurrentHeaderSize
	if legacy { headerSize = LegacyHeaderSize }
	metadata := make([]byte, headerSize+PaletteSize)
	if _, err := file.ReadAt(metadata, 0); err != nil {
		return nil, fmt.Errorf("read WIL header and palette: %w", err)
	}
	header, err := ParseHeader(metadata, legacy)
	if err != nil { return nil, err }
	palette, err := ParseEmbeddedPalette(metadata, legacy)
	if err != nil { return nil, err }
	if len(wixData) == 0 { return nil, ErrWIXMissing }
	index, err := wix.Parse(wixData, legacy)
	if err != nil { return nil, fmt.Errorf("parse companion WIX: %w", err) }
	for i, offset := range index.Offsets {
		if offset < 0 { return nil, fmt.Errorf("%w at index %d: %d", ErrNegativeImageOffset, i, offset) }
		if int64(offset) >= info.Size() { return nil, fmt.Errorf("WIX offset at index %d exceeds WIL file size: %d >= %d", i, offset, info.Size()) }
	}
	return &Library{Header:header, Palette:palette, Index:index, wilPath:wilPath, wilSize:info.Size()}, nil
}

// Frame decodes a standard WIL indexed frame using a caller-selected row stride.
// WILI support, when implemented, must use a separate LoadWiliFrame path;
// it must never share this standard LoadFrame/Frame decoding flow.
// Use 0 for the packed width*height data layout used by Delphi LoadAllData.
func (l *Library) Frame(index int, rowStride int) (Frame, error) {
	if l == nil || index < 0 || int64(index) >= int64(l.Header.ImageCount) {
		return Frame{}, ErrImageIndexOutOfRange
	}
	if index >= len(l.Index.Offsets) { return Frame{}, ErrWIXIndexIncomplete }
	if len(l.wilData) == 0 && l.wilPath != "" {
		return l.frameFromFile(index, rowStride)
	}
	offset := int64(l.Index.Offsets[index])
	if offset == 0 {
		return Frame{}, fmt.Errorf("%w: WIX entry %d is zero", ErrInvalidFrame, index)
	}
	if rowStride == 0 {
		// Delphi's cached DirectDraw path reads WidthBytes(width) bytes per row
		// (8-bit rows are DWORD-aligned). Its bulk-load path reads packed rows.
		// Infer which layout this entry uses from the next absolute WIX offset.
		headerSize := int64(8)
		if l.Header.Legacy { headerSize = 12 }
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

func (l *Library) frameFromFile(index, rowStride int) (Frame, error) {
	offset := int64(l.Index.Offsets[index])
	if offset == 0 {
		return Frame{}, fmt.Errorf("%w: WIX entry %d is zero", ErrInvalidFrame, index)
	}
	if offset < 0 || offset >= l.wilSize {
		return Frame{}, fmt.Errorf("%w: WIX offset %d outside WIL file size %d", ErrInvalidFrame, offset, l.wilSize)
	}
	headerSize := 8
	if l.Header.Legacy { headerSize = 12 }
	file, err := os.Open(l.wilPath)
	if err != nil { return Frame{}, fmt.Errorf("open WIL frame source: %w", err) }
	defer file.Close()
	header := make([]byte, headerSize)
	if _, err := file.ReadAt(header, offset); err != nil {
		return Frame{}, fmt.Errorf("%w: read frame header at %d: %v", ErrFrameTruncated, offset, err)
	}
	width := int(int16(binary.LittleEndian.Uint16(header[0:2])))
	height := int(int16(binary.LittleEndian.Uint16(header[2:4])))
	if width <= 0 || height <= 0 {
		return Frame{}, fmt.Errorf("%w: dimensions %dx%d", ErrInvalidFrame, width, height)
	}
	span := l.wilSize - offset
	if index+1 < len(l.Index.Offsets) {
		next := int64(l.Index.Offsets[index+1])
		if next > offset { span = next-offset }
	}
	if rowStride == 0 {
		rowStride = width
		packedSize := int64(headerSize) + int64(width)*int64(height)
		alignedWidth := (width+3)&^3
		alignedSize := int64(headerSize) + int64(alignedWidth)*int64(height)
		if span == alignedSize && alignedWidth != width {
			rowStride = alignedWidth
		} else if span == packedSize || (span == alignedSize && alignedWidth == width) {
			rowStride = width
		}
	}
	if rowStride < width { return Frame{}, fmt.Errorf("%w: row stride %d smaller than width %d", ErrInvalidFrame, rowStride, width) }
	pixelBytes := int64(rowStride)*int64(height)
	total := int64(headerSize)+pixelBytes
	if total <= int64(headerSize) || total > span || total > int64(^uint(0)>>1) {
		return Frame{}, fmt.Errorf("%w: frame at %d needs %d bytes, available %d", ErrFrameTruncated, offset, total, span)
	}
	data := make([]byte, int(total))
	if _, err := file.ReadAt(data, offset); err != nil {
		return Frame{}, fmt.Errorf("%w: read frame at %d: %v", ErrFrameTruncated, offset, err)
	}
	return ParseFrame(data, 0, l.Header.Legacy, rowStride)
}
