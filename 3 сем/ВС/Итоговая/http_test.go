package main

import (
	"context"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestAnalyzeHTTP(t *testing.T) {
	ctx, cancel := context.WithCancel(context.Background())
	defer cancel()
	jobs := make(chan job, 10)
	updates := make(chan []byte, 10)
	go runAnalytics(ctx, jobs)
	handler := analyze(jobs, updates)
	cases := []struct {
		body   string
		status int
	}{
		{`{"timestamp":"2026-01-01T00:00:00Z","cpu":50,"rps":0}`, 200},
		{`{"timestamp":"2026-01-01T00:00:00Z","cpu":101,"rps":0}`, 400},
		{`{"timestamp":"2026-01-01T00:00:00Z","rps":0}`, 400},
		{`{"timestamp":"2026-01-01T00:00:00Z","cpu":0,"rps":-1}`, 400},
		{`{"timestamp":"2026-01-01T00:00:00Z","cpu":0,"rps":0} {}`, 400},
		{`{"timestamp":"2026-01-01T00:00:00Z","cpu":0,"rps":0,"extra":1}`, 400},
	}
	for _, tc := range cases {
		rec := httptest.NewRecorder()
		handler(rec, httptest.NewRequest(http.MethodPost, "/analyze", strings.NewReader(tc.body)))
		if rec.Code != tc.status {
			t.Errorf("%s: status %d, want %d", tc.body, rec.Code, tc.status)
		}
	}
	if len(updates) != 1 {
		t.Fatalf("cache updates = %d, want 1", len(updates))
	}
}
