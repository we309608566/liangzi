package binio

import (
	"bytes"
	"errors"
	"io"
	"testing"
)

func testReader(t *testing.T, data []byte) *Reader {
	t.Helper()
	reader, err := NewReader(bytes.NewReader(data), int64(len(data)))
	if err != nil {
		t.Fatal(err)
	}
	return reader
}

func TestReadAtAndLittleEndian(t *testing.T) {
	r := testReader(t, []byte{0x34, 0x12, 0x78, 0x56, 0x34, 0x12})
	u16, err := r.Uint16LE(0)
	if err != nil || u16 != 0x1234 {
		t.Fatalf("Uint16LE = %#x, %v", u16, err)
	}
	u32, err := r.Uint32LE(2)
	if err != nil || u32 != 0x12345678 {
		t.Fatalf("Uint32LE = %#x, %v", u32, err)
	}
}

func TestReadAtRejectsInvalidRanges(t *testing.T) {
	r := testReader(t, []byte{1, 2, 3})
	cases := []struct {
		offset int64
		length int
	}{
		{-1, 1},
		{0, -1},
		{2, 2},
		{4, 0},
	}
	for _, tc := range cases {
		if _, err := r.ReadAt(tc.offset, tc.length); !errors.Is(err, ErrOutOfBounds) {
			t.Errorf("ReadAt(%d, %d) error = %v, want ErrOutOfBounds", tc.offset, tc.length, err)
		}
	}
}

func TestReadAtAllowsEmptyReadAtEnd(t *testing.T) {
	r := testReader(t, []byte{1, 2, 3})
	got, err := r.ReadAt(3, 0)
	if err != nil || len(got) != 0 {
		t.Fatalf("ReadAt empty = %v, %v", got, err)
	}
}

func TestNewReaderRejectsInvalidInput(t *testing.T) {
	if _, err := NewReader(nil, 0); !errors.Is(err, ErrInvalidSize) {
		t.Fatalf("nil source error = %v", err)
	}
	if _, err := NewReader(bytes.NewReader(nil), -1); !errors.Is(err, ErrInvalidSize) {
		t.Fatalf("negative size error = %v", err)
	}
}

type shortReaderAt struct{}

func (shortReaderAt) ReadAt(p []byte, off int64) (int, error) {
	return 0, io.EOF
}

func TestReadAtReportsUnexpectedEOF(t *testing.T) {
	r, err := NewReader(shortReaderAt{}, 8)
	if err != nil {
		t.Fatal(err)
	}
	if _, err := r.ReadAt(0, 4); !errors.Is(err, io.ErrUnexpectedEOF) {
		t.Fatalf("ReadAt error = %v, want ErrUnexpectedEOF", err)
	}
}
