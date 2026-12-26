package animation

import (
	"fmt"
	"math"
	"time"
)

// TrackSpec describes one independently timed animation layer.
var (
	ErrInvalidTrack = fmt.Errorf("animation track index out of range")
	ErrInvalidTrackFrame = fmt.Errorf("animation track frame index out of range")
)

// TrackSpec describes one independently timed animation layer.
type TrackSpec struct {
	Clip  *Clip
	Mode  PlaybackMode
	Speed float64
}

// MultiTrackPlayer advances each layer on its own timeline. A speed of 1
// follows the clip's authored durations; 2 plays twice as fast.
type MultiTrackPlayer struct {
	players []*Player
	speeds  []float64
}

// NewMultiTrackPlayer creates one player per layer. Layers retain independent
// frame counts, durations, playback modes, and speed multipliers.
func NewMultiTrackPlayer(specs []TrackSpec) (*MultiTrackPlayer, error) {
	if len(specs) == 0 {
		return nil, ErrEmptyClip
	}
	m := &MultiTrackPlayer{
		players: make([]*Player, len(specs)),
		speeds:  make([]float64, len(specs)),
	}
	for i, spec := range specs {
		if math.IsNaN(spec.Speed) || math.IsInf(spec.Speed, 0) || spec.Speed <= 0 {
			return nil, fmt.Errorf("track %d: speed must be finite and positive", i)
		}
		player, err := NewPlayer(spec.Clip, spec.Mode)
		if err != nil {
			return nil, fmt.Errorf("track %d: %w", i, err)
		}
		m.players[i] = player
		m.speeds[i] = spec.Speed
	}
	return m, nil
}

// Advance moves every layer independently using its own speed multiplier.
func (m *MultiTrackPlayer) Advance(delta time.Duration) error {
	if m == nil {
		return ErrEmptyClip
	}
	if delta < 0 {
		return ErrNegativeDelta
	}
	// Validate every scaled delta before mutating any player. Otherwise an
	// overflow on a later layer would leave earlier layers partially advanced.
	scaledDeltas := make([]time.Duration, len(m.players))
	for i := range m.players {
		scaled := float64(delta) * m.speeds[i]
		if math.IsInf(scaled, 0) || scaled >= float64(math.MaxInt64) {
			return fmt.Errorf("track %d: scaled animation delta overflow", i)
		}
		scaledDeltas[i] = time.Duration(scaled)
		if scaledDeltas[i] < 0 {
			return fmt.Errorf("track %d: scaled animation delta overflow", i)
		}
	}
	for i, player := range m.players {
		if err := player.Advance(scaledDeltas[i]); err != nil {
			return fmt.Errorf("track %d: %w", i, err)
		}
	}
	return nil
}

// Seek sets one layer to a frame without changing the other layer positions.
func (m *MultiTrackPlayer) Seek(trackIndex, frameIndex int) error {
	if m == nil || trackIndex < 0 || trackIndex >= len(m.players) {
		return ErrInvalidTrack
	}
	player := m.players[trackIndex]
	if frameIndex < 0 || frameIndex >= len(player.clip.frames) {
		return ErrInvalidTrackFrame
	}
	player.Reset()
	player.index = frameIndex
	return nil
}

// SeekSprite selects a sprite by its source-library index. It maps the
// source index to the selected track's timeline position.
func (m *MultiTrackPlayer) SeekSprite(trackIndex, spriteIndex int) error {
	if m == nil || trackIndex < 0 || trackIndex >= len(m.players) {
		return ErrInvalidTrack
	}
	player := m.players[trackIndex]
	for timelineIndex, frame := range player.clip.frames {
		if frame.SpriteIndex == spriteIndex {
			return m.Seek(trackIndex, timelineIndex)
		}
	}
	return ErrInvalidTrackFrame
}

// SetSpeed changes one layer's speed multiplier without resetting its frame.
func (m *MultiTrackPlayer) SetSpeed(trackIndex int, speed float64) error {
	if m == nil || trackIndex < 0 || trackIndex >= len(m.players) {
		return ErrInvalidTrack
	}
	if math.IsNaN(speed) || math.IsInf(speed, 0) || speed <= 0 {
		return fmt.Errorf("track speed must be finite and positive")
	}
	m.speeds[trackIndex] = speed
	return nil
}

// Current returns the current frame for every layer in draw order.
func (m *MultiTrackPlayer) Current() []Frame {
	if m == nil {
		return nil
	}
	frames := make([]Frame, len(m.players))
	for i, player := range m.players {
		frames[i], _ = player.Current()
	}
	return frames
}

// Reset returns every layer to its first frame.
func (m *MultiTrackPlayer) Reset() {
	if m == nil {
		return
	}
	for _, player := range m.players {
		player.Reset()
	}
}

// Finished reports true when every Once-mode layer has finished.
func (m *MultiTrackPlayer) Finished() bool {
	if m == nil || len(m.players) == 0 {
		return true
	}
	for _, player := range m.players {
		if !player.Finished() {
			return false
		}
	}
	return true
}
