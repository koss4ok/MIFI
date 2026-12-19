package main

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"log"
	"math"
	"net/http"
	"net/http/pprof"
	"os"
	"os/signal"
	"strconv"
	"syscall"
	"time"

	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/promhttp"
	"github.com/redis/go-redis/v9"
)

type sample struct {
	Timestamp time.Time `json:"timestamp"`
	CPU       float64   `json:"cpu"`
	RPS       float64   `json:"rps"`
}

type job struct {
	sample sample
	reply  chan result
}

var (
	received    = prometheus.NewCounter(prometheus.CounterOpts{Name: "stream_samples_total", Help: "Accepted samples."})
	anomalies   = prometheus.NewCounter(prometheus.CounterOpts{Name: "stream_anomalies_total", Help: "Samples classified as anomalous."})
	cacheErrors = prometheus.NewCounter(prometheus.CounterOpts{Name: "stream_cache_errors_total", Help: "Redis write errors and dropped cache updates."})
	latency     = prometheus.NewHistogram(prometheus.HistogramOpts{Name: "stream_request_duration_seconds", Help: "Analyze endpoint latency.", Buckets: prometheus.DefBuckets})
	prediction  = prometheus.NewGauge(prometheus.GaugeOpts{Name: "stream_cpu_prediction", Help: "Most recent rolling CPU average on this replica."})
)

func init() { prometheus.MustRegister(received, anomalies, cacheErrors, latency, prediction) }

func runAnalytics(ctx context.Context, jobs <-chan job) {
	var w window
	for {
		select {
		case <-ctx.Done():
			return
		case j := <-jobs:
			r := w.observe(j.sample.CPU)
			received.Inc()
			if r.Anomaly {
				anomalies.Inc()
			}
			prediction.Set(r.Prediction)
			j.reply <- r // buffered so a disconnected client cannot block the worker
		}
	}
}

func runCache(ctx context.Context, client *redis.Client, updates <-chan []byte) {
	for {
		select {
		case <-ctx.Done():
			return
		case b := <-updates:
			c, cancel := context.WithTimeout(ctx, 200*time.Millisecond)
			err := client.Set(c, "stream:latest", b, 5*time.Minute).Err()
			cancel()
			if err != nil {
				cacheErrors.Inc()
			}
		}
	}
}

func analyze(jobs chan<- job, updates chan<- []byte) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		start := time.Now()
		defer func() { latency.Observe(time.Since(start).Seconds()) }()
		if r.Method != http.MethodPost {
			http.Error(w, "POST required", http.StatusMethodNotAllowed)
			return
		}
		var input struct {
			Timestamp *time.Time `json:"timestamp"`
			CPU       *float64   `json:"cpu"`
			RPS       *float64   `json:"rps"`
		}
		dec := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096))
		dec.DisallowUnknownFields()
		if err := dec.Decode(&input); err != nil || input.Timestamp == nil || input.CPU == nil || input.RPS == nil {
			http.Error(w, "invalid sample: timestamp, cpu (0..100), rps (>=0) required", http.StatusBadRequest)
			return
		}
		var trailing any
		if dec.Decode(&trailing) != io.EOF {
			http.Error(w, "exactly one JSON object required", http.StatusBadRequest)
			return
		}
		s := sample{Timestamp: *input.Timestamp, CPU: *input.CPU, RPS: *input.RPS}
		if s.Timestamp.IsZero() || math.IsNaN(s.CPU) || math.IsInf(s.CPU, 0) || s.CPU < 0 || s.CPU > 100 || s.RPS < 0 || math.IsInf(s.RPS, 0) || math.IsNaN(s.RPS) {
			http.Error(w, "invalid sample: timestamp, cpu (0..100), rps (>=0) required", http.StatusBadRequest)
			return
		}
		j := job{sample: s, reply: make(chan result, 1)}
		select {
		case jobs <- j:
		case <-r.Context().Done():
			return
		default:
			http.Error(w, "analytics queue full", http.StatusServiceUnavailable)
			return
		}
		var out result
		select {
		case out = <-j.reply:
		case <-r.Context().Done():
			return
		}
		b, err := json.Marshal(struct {
			Sample sample `json:"sample"`
			Result result `json:"result"`
		}{s, out})
		if err == nil {
			select {
			case updates <- b:
			default:
				cacheErrors.Inc()
			}
		}
		w.Header().Set("Content-Type", "application/json")
		w.Write(b)
	}
}

func main() {
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()
	addr := os.Getenv("REDIS_ADDR")
	if addr == "" {
		addr = "localhost:6379"
	}
	client := redis.NewClient(&redis.Options{Addr: addr, DialTimeout: time.Second, ReadTimeout: time.Second, WriteTimeout: time.Second, MaxRetries: 0})
	defer client.Close()
	jobs := make(chan job, 4096)
	updates := make(chan []byte, 4096)
	go runAnalytics(ctx, jobs)
	go runCache(ctx, client, updates)
	mux := http.NewServeMux()
	mux.HandleFunc("/analyze", analyze(jobs, updates))
	mux.Handle("/metrics", promhttp.Handler())
	mux.HandleFunc("/healthz", func(w http.ResponseWriter, _ *http.Request) { w.Write([]byte("ok\n")) })
	if enabled, _ := strconv.ParseBool(os.Getenv("ENABLE_PPROF")); enabled {
		mux.HandleFunc("/debug/pprof/", pprof.Index)
		mux.HandleFunc("/debug/pprof/cmdline", pprof.Cmdline)
		mux.HandleFunc("/debug/pprof/profile", pprof.Profile)
		mux.HandleFunc("/debug/pprof/symbol", pprof.Symbol)
		mux.HandleFunc("/debug/pprof/trace", pprof.Trace)
	}
	server := &http.Server{Addr: ":8080", Handler: mux, ReadHeaderTimeout: 5 * time.Second}
	go func() {
		<-ctx.Done()
		c, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		server.Shutdown(c)
	}()
	log.Printf("listening on :8080, Redis %s", addr)
	if err := server.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
		log.Fatal(err)
	}
}
