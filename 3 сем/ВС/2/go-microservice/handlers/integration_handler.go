package handlers

import (
	"fmt"
	"net/http"

	"go-microservice/services"
	"go-microservice/utils"
)

type IntegrationHandler struct {
	Store  *services.IntegrationService
	Users  *services.UserService
	Events *utils.Events
}

func (h *IntegrationHandler) Backup(w http.ResponseWriter, r *http.Request) {
	if h.Store == nil {
		http.Error(w, "S3 is not configured", http.StatusServiceUnavailable)
		return
	}
	if err := h.Store.Backup(r.Context(), h.Users); err != nil {
		h.Events.Send(fmt.Sprintf("error backup: %v", err))
		http.Error(w, "backup failed", http.StatusBadGateway)
		return
	}
	h.Events.Send("audit action=BACKUP")
	writeJSON(w, http.StatusOK, map[string]string{"object": "users.json"})
}

func (h *IntegrationHandler) ReadBackup(w http.ResponseWriter, r *http.Request) {
	if h.Store == nil {
		http.Error(w, "S3 is not configured", http.StatusServiceUnavailable)
		return
	}
	data, err := h.Store.ReadBackup(r.Context())
	if err != nil {
		h.Events.Send(fmt.Sprintf("error reading backup: %v", err))
		http.Error(w, "backup unavailable", http.StatusBadGateway)
		return
	}
	w.Header().Set("Content-Type", "application/json")
	_, _ = w.Write(data)
}
