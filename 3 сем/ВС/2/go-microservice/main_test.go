package main

import (
	"encoding/json"
	"fmt"
	"net/http/httptest"
	"strings"
	"sync"
	"testing"

	"github.com/prometheus/client_golang/prometheus"
	"go-microservice/models"
	"go-microservice/services"
	"go-microservice/utils"
	"golang.org/x/time/rate"
)

func TestCRUDAndMetrics(t *testing.T) {
	events := utils.NewEvents(100)
	defer events.Close()
	h := newHandler(services.NewUserService(), events, nil, rate.NewLimiter(rate.Inf, 1000), prometheus.NewRegistry())
	request := func(method, path, body string, want int) *httptest.ResponseRecorder {
		t.Helper()
		w := httptest.NewRecorder()
		h.ServeHTTP(w, httptest.NewRequest(method, path, strings.NewReader(body)))
		if w.Code != want {
			t.Fatalf("%s %s: status %d, want %d: %s", method, path, w.Code, want, w.Body.String())
		}
		return w
	}
	request("GET", "/api/users", "", 200)
	request("POST", "/api/users", `{"name":"A","email":"bad"}`, 400)
	request("POST", "/api/users", `{"name":`, 400)
	request("POST", "/api/users", `{"name":"A","email":"a@example.com"} {}`, 400)
	w := request("POST", "/api/users", `{"id":500,"name":"A","email":"a@example.com"}`, 201)
	var u models.User
	if err := json.Unmarshal(w.Body.Bytes(), &u); err != nil || u.ID != 1 {
		t.Fatalf("invalid created user: %s, %v", w.Body.String(), err)
	}
	request("GET", "/api/users/1", "", 200)
	request("GET", "/api/users/nope", "", 400)
	request("PUT", "/api/users/1", `{"name":"B","email":"b@example.com"}`, 200)
	request("DELETE", "/api/users/1", "", 204)
	request("GET", "/api/users/1", "", 404)
	request("DELETE", "/api/users/1", "", 404)
	request("POST", "/api/backups/users", "", 503)
	w = request("GET", "/metrics", "", 200)
	for _, part := range []string{`http_requests_total`, `http_request_duration_seconds`, `endpoint="/api/users/{id}"`, `status="404"`} {
		if !strings.Contains(w.Body.String(), part) {
			t.Errorf("missing metric %s", part)
		}
	}
}

func TestRateLimit(t *testing.T) {
	events := utils.NewEvents(10)
	defer events.Close()
	h := newHandler(services.NewUserService(), events, nil, rate.NewLimiter(0, 1), prometheus.NewRegistry())
	for _, want := range []int{200, 429} {
		w := httptest.NewRecorder()
		h.ServeHTTP(w, httptest.NewRequest("GET", "/api/users", nil))
		if w.Code != want {
			t.Fatalf("got %d, want %d", w.Code, want)
		}
	}
}

func TestConcurrentUsers(t *testing.T) {
	s := services.NewUserService()
	var wg sync.WaitGroup
	for i := 0; i < 100; i++ {
		wg.Add(1)
		go func(i int) {
			defer wg.Done()
			_, err := s.Create(models.User{Name: "A", Email: fmt.Sprintf("a%d@example.com", i)})
			if err != nil {
				t.Error(err)
			}
			s.List()
		}(i)
	}
	wg.Wait()
	users := s.List()
	if len(users) != 100 {
		t.Fatalf("got %d users", len(users))
	}
	for i, u := range users {
		if u.ID != i+1 {
			t.Fatalf("unexpected ID %d", u.ID)
		}
	}
}
