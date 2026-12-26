package wix

import (
	"encoding/binary"
	"errors"
	"testing"
)

func makeIndex(legacy bool, offsets ...int32) []byte {
	size := currentHeaderSize
	if legacy { size = legacyHeaderSize }
	data := make([]byte, size+len(offsets)*4)
	title := "WEMADE"
	data[0] = byte(len(title))
	copy(data[1:], title)
	binary.LittleEndian.PutUint32(data[44:48], uint32(len(offsets)))
	if !legacy { binary.LittleEndian.PutUint32(data[48:52], 0x12345678) }
	for i, offset := range offsets {
		binary.LittleEndian.PutUint32(data[size+i*4:size+i*4+4], uint32(offset))
	}
	return data
}

func TestParseCurrentHeader(t *testing.T) {
	got, err := Parse(makeIndex(false, 52, 4096, 8192), false)
	if err != nil { t.Fatal(err) }
	if got.Header.Title != "WEMADE" || got.Header.IndexCount != 3 || got.Header.VersionFlag != 0x12345678 {
		t.Fatalf("unexpected header: %+v", got.Header)
	}
	if len(got.Offsets) != 3 || got.Offsets[0] != 52 || got.Offsets[2] != 8192 {
		t.Fatalf("unexpected offsets: %v", got.Offsets)
	}
}

func TestParseLegacyHeader(t *testing.T) {
	got, err := Parse(makeIndex(true, 48, 100), true)
	if err != nil { t.Fatal(err) }
	if !got.Header.Legacy || got.Header.VersionFlag != 0 || got.Offsets[0] != 48 {
		t.Fatalf("unexpected legacy index: %+v", got)
	}
}

func TestParseRejectsMalformedInput(t *testing.T) {
	if _, err := Parse([]byte{1}, false); !errors.Is(err, ErrHeaderTooShort) {
		t.Fatalf("short header error = %v", err)
	}
	badTitle := makeIndex(false)
	badTitle[0] = 41
	if _, err := Parse(badTitle, false); err == nil { t.Fatal("expected invalid title length") }
	negativeCount := makeIndex(false)
	binary.LittleEndian.PutUint32(negativeCount[44:48], ^uint32(0))
	if _, err := Parse(negativeCount, false); !errors.Is(err, ErrInvalidCount) {
		t.Fatalf("negative count error = %v", err)
	}
	truncated := makeIndex(false, 100)
	if _, err := Parse(truncated[:currentHeaderSize], false); !errors.Is(err, ErrTruncatedOffsets) {
		t.Fatalf("truncated table error = %v", err)
	}
}

func TestParseAllowsUnusedTrailingBytes(t *testing.T) {
	data := makeIndex(false, 100)
	data = append(data, 1, 2)
	if _, err := Parse(data, false); err != nil {
		t.Fatalf("trailing bytes after declared table should not fail: %v", err)
	}
}

func TestParseRejectsPartialDeclaredOffset(t *testing.T) {
	data := makeIndex(false, 100)
	data = append(data[:currentHeaderSize], 1, 2)
	binary.LittleEndian.PutUint32(data[44:48], 2)
	if _, err := Parse(data, false); !errors.Is(err, ErrTruncatedOffsets) {
		t.Fatalf("partial declared offset error = %v", err)
	}
}
