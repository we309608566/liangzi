package wil

import (
	"bytes"
	"encoding/binary"
	"errors"
	"testing"
)

func makeWIL(legacy bool) []byte {
	size := CurrentHeaderSize
	if legacy { size = LegacyHeaderSize }
	data := make([]byte, size+PaletteSize)
	title := "WEMADE Entertainment inc."
	data[0] = byte(len(title))
	copy(data[1:], title)
	binary.LittleEndian.PutUint32(data[44:48], 1234)
	binary.LittleEndian.PutUint32(data[48:52], 256)
	binary.LittleEndian.PutUint32(data[52:56], PaletteSize)
	if !legacy { binary.LittleEndian.PutUint32(data[56:60], 0x10203040) }
	data[size] = 3
	data[size+1] = 2
	data[size+2] = 1
	data[size+3] = 0
	return data
}

func TestParseCurrentHeaderAndPalette(t *testing.T) {
	data := makeWIL(false)
	h, err := ParseHeader(data, false)
	if err != nil { t.Fatal(err) }
	if h.Title != "WEMADE Entertainment inc." || h.ImageCount != 1234 || h.ColorCount != 256 || h.DeclaredPaletteSize != PaletteSize || h.VersionFlag != 0x10203040 {
		t.Fatalf("unexpected header: %+v", h)
	}
	palette, err := ParseEmbeddedPalette(data, false)
	if err != nil { t.Fatal(err) }
	if len(palette) != PaletteEntries || palette[0] != (Color{Blue:3, Green:2, Red:1}) {
		t.Fatalf("unexpected palette entry: %+v", palette[0])
	}
}

func TestParseLegacyHeaderAndPalette(t *testing.T) {
	data := makeWIL(true)
	h, err := ParseHeader(data, true)
	if err != nil { t.Fatal(err) }
	if !h.Legacy || h.VersionFlag != 0 || h.ImageCount != 1234 {
		t.Fatalf("unexpected legacy header: %+v", h)
	}
	palette, err := ParseEmbeddedPalette(data, true)
	if err != nil { t.Fatal(err) }
	if palette[0].Red != 1 { t.Fatalf("unexpected legacy palette: %+v", palette[0]) }
}

func TestParseRejectsMalformedHeaderAndPalette(t *testing.T) {
	if _, err := ParseHeader([]byte{0}, false); !errors.Is(err, ErrHeaderTooShort) {
		t.Fatalf("short header error = %v", err)
	}
	bad := makeWIL(false)
	bad[0] = 41
	if _, err := ParseHeader(bad, false); err == nil { t.Fatal("expected invalid title length") }
	negative := makeWIL(false)
	binary.LittleEndian.PutUint32(negative[44:48], ^uint32(0))
	if _, err := ParseHeader(negative, false); !errors.Is(err, ErrInvalidImageCount) {
		t.Fatalf("negative count error = %v", err)
	}
	if _, err := ParseEmbeddedPalette(make([]byte, CurrentHeaderSize), false); !errors.Is(err, ErrPaletteTruncated) {
		t.Fatalf("truncated palette error = %v", err)
	}
}

func TestParseLegacyFrame(t *testing.T) {
	data := make([]byte, 12+6)
	binary.LittleEndian.PutUint16(data[0:2], 3)
	binary.LittleEndian.PutUint16(data[2:4], 2)
	binary.LittleEndian.PutUint16(data[4:6], 0xfffe)
	binary.LittleEndian.PutUint16(data[6:8], 4)
	copy(data[12:], []byte{1,2,3,4,5,6})
	frame, err := ParseFrame(data, 0, true, 0)
	if err != nil { t.Fatal(err) }
	if frame.Width != 3 || frame.Height != 2 || frame.OffsetX != -2 || frame.OffsetY != 4 || frame.RowStride != 3 || len(frame.Pixels) != 6 {
		t.Fatalf("unexpected frame: %+v", frame)
	}
}

func TestParseCurrentFrameWithExplicitStride(t *testing.T) {
	data := make([]byte, 8+8)
	binary.LittleEndian.PutUint16(data[0:2], 2)
	binary.LittleEndian.PutUint16(data[2:4], 2)
	binary.LittleEndian.PutUint16(data[4:6], 1)
	binary.LittleEndian.PutUint16(data[6:8], 2)
	copy(data[8:], []byte{10,11,99,99,20,21,99,99})
	frame, err := ParseFrame(data, 0, false, 4)
	if err != nil { t.Fatal(err) }
	if frame.Width != 2 || frame.Height != 2 || frame.OffsetX != 1 || frame.OffsetY != 2 || frame.RowStride != 4 || len(frame.Pixels) != 8 {
		t.Fatalf("unexpected current frame: %+v", frame)
	}
}

func TestParseFrameRejectsBadOffsetsDimensionsAndTruncation(t *testing.T) {
	if _, err := ParseFrame(nil, -1, true, 0); !errors.Is(err, ErrFrameTruncated) {
		t.Fatalf("negative offset error = %v", err)
	}
	if _, err := ParseFrame(make([]byte, 12), 0, true, 0); !errors.Is(err, ErrInvalidFrame) {
		t.Fatalf("zero dimensions error = %v", err)
	}
	data := make([]byte, 12)
	binary.LittleEndian.PutUint16(data[0:2], 2)
	binary.LittleEndian.PutUint16(data[2:4], 2)
	if _, err := ParseFrame(data, 0, true, 0); !errors.Is(err, ErrFrameTruncated) {
		t.Fatalf("truncated pixels error = %v", err)
	}
	if _, err := ParseFrame(data, 0, true, 1); !errors.Is(err, ErrInvalidFrame) {
		t.Fatalf("invalid stride error = %v", err)
	}
}

func TestDetectWilSignatureRestoresReader(t *testing.T) {
    reader := bytes.NewReader([]byte("WILIpayload"))
    signature, err := DetectWilSignature(reader)
    if err != nil { t.Fatal(err) }
    if signature != "WILI" { t.Fatalf("signature = %q", signature) }
    pos, err := reader.Seek(0, 1)
    if err != nil { t.Fatal(err) }
    if pos != 0 { t.Fatalf("reader position = %d, want 0", pos) }
}

func TestDetectWilSignatureRejectsShortInput(t *testing.T) {
    reader := bytes.NewReader([]byte("WI"))
    if _, err := DetectWilSignature(reader); err == nil {
        t.Fatal("expected short signature error")
    }
    pos, seekErr := reader.Seek(0, 1)
    if seekErr != nil { t.Fatal(seekErr) }
    if pos != 0 { t.Fatalf("reader position = %d, want 0", pos) }
}
