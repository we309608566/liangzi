package diagnostics

import (
	"bytes"
	"strings"
	"testing"
)

func TestInfoWritesStructuredPrefix(t *testing.T) {
	var output bytes.Buffer
	SetOutput(&output)
	defer SetOutput(nil)

	Info("loaded %s", "sample.wil")
	if !strings.Contains(output.String(), "INFO loaded sample.wil") {
		t.Fatalf("unexpected diagnostic output: %q", output.String())
	}
}

func TestFormatError(t *testing.T) {
	got := FormatError("WIL", errTest)
	if got != "WIL: sample failure" {
		t.Fatalf("FormatError() = %q", got)
	}
}

type testError string

func (e testError) Error() string { return string(e) }

var errTest error = testError("sample failure")
