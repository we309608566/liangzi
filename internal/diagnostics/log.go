package diagnostics

import (
	"fmt"
	"io"
	"log"
	"os"
	"sync"
)

var (
	mu     sync.Mutex
	logger = log.New(os.Stderr, "[wiltester] ", log.LstdFlags|log.Lmicroseconds)
)

func SetOutput(w io.Writer) {
	mu.Lock()
	defer mu.Unlock()
	if w == nil {
		w = io.Discard
	}
	logger.SetOutput(w)
}

func Info(format string, args ...any) {
	mu.Lock()
	defer mu.Unlock()
	logger.Printf("INFO "+format, args...)
}

func Error(format string, args ...any) {
	mu.Lock()
	defer mu.Unlock()
	logger.Printf("ERROR "+format, args...)
}

func FormatError(scope string, err error) string {
	if err == nil {
		return fmt.Sprintf("%s: no error", scope)
	}
	return fmt.Sprintf("%s: %v", scope, err)
}
