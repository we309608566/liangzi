package wil

import (
	"fmt"
	"os"
	"path/filepath"
	"sort"
	"strings"
)

// LibraryEntry identifies a successfully opened WIL/WIX pair.
type LibraryEntry struct {
	Name string
	WILPath string
	WIXPath string
	Library *Library
}

// ScanDirectory discovers every paired WIL/WIX library in one directory.
// Pair matching is case-insensitive, as it is on the original Windows client.
// Invalid or incomplete pairs are reported without stopping later entries.
func ScanDirectory(dir string) ([]LibraryEntry, []string, error) {
	entries, err := os.ReadDir(dir)
	if err != nil {
		return nil, nil, err
	}
	sort.Slice(entries, func(i, j int) bool {
		return strings.ToLower(entries[i].Name()) < strings.ToLower(entries[j].Name())
	})

	wixByBase := make(map[string]string)
	for _, entry := range entries {
		if entry.IsDir() || !strings.EqualFold(filepath.Ext(entry.Name()), ".wix") {
			continue
		}
		base := strings.TrimSuffix(entry.Name(), filepath.Ext(entry.Name()))
		wixByBase[strings.ToLower(base)] = filepath.Join(dir, entry.Name())
	}

	var libraries []LibraryEntry
	var diagnostics []string
	for _, entry := range entries {
		if entry.IsDir() || !strings.EqualFold(filepath.Ext(entry.Name()), ".wil") {
			continue
		}
		base := strings.TrimSuffix(entry.Name(), filepath.Ext(entry.Name()))
		wilPath := filepath.Join(dir, entry.Name())
		wixPath, paired := wixByBase[strings.ToLower(base)]
		if !paired {
			diagnostics = append(diagnostics, fmt.Sprintf("%s: companion WIX not found", entry.Name()))
			continue
		}
		wilData, readErr := os.ReadFile(wilPath)
		if readErr != nil {
			diagnostics = append(diagnostics, fmt.Sprintf("%s: read WIL: %v", entry.Name(), readErr))
			continue
		}
		wixData, readErr := os.ReadFile(wixPath)
		if readErr != nil {
			diagnostics = append(diagnostics, fmt.Sprintf("%s: read WIX: %v", entry.Name(), readErr))
			continue
		}
		library, openErr := Open(wilData, wixData)
		if openErr != nil {
			diagnostics = append(diagnostics, fmt.Sprintf("%s: invalid WIL/WIX pair: %v", entry.Name(), openErr))
			continue
		}
		libraries = append(libraries, LibraryEntry{
			Name: entry.Name(),
			WILPath: wilPath,
			WIXPath: wixPath,
			Library: library,
		})
	}
	return libraries, diagnostics, nil
}
