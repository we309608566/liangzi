package wil

import (
	"encoding/binary"
	"errors"
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func makeWIXForLibrary(legacy bool, offset int32) []byte {
	headerSize := 52
	if legacy { headerSize = 48 }
	data := make([]byte, headerSize+4)
	title := "WEMADE"
	data[0] = byte(len(title))
	copy(data[1:], title)
	binary.LittleEndian.PutUint32(data[44:48], 1)
	if !legacy { binary.LittleEndian.PutUint32(data[48:52], 0x11223344) }
	binary.LittleEndian.PutUint32(data[headerSize:headerSize+4], uint32(offset))
	return data
}

func makeLibraryWIL(legacy bool, frameOffset int) []byte {
	headerSize := CurrentHeaderSize
	frameHeaderSize := 8
	if legacy { headerSize = LegacyHeaderSize; frameHeaderSize = 12 }
	data := make([]byte, headerSize+PaletteSize+frameHeaderSize+4)
	title := "WEMADE"
	data[0] = byte(len(title))
	copy(data[1:], title)
	binary.LittleEndian.PutUint32(data[44:48], 1)
	binary.LittleEndian.PutUint32(data[48:52], 256)
	binary.LittleEndian.PutUint32(data[52:56], PaletteSize)
	if !legacy { binary.LittleEndian.PutUint32(data[56:60], 1) }
	binary.LittleEndian.PutUint16(data[frameOffset:frameOffset+2], 2)
	binary.LittleEndian.PutUint16(data[frameOffset+2:frameOffset+4], 2)
	copy(data[frameOffset+frameHeaderSize:], []byte{1,2,3,4})
	return data
}

func TestOpenAndReadIndexedFrame(t *testing.T) {
	for _, legacy := range []bool{true, false} {
		headerSize := CurrentHeaderSize
		frameHeaderSize := 8
		if legacy { headerSize = LegacyHeaderSize; frameHeaderSize = 12 }
		offset := int32(headerSize + PaletteSize)
		wilData := makeLibraryWIL(legacy, int(offset))
		if legacy {
			// The original version probe reads the first palette entry as VerFlag.
			// The transparent palette entry is zero in this legacy fixture.
			for i := headerSize; i < headerSize+4; i++ { wilData[i] = 0 }
		}
		library, err := Open(wilData, makeWIXForLibrary(legacy, offset))
		if err != nil { t.Fatalf("legacy=%v: %v", legacy, err) }
		if library.Header.Legacy != legacy { t.Fatalf("legacy detection = %v", library.Header.Legacy) }
		frame, err := library.Frame(0, 0)
		if err != nil { t.Fatalf("legacy=%v frame: %v", legacy, err) }
		if frame.Width != 2 || frame.Height != 2 || len(frame.Pixels) != 4 || frame.Pixels[3] != 4 {
			t.Fatalf("legacy=%v unexpected frame: %+v", legacy, frame)
		}
		_ = frameHeaderSize
	}
}

func TestOpenAndFrameRejectInvalidIndex(t *testing.T) {
	wilData := makeLibraryWIL(false, CurrentHeaderSize+PaletteSize)
	wixData := makeWIXForLibrary(false, CurrentHeaderSize+PaletteSize)
	library, err := Open(wilData, wixData)
	if err != nil { t.Fatal(err) }
	if _, err := library.Frame(-1, 0); !errors.Is(err, ErrImageIndexOutOfRange) {
		t.Fatalf("negative index error = %v", err)
	}
	if _, err := library.Frame(1, 0); !errors.Is(err, ErrImageIndexOutOfRange) {
		t.Fatalf("out of range error = %v", err)
	}
}

func TestFrameInfersDelphiAlignedRowsFromNextWIXOffset(t *testing.T) {
	const frameOffset = CurrentHeaderSize + PaletteSize
	const firstStride = 8 // WidthBytes(5): 8-bit rows are DWORD-aligned.
	const firstFrameSize = 8 + firstStride*2
	secondOffset := frameOffset + firstFrameSize

	wilData := make([]byte, secondOffset+8+4)
	wilData[0] = 6
	copy(wilData[1:], "WEMADE")
	binary.LittleEndian.PutUint32(wilData[44:48], 2)
	binary.LittleEndian.PutUint32(wilData[48:52], 256)
	binary.LittleEndian.PutUint32(wilData[52:56], PaletteSize)
	binary.LittleEndian.PutUint32(wilData[56:60], 1)
	binary.LittleEndian.PutUint16(wilData[frameOffset:frameOffset+2], 5)
	binary.LittleEndian.PutUint16(wilData[frameOffset+2:frameOffset+4], 2)
	copy(wilData[frameOffset+8:frameOffset+8+firstStride*2], []byte{
		1, 2, 3, 4, 5, 0, 0, 0,
		6, 7, 8, 9, 10, 0, 0, 0,
	})
	binary.LittleEndian.PutUint16(wilData[secondOffset:secondOffset+2], 1)
	binary.LittleEndian.PutUint16(wilData[secondOffset+2:secondOffset+4], 1)
	wilData[secondOffset+8] = 11

	wixData := make([]byte, 52+8)
	wixData[0] = 6
	copy(wixData[1:], "WEMADE")
	binary.LittleEndian.PutUint32(wixData[44:48], 2)
	binary.LittleEndian.PutUint32(wixData[48:52], 1)
	binary.LittleEndian.PutUint32(wixData[52:56], uint32(frameOffset))
	binary.LittleEndian.PutUint32(wixData[56:60], uint32(secondOffset))

	library, err := Open(wilData, wixData)
	if err != nil { t.Fatal(err) }
	frame, err := library.Frame(0, 0)
	if err != nil { t.Fatal(err) }
	if frame.RowStride != firstStride || len(frame.Pixels) != firstStride*2 {
		t.Fatalf("expected inferred stride %d, got stride=%d bytes=%d", firstStride, frame.RowStride, len(frame.Pixels))
	}
	if frame.Pixels[8] != 6 || frame.Pixels[12] != 10 {
		t.Fatalf("aligned second row decoded incorrectly: %v", frame.Pixels)
	}
}

func TestOpenRejectsNegativeWIXOffset(t *testing.T) {
	wilData := makeLibraryWIL(false, CurrentHeaderSize+PaletteSize)
	wixData := makeWIXForLibrary(false, -1)
	if _, err := Open(wilData, wixData); !errors.Is(err, ErrNegativeImageOffset) {
		t.Fatalf("negative WIX offset error = %v", err)
	}
}

func TestOpenFileReadsFramesLazily(t *testing.T) {
	for _, legacy := range []bool{true, false} {
		headerSize := CurrentHeaderSize
		if legacy { headerSize = LegacyHeaderSize }
		offset := int32(headerSize + PaletteSize)
		wilData := makeLibraryWIL(legacy, int(offset))
		if legacy {
			for i := headerSize; i < headerSize+4; i++ { wilData[i] = 0 }
		}
		dir := t.TempDir()
		path := filepath.Join(dir, "sample.wil")
		if err := os.WriteFile(path, wilData, 0600); err != nil { t.Fatal(err) }
		library, err := OpenFile(path, makeWIXForLibrary(legacy, offset))
		if err != nil { t.Fatalf("legacy=%v: %v", legacy, err) }
		if len(library.wilData) != 0 || library.wilPath != path {
			t.Fatalf("WIL payload should stay file-backed: %+v", library)
		}
		frame, err := library.Frame(0, 0)
		if err != nil { t.Fatalf("legacy=%v frame: %v", legacy, err) }
		if frame.Width != 2 || frame.Height != 2 || len(frame.Pixels) != 4 || frame.Pixels[3] != 4 {
			t.Fatalf("legacy=%v unexpected frame: %+v", legacy, frame)
		}
	}
}

func TestOpenRejectsWILISignatureWithSpecificError(t *testing.T) {
	data := []byte("WILI" + string(make([]byte, 80)))
	_, err := Open(data, makeWIXForLibrary(false, 1084))
	if !errors.Is(err, ErrUnsupportedWILVariant) {
		t.Fatalf("WILI error = %v", err)
	}
}

func TestOpenFileRejectsWILIWithPathBeforeStandardHeaderChecks(t *testing.T) {
    dir := t.TempDir()
    path := filepath.Join(dir, "Hum.wil")
    if err := os.WriteFile(path, []byte("WILI"), 0600); err != nil { t.Fatal(err) }
    _, err := OpenFile(path, nil)
    if !errors.Is(err, ErrUnsupportedWILVariant) {
        t.Fatalf("WILI error = %v", err)
    }
    if !strings.Contains(err.Error(), "Hum.wil") || !strings.Contains(err.Error(), "WILI") || !strings.Contains(err.Error(), "separate WILI parser") {
        t.Fatalf("missing filename/signature/module guidance: %v", err)
    }
}
