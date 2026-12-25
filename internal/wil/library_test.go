package wil

import (
	"encoding/binary"
	"errors"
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
	frameHeaderSize := 12
	if legacy { headerSize = LegacyHeaderSize; frameHeaderSize = 8 }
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
		frameHeaderSize := 12
		if legacy { headerSize = LegacyHeaderSize; frameHeaderSize = 8 }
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

func TestOpenRejectsNegativeWIXOffset(t *testing.T) {
	wilData := makeLibraryWIL(false, CurrentHeaderSize+PaletteSize)
	wixData := makeWIXForLibrary(false, -1)
	if _, err := Open(wilData, wixData); !errors.Is(err, ErrNegativeImageOffset) {
		t.Fatalf("negative WIX offset error = %v", err)
	}
}
