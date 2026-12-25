// Package binio provides bounds-checked primitives for binary asset readers.
// It deliberately does not define any WIX, WIL, or PAL file layout.
package binio

import (
	"encoding/binary"
	"errors"
	"fmt"
	"io"
)

var (
	ErrOutOfBounds = errors.New("binary read out of bounds")
	ErrInvalidSize = errors.New("invalid binary reader size")
)

type Reader struct {
	source io.ReaderAt
	size   int64
}

func NewReader(source io.ReaderAt, size int64) (*Reader, error) {
	if source == nil || size < 0 {
		return nil, ErrInvalidSize
	}
	return &Reader{source: source, size: size}, nil
}

func (r *Reader) Size() int64 {
	return r.size
}

func (r *Reader) ReadAt(offset int64, length int) ([]byte, error) {
	if r == nil || r.source == nil || offset < 0 || length < 0 {
		return nil, ErrOutOfBounds
	}
	if offset > r.size || int64(length) > r.size-offset {
		return nil, fmt.Errorf("%w: offset=%d length=%d size=%d", ErrOutOfBounds, offset, length, r.size)
	}
	data := make([]byte, length)
	if length == 0 {
		return data, nil
	}
	n, err := r.source.ReadAt(data, offset)
	if n != length {
		if err == nil || errors.Is(err, io.EOF) {
			return nil, fmt.Errorf("read binary data at %d: %w", offset, io.ErrUnexpectedEOF)
		}
		return nil, fmt.Errorf("read binary data at %d: %w", offset, err)
	}
	if err != nil && !errors.Is(err, io.EOF) {
		return nil, fmt.Errorf("read binary data at %d: %w", offset, err)
	}
	return data, nil
}

func (r *Reader) Uint16LE(offset int64) (uint16, error) {
	data, err := r.ReadAt(offset, 2)
	if err != nil {
		return 0, err
	}
	return binary.LittleEndian.Uint16(data), nil
}

func (r *Reader) Uint32LE(offset int64) (uint32, error) {
	data, err := r.ReadAt(offset, 4)
	if err != nil {
		return 0, err
	}
	return binary.LittleEndian.Uint32(data), nil
}

func (r *Reader) Int32LE(offset int64) (int32, error) {
	value, err := r.Uint32LE(offset)
	return int32(value), err
}
