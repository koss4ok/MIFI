// Command load generates open-loop HTTP traffic at an intended rate.
package main

import (
	"bytes"
	"encoding/json"
	"flag"
	"fmt"
	"io"
	"math"
	"net/http"
	"os"
	"sort"
	"sync"
	"sync/atomic"
	"time"
)

type response struct {
	Result struct {
		Anomaly bool `json:"anomaly"`
	} `json:"result"`
}

func main() {
	url := flag.String("url", "http://localhost:8080/analyze", "endpoint")
	rate := flag.Int("rate", 500, "target requests per second")
	duration := flag.Duration("duration", 5*time.Minute, "offered-load duration")
	workers := flag.Int("workers", 100, "concurrent workers")
	flag.Parse()
	if *rate <= 0 || *duration <= 0 || *workers <= 0 {
		fmt.Fprintln(os.Stderr, "rate, duration and workers must be positive")
		os.Exit(2)
	}
	client := &http.Client{Timeout: 5 * time.Second, Transport: &http.Transport{MaxIdleConns: *workers, MaxIdleConnsPerHost: *workers}}
	jobs := make(chan int, 10000)
	var wg sync.WaitGroup
	var ok, failed, anomalies, dropped atomic.Int64
	var mu sync.Mutex
	latencies := make([]float64, 0, int(duration.Seconds())**rate)
	for i := 0; i < *workers; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			for n := range jobs {
				cpu := 50 + 3*math.Sin(float64(n)*0.13)
				if n%500 == 0 {
					cpu = 90
				}
				body := fmt.Sprintf(`{"timestamp":"2026-01-01T00:00:00Z","cpu":%.4f,"rps":%d}`, cpu, *rate)
				start := time.Now()
				resp, err := client.Post(*url, "application/json", bytes.NewBufferString(body))
				elapsed := float64(time.Since(start).Microseconds()) / 1000
				if err != nil {
					failed.Add(1)
					continue
				}
				data, err := io.ReadAll(resp.Body)
				resp.Body.Close()
				if err != nil || resp.StatusCode != http.StatusOK {
					failed.Add(1)
					continue
				}
				var parsed response
				if json.Unmarshal(data, &parsed) != nil {
					failed.Add(1)
					continue
				}
				if parsed.Result.Anomaly {
					anomalies.Add(1)
				}
				ok.Add(1)
				mu.Lock()
				latencies = append(latencies, elapsed)
				mu.Unlock()
			}
		}()
	}
	start := time.Now()
	end := start.Add(*duration)
	ticker := time.NewTicker(10 * time.Millisecond)
	defer ticker.Stop()
	nextReport := start.Add(10 * time.Second)
	scheduled := 0
	for now := range ticker.C {
		elapsed := now.Sub(start)
		if elapsed > *duration {
			elapsed = *duration
		}
		target := int(elapsed.Seconds() * float64(*rate))
		for scheduled < target {
			select {
			case jobs <- scheduled:
			default:
				dropped.Add(1)
			}
			scheduled++
		}
		if now.After(nextReport) {
			fmt.Printf("elapsed=%.0fs scheduled=%d ok=%d errors=%d dropped=%d anomalies=%d\n", elapsed.Seconds(), scheduled, ok.Load(), failed.Load(), dropped.Load(), anomalies.Load())
			nextReport = nextReport.Add(10 * time.Second)
		}
		if !now.Before(end) {
			break
		}
	}
	close(jobs)
	wg.Wait()
	total := time.Since(start).Seconds()
	sort.Float64s(latencies)
	var p50, p95, p99 float64
	if len(latencies) > 0 {
		p50 = latencies[(len(latencies)-1)*50/100]
		p95 = latencies[(len(latencies)-1)*95/100]
		p99 = latencies[(len(latencies)-1)*99/100]
	}
	fmt.Printf("target_rps=%d duration=%.1fs total_wall=%.2fs scheduled=%d ok=%d errors=%d dropped=%d achieved_rps=%.2f p50_ms=%.3f p95_ms=%.3f p99_ms=%.3f anomalies=%d\n",
		*rate, duration.Seconds(), total, scheduled, ok.Load(), failed.Load(), dropped.Load(), float64(ok.Load())/total, p50, p95, p99, anomalies.Load())
}
