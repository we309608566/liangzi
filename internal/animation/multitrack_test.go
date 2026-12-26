package animation

import (
	"testing"
	"time"
)

func makeTrackClip(t *testing.T, count int, duration time.Duration) *Clip {
	t.Helper()
	frames := make([]Frame, count)
	for i := range frames {
		frames[i] = Frame{SpriteIndex: i, Duration: duration}
	}
	clip, err := NewClip(frames)
	if err != nil {
		t.Fatal(err)
	}
	return clip
}

func TestMultiTrackPlayersAdvanceIndependently(t *testing.T) {
	slow := makeTrackClip(t, 4, 100*time.Millisecond)
	fast := makeTrackClip(t, 3, 100*time.Millisecond)
	player, err := NewMultiTrackPlayer([]TrackSpec{
		{Clip: slow, Mode: Loop, Speed: 1},
		{Clip: fast, Mode: Loop, Speed: 2},
	})
	if err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(100 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	got := player.Current()
	if len(got) != 2 || got[0].SpriteIndex != 1 || got[1].SpriteIndex != 2 {
		t.Fatalf("unexpected independent frame positions: %+v", got)
	}
}

func TestMultiTrackOnceFinishesOnlyWhenEveryTrackFinishes(t *testing.T) {
	short := makeTrackClip(t, 1, 100*time.Millisecond)
	long := makeTrackClip(t, 3, 100*time.Millisecond)
	player, err := NewMultiTrackPlayer([]TrackSpec{
		{Clip: short, Mode: Once, Speed: 1},
		{Clip: long, Mode: Once, Speed: 1},
	})
	if err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(100 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	if player.Finished() {
		t.Fatal("all tracks should not be finished yet")
	}
	if err := player.Advance(200 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	if !player.Finished() {
		t.Fatal("all Once tracks should now be finished")
	}
}

func TestMultiTrackRejectsInvalidSpeed(t *testing.T) {
	clip := makeTrackClip(t, 1, time.Millisecond)
	for _, speed := range []float64{0, -1} {
		if _, err := NewMultiTrackPlayer([]TrackSpec{{Clip: clip, Mode: Loop, Speed: speed}}); err == nil {
			t.Fatalf("expected speed %v to be rejected", speed)
		}
	}
}

func TestMultiTrackReset(t *testing.T) {
	clip := makeTrackClip(t, 3, 10*time.Millisecond)
	player, err := NewMultiTrackPlayer([]TrackSpec{{Clip: clip, Mode: Loop, Speed: 1}})
	if err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(20 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	player.Reset()
	if got := player.Current()[0].SpriteIndex; got != 0 {
		t.Fatalf("reset frame = %d, want 0", got)
	}
}

func TestMultiTrackSeekChangesOnlySelectedLayer(t *testing.T) {
	clip := makeTrackClip(t, 4, 100*time.Millisecond)
	player, err := NewMultiTrackPlayer([]TrackSpec{
		{Clip: clip, Mode: Loop, Speed: 1},
		{Clip: clip, Mode: Loop, Speed: 1},
	})
	if err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(200 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	if err := player.Seek(0, 1); err != nil {
		t.Fatal(err)
	}
	got := player.Current()
	if got[0].SpriteIndex != 1 || got[1].SpriteIndex != 2 {
		t.Fatalf("seek should affect only selected track, got %+v", got)
	}
}

func TestMultiTrackSeekSpriteUsesSourceIndex(t *testing.T) {
	clip, err := NewClip([]Frame{
		{SpriteIndex: 12, Duration: 10 * time.Millisecond},
		{SpriteIndex: 14, Duration: 10 * time.Millisecond},
		{SpriteIndex: 18, Duration: 10 * time.Millisecond},
	})
	if err != nil { t.Fatal(err) }
	player, err := NewMultiTrackPlayer([]TrackSpec{{Clip: clip, Mode: Loop, Speed: 1}})
	if err != nil { t.Fatal(err) }
	if err := player.SeekSprite(0, 18); err != nil { t.Fatal(err) }
	if got := player.Current()[0].SpriteIndex; got != 18 {
		t.Fatalf("source sprite index = %d, want 18", got)
	}
	if err := player.SeekSprite(0, 13); err == nil {
		t.Fatal("missing source sprite index must be rejected")
	}
}

func TestMultiTrackSetSpeedChangesOnlySelectedTrack(t *testing.T) {
	clip := makeTrackClip(t, 4, 100*time.Millisecond)
	player, err := NewMultiTrackPlayer([]TrackSpec{
		{Clip: clip, Mode: Loop, Speed: 1},
		{Clip: clip, Mode: Loop, Speed: 1},
	})
	if err != nil {
		t.Fatal(err)
	}
	if err := player.SetSpeed(1, 2); err != nil {
		t.Fatal(err)
	}
	if err := player.Advance(100 * time.Millisecond); err != nil {
		t.Fatal(err)
	}
	got := player.Current()
	if got[0].SpriteIndex != 1 || got[1].SpriteIndex != 2 {
		t.Fatalf("per-track speed mismatch: %+v", got)
	}
	if err := player.SetSpeed(0, 0); err == nil {
		t.Fatal("zero speed must be rejected")
	}
}

func TestMultiTrackAdvanceOverflowDoesNotPartiallyAdvanceEarlierTracks(t *testing.T) {
	clip := makeTrackClip(t, 2, time.Second)
	player, err := NewMultiTrackPlayer([]TrackSpec{
		{Clip: clip, Mode: Once, Speed: 1},
		{Clip: clip, Mode: Once, Speed: 2},
	})
	if err != nil {
		t.Fatal(err)
	}

	if err := player.Advance(time.Duration(1<<63 - 1)); err == nil {
		t.Fatal("expected scaled delta overflow")
	}
	if player.players[0].Finished() || player.players[0].FrameIndex() != 0 {
		t.Fatal("first track was mutated even though a later track overflowed")
	}
	if player.players[1].Finished() || player.players[1].FrameIndex() != 0 {
		t.Fatal("overflowing track should remain unchanged")
	}
}
