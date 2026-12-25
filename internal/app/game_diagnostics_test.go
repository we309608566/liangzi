package app

import "testing"

func TestFirstWILIDiagnosticPromotesFilenameAndParserRequirement(t *testing.T) {
	notes := []string{
		"/storage/emulated/0/mir2/data/Hum.wil: invalid WIL/WIX pair: /storage/emulated/0/mir2/data/Hum.wil: detected signature WILI: unsupported WILI format; needs a separate WILI parser",
		"/storage/emulated/0/mir2/data/Other.wil: companion WIX not found",
	}
	got := firstWILIDiagnostic(notes)
	want := "WILI signature in Hum.wil; separate WILI parser required"
	if got != want {
		t.Fatalf("firstWILIDiagnostic() = %q, want %q", got, want)
	}
}

func TestFirstWILIDiagnosticReturnsEmptyWithoutWILI(t *testing.T) {
	if got := firstWILIDiagnostic([]string{"/assets/Other.wil: companion WIX not found"}); got != "" {
		t.Fatalf("firstWILIDiagnostic() = %q, want empty", got)
	}
}
