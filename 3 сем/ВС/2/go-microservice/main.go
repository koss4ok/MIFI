package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"strconv"
	"syscall"
	"time"

	"github.com/gorilla/mux"
	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/promhttp"
	"go-microservice/handlers"
	"go-microservice/metrics"
	"go-microservice/services"
	"go-microservice/utils"
	"golang.org/x/time/rate"
)

func env(name, fallback string) string {
	if v := os.Getenv(name); v != "" {
		return v
	}
	return fallback
}

func newHandler(users *services.UserService, events *utils.Events, store *services.IntegrationService, limiter *rate.Limiter, reg *prometheus.Registry) http.Handler {
	router := mux.NewRouter()
	h := &handlers.UserHandler{Users: users, Events: events}
	i := &handlers.IntegrationHandler{Store: store, Users: users, Events: events}
	router.HandleFunc("/api/users", h.List).Methods(http.MethodGet)
	router.HandleFunc("/api/users", h.Create).Methods(http.MethodPost)
	router.HandleFunc("/api/users/{id}", h.Get).Methods(http.MethodGet)
	router.HandleFunc("/api/users/{id}", h.Update).Methods(http.MethodPut)
	router.HandleFunc("/api/users/{id}", h.Delete).Methods(http.MethodDelete)
	router.HandleFunc("/api/backups/users", i.Backup).Methods(http.MethodPost)
	router.HandleFunc("/api/backups/users", i.ReadBackup).Methods(http.MethodGet)
	// A separate path-only router ensures metrics never use unbounded raw URLs.
	paths := mux.NewRouter()
	paths.HandleFunc("/api/users", h.List)
	paths.HandleFunc("/api/users/{id}", h.Get)
	paths.HandleFunc("/api/backups/users", i.ReadBackup)
	api := metrics.New(reg).Middleware(paths, utils.RateLimit(limiter, router))
	root := http.NewServeMux()
	root.Handle("/metrics", promhttp.HandlerFor(reg, promhttp.HandlerOpts{}))
	root.Handle("/", api)
	return root
}

func main() {
	events := utils.NewEvents(1024)
	users := services.NewUserService()
	var store *services.IntegrationService
	if endpoint := os.Getenv("S3_ENDPOINT"); endpoint != "" {
		secure, err := strconv.ParseBool(env("S3_SECURE", "false"))
		if err != nil {
			log.Fatal(err)
		}
		store, err = services.NewIntegrationService(endpoint, os.Getenv("S3_ACCESS_KEY"), os.Getenv("S3_SECRET_KEY"), env("S3_BUCKET", "users-backup"), secure)
		if err != nil {
			log.Fatal(err)
		}
	}
	reg := prometheus.NewRegistry()
	server := &http.Server{Addr: env("ADDR", ":8080"), Handler: newHandler(users, events, store, rate.NewLimiter(1000, 5000), reg), ReadHeaderTimeout: 5 * time.Second, ReadTimeout: 15 * time.Second, WriteTimeout: 30 * time.Second, IdleTimeout: 60 * time.Second}
	go func() {
		log.Printf("listening on %s", server.Addr)
		if err := server.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Fatal(err)
		}
	}()
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	<-ctx.Done()
	stop()
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	if err := server.Shutdown(shutdownCtx); err != nil {
		log.Printf("graceful shutdown: %v", err)
		// Active handlers may still be using the event queue; exit without closing it.
		return
	}
	events.Close()
}
