package wil

import (
	"os"
	"path/filepath"
	"testing"
)

func TestScanDirectoryLoadsEveryPairedLibraryAndReportsFailures(t *testing.T) {
	dir := t.TempDir()
	offset := int32(CurrentHeaderSize + PaletteSize)
	validWIL := makeLibraryWIL(false, int(offset))
	validWIX := makeWIXForLibrary(false, offset)
	if err := os.WriteFile(filepath.Join(dir, "Hero.WIL"), validWIL, 0600); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(dir, "hero.WIX"), validWIX, 0600); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(dir, "broken.wil"), []byte("not a WIL file"), 0600); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(dir, "orphan.WIL"), validWIL, 0600); err != nil {
		t.Fatal(err)
	}

	libraries, diagnostics, err := ScanDirectory(dir)
	if err != nil {
		t.Fatal(err)
	}
	if len(libraries) != 1 {
		t.Fatalf("loaded libraries = %d, want 1; diagnostics: %v", len(libraries), diagnostics)
	}
	if libraries[0].Name != "Hero.WIL" || libraries[0].Library == nil {
		t.Fatalf("unexpected library entry: %+v", libraries[0])
	}
	if len(diagnostics) != 2 {
		t.Fatalf("diagnostics = %v, want broken and orphan pair reports", diagnostics)
	}
}

func TestScanDirectoryReportsMissingDirectory(t *testing.T) {
	if _, _, err := ScanDirectory(filepath.Join(t.TempDir(), "missing")); err == nil {
		t.Fatal("expected directory read error")
	}
}

func TestScanTreeFindsNestedLibraries(t *testing.T) {
	root := t.TempDir()
	dir := filepath.Join(root, "nested", "creatures")
	if err := os.MkdirAll(dir, 0700); err != nil {
		t.Fatal(err)
	}
	offset := int32(CurrentHeaderSize + PaletteSize)
	if err := os.WriteFile(filepath.Join(dir, "Monster.WIL"), makeLibraryWIL(false, int(offset)), 0600); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(dir, "monster.wix"), makeWIXForLibrary(false, offset), 0600); err != nil {
		t.Fatal(err)
	}
	libraries, diagnostics, err := ScanTree(root)
	if err != nil {
		t.Fatal(err)
	}
	if len(libraries) != 1 || len(diagnostics) != 0 {
		t.Fatalf("libraries=%d diagnostics=%v", len(libraries), diagnostics)
	}
	if libraries[0].WILPath != filepath.Join(dir, "Monster.WIL") {
		t.Fatalf("unexpected nested path: %s", libraries[0].WILPath)
	}
}
