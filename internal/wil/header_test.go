package wil

import (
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
