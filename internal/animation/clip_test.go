package animation

import (
	"errors"
	"testing"
	"time"
)

func testClip(t *testing.T) *Clip {
	t.Helper()
	clip, err := NewClip([]Frame{
		{SpriteIndex: 10, Duration: 100 * time.Millisecond, OffsetX: -2},
		{SpriteIndex: 11, Duration: 200 * time.Millisecond},
		{SpriteIndex: 12, Duration: 50 * time.Millisecond},
	})
	if err != nil {
		t.Fatal(err)
	}
	return clip
}

func TestNewClipValidatesFrames(t *testing.T) {
	if _, err := NewClip(nil); !errors.Is(err, ErrEmptyClip) {
		t.Fatalf("empty clip error = %v", err)
	}
	if _, err := NewClip([]Frame{{Duration: 0}}); !errors.Is(err, ErrInvalidDuration) {
		t.Fatalf("zero duration error = %v", err)
	}
	if got := testClip(t).TotalDuration(); got != 350*time.Millisecond {
		t.Fatalf("total duration = %v", got)
	}
}

func TestClipCopiesFrameInputAndOutput(t *testing.T) {
	input := []Frame{{SpriteIndex: 7, Duration: time.Second}}
	clip, err := NewClip(input)
	if err != nil {
		t.Fatal(err)
	}
	input[0].SpriteIndex = 99
	frames := clip.Frames()
	frames[0].SpriteIndex = 88
	got, _ := clipFrame(clip, 0)
	if got.SpriteIndex != 7 {
		t.Fatalf("clip frame mutated: %+v", got)
	}
}

func clipFrame(c *Clip, index int) (Frame, bool) {
	frames := c.Frames()
	if index < 0 || index >= len(frames) {
		return Frame{}, false
	}
	return frames[index], true
}

func TestLoopPlaybackWrapsAndHandlesLargeDelta(t *testing.T) {
	player, err := NewPlayer(testClip(t), Loop)
	if err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(100 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	if got := player.FrameIndex(); got != 1 {
		t.Fatalf("frame after boundary = %d, want 1", got)
	}
	if err := player.Advance(900 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	if got := player.FrameIndex(); got != 2 {
		t.Fatalf("frame after large delta = %d, want 2", got)
	}
}

func TestOncePlaybackStopsAtLastFrame(t *testing.T) {
	player, err := NewPlayer(testClip(t), Once)
	if err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(time.Second); err != nil {
		t.Fatal(err)
	}
	if !player.Finished() || player.FrameIndex() != 2 {
		t.Fatalf("once player state: frame=%d finished=%v", player.FrameIndex(), player.Finished())
	}
	if err := player.Advance(time.Second); err != nil {
		t.Fatal(err)
	}
	if player.FrameIndex() != 2 {
		t.Fatal("finished once player advanced")
	}
}

func TestResetAndNegativeDelta(t *testing.T) {
	player, err := NewPlayer(testClip(t), Once)
	if err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(2 * time.Second); err != nil {
		t.Fatal(err)
	}
	player.Reset()
	if player.FrameIndex() != 0 || player.Finished() {
		t.Fatalf("reset state: frame=%d finished=%v", player.FrameIndex(), player.Finished())
	}
	if err := player.Advance(-time.Millisecond); !errors.Is(err, ErrNegativeDelta) {
		t.Fatalf("negative delta error = %v", err)
	}
}

func TestPlayerRejectsInvalidInput(t *testing.T) {
	if _, err := NewPlayer(nil, Loop); !errors.Is(err, ErrEmptyClip) {
		t.Fatalf("nil clip error = %v", err)
	}
	if _, err := NewPlayer(testClip(t), PlaybackMode(99)); !errors.Is(err, ErrInvalidMode) {
		t.Fatalf("invalid mode error = %v", err)
	}
}
