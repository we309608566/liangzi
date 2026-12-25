// Package animation implements format-independent sprite timing.
// It does not assume a WIL frame layout or decode image data.
package animation

import (
	"errors"
	"fmt"
	"time"
)

type PlaybackMode uint8

const (
	Loop PlaybackMode = iota
	Once
)

var (
	ErrEmptyClip       = errors.New("animation clip has no frames")
	ErrInvalidDuration = errors.New("animation frame duration must be positive")
	ErrInvalidMode     = errors.New("invalid animation playback mode")
	ErrNegativeDelta   = errors.New("animation delta must not be negative")
)

type Frame struct {
	SpriteIndex int
	Duration    time.Duration
	OffsetX     int
	OffsetY     int
}

type Clip struct {
	frames []Frame
	total  time.Duration
}

func NewClip(frames []Frame) (*Clip, error) {
	if len(frames) == 0 {
		return nil, ErrEmptyClip
	}
	copied := append([]Frame(nil), frames...)
	var total time.Duration
	for i, frame := range copied {
		if frame.Duration <= 0 {
			return nil, fmt.Errorf("frame %d: %w", i, ErrInvalidDuration)
		}
		if frame.Duration > time.Duration(1<<63-1)-total {
			return nil, fmt.Errorf("frame %d: total animation duration overflows", i)
		}
		total += frame.Duration
	}
	return &Clip{frames: copied, total: total}, nil
}

func (c *Clip) Frames() []Frame {
	if c == nil {
		return nil
	}
	return append([]Frame(nil), c.frames...)
}

func (c *Clip) TotalDuration() time.Duration {
	if c == nil {
		return 0
	}
	return c.total
}

type Player struct {
	clip       *Clip
	mode       PlaybackMode
	index      int
	frameTime  time.Duration
	finished   bool
}

func NewPlayer(clip *Clip, mode PlaybackMode) (*Player, error) {
	if clip == nil || len(clip.frames) == 0 {
		return nil, ErrEmptyClip
	}
	if mode != Loop && mode != Once {
		return nil, ErrInvalidMode
	}
	return &Player{clip: clip, mode: mode}, nil
}

func (p *Player) Reset() {
	if p == nil {
		return
	}
	p.index = 0
	p.frameTime = 0
	p.finished = false
}

func (p *Player) Current() (Frame, bool) {
	if p == nil || p.clip == nil || len(p.clip.frames) == 0 {
		return Frame{}, false
	}
	return p.clip.frames[p.index], true
}

func (p *Player) FrameIndex() int {
	if p == nil {
		return -1
	}
	return p.index
}

func (p *Player) Finished() bool {
	return p == nil || p.finished
}

func (p *Player) Advance(delta time.Duration) error {
	if p == nil || p.clip == nil {
		return ErrEmptyClip
	}
	if delta < 0 {
		return ErrNegativeDelta
	}
	if p.finished || delta == 0 {
		return nil
	}

	if p.mode == Loop {
		// Reduce very large time steps without iterating through every cycle.
		delta %= p.clip.total
	}

	for delta > 0 && !p.finished {
		remaining := p.clip.frames[p.index].Duration - p.frameTime
		if delta < remaining {
			p.frameTime += delta
			return nil
		}
		delta -= remaining
		p.frameTime = 0
		if p.index+1 < len(p.clip.frames) {
			p.index++
			continue
		}
		if p.mode == Loop {
			p.index = 0
		} else {
			p.finished = true
		}
	}
	return nil
}
