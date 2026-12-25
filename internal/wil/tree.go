package wil

import (
	"io/fs"
	"os"
	"path/filepath"
	"sort"
	"strings"
)

// ScanTree recursively discovers paired WIL/WIX libraries beneath root.
// Results are sorted by relative WIL path for stable catalog ordering.
func ScanTree(root string) ([]LibraryEntry, []string, error) {
	var wilPaths []string
	var diagnostics []string
	err := filepath.WalkDir(root, func(path string, entry fs.DirEntry, walkErr error) error {
		if walkErr != nil {
			if filepath.Clean(path) == filepath.Clean(root) {
				return walkErr
			}
			diagnostics = append(diagnostics, path+": cannot scan: "+walkErr.Error())
			if entry != nil && entry.IsDir() {
				return filepath.SkipDir
			}
			return nil
		}
		if entry == nil || entry.IsDir() || !strings.EqualFold(filepath.Ext(path), ".wil") {
			return nil
		}
		wilPaths = append(wilPaths, path)
		return nil
	})
	if err != nil {
		return nil, diagnostics, err
	}
	sort.Slice(wilPaths, func(i, j int) bool {
		ri, _ := filepath.Rel(root, wilPaths[i])
		rj, _ := filepath.Rel(root, wilPaths[j])
		return ri < rj
	})

	var libraries []LibraryEntry
	for _, wilPath := range wilPaths {
		base := wilPath[:len(wilPath)-len(filepath.Ext(wilPath))]
		wixPath, found := findCompanionWIX(base)
		if !found {
			diagnostics = append(diagnostics, wilPath+": companion WIX not found")
			continue
		}
		wilData, readErr := os.ReadFile(wilPath)
		if readErr != nil {
			diagnostics = append(diagnostics, wilPath+": read WIL: "+readErr.Error())
			continue
		}
		wixData, readErr := os.ReadFile(wixPath)
		if readErr != nil {
			diagnostics = append(diagnostics, wixPath+": read WIX: "+readErr.Error())
			continue
		}
		library, openErr := Open(wilData, wixData)
		if openErr != nil {
			diagnostics = append(diagnostics, wilPath+": invalid WIL/WIX pair: "+openErr.Error())
			continue
		}
		libraries = append(libraries, LibraryEntry{
			Name: filepath.Base(wilPath),
			WILPath: wilPath,
			WIXPath: wixPath,
			Library: library,
		})
	}
	return libraries, diagnostics, nil
}

func findCompanionWIX(base string) (string, bool) {
	dir := filepath.Dir(base)
	target := strings.ToLower(filepath.Base(base)+".wix")
	entries, err := os.ReadDir(dir)
	if err != nil {
		return "", false
	}
	for _, entry := range entries {
		if !entry.IsDir() && strings.ToLower(entry.Name()) == target {
			return filepath.Join(dir, entry.Name()), true
		}
	}
	return "", false
}
