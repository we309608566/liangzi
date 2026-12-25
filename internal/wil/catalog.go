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
// Invalid or incomplete pairs are reported in diagnostics and do not prevent
// later pairs from being loaded.
func ScanDirectory(dir string) ([]LibraryEntry, []string, error) {
	entries, err := os.ReadDir(dir)
	if err != nil {
		return nil, nil, err
	}
	sort.Slice(entries, func(i, j int) bool {
		return strings.ToLower(entries[i].Name()) < strings.ToLower(entries[j].Name())
	})

	var libraries []LibraryEntry
	var diagnostics []string
	for _, entry := range entries {
		if entry.IsDir() || !strings.EqualFold(filepath.Ext(entry.Name()), ".wil") {
			continue
		}
		wilPath := filepath.Join(dir, entry.Name())
		base := strings.TrimSuffix(entry.Name(), filepath.Ext(entry.Name()))
		wixPath := filepath.Join(dir, base+".wix")
		wilData, readErr := os.ReadFile(wilPath)
		if readErr != nil {
			diagnostics = append(diagnostics, fmt.Sprintf("%s: read WIL: %v", entry.Name(), readErr))
			continue
		}
		wixData, readErr := os.ReadFile(wixPath)
		if readErr != nil {
			diagnostics = append(diagnostics, fmt.Sprintf("%s: companion WIX unavailable: %v", entry.Name(), readErr))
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
