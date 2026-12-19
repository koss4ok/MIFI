package services

import (
	"errors"
	"net/mail"
	"sort"
	"strings"
	"sync"

	"go-microservice/models"
)

var ErrInvalidUser = errors.New("name and a valid email are required")

type UserService struct {
	mu     sync.RWMutex
	nextID int
	users  map[int]models.User
}

func NewUserService() *UserService {
	return &UserService{nextID: 1, users: make(map[int]models.User)}
}

func validate(u *models.User) error {
	u.Name = strings.TrimSpace(u.Name)
	u.Email = strings.TrimSpace(u.Email)
	addr, err := mail.ParseAddress(u.Email)
	if u.Name == "" || len(u.Name) > 200 || len(u.Email) > 254 || err != nil || addr.Address != u.Email || !strings.Contains(u.Email, "@") {
		return ErrInvalidUser
	}
	return nil
}

func (s *UserService) List() []models.User {
	s.mu.RLock()
	users := make([]models.User, 0, len(s.users))
	for _, u := range s.users {
		users = append(users, u)
	}
	s.mu.RUnlock()
	sort.Slice(users, func(i, j int) bool { return users[i].ID < users[j].ID })
	return users
}

func (s *UserService) Get(id int) (models.User, bool) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	u, ok := s.users[id]
	return u, ok
}

func (s *UserService) Create(u models.User) (models.User, error) {
	if err := validate(&u); err != nil {
		return models.User{}, err
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	u.ID = s.nextID
	s.nextID++
	s.users[u.ID] = u
	return u, nil
}

func (s *UserService) Update(id int, u models.User) (models.User, bool, error) {
	if err := validate(&u); err != nil {
		return models.User{}, false, err
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	if _, ok := s.users[id]; !ok {
		return models.User{}, false, nil
	}
	u.ID = id
	s.users[id] = u
	return u, true, nil
}

func (s *UserService) Delete(id int) bool {
	s.mu.Lock()
	defer s.mu.Unlock()
	if _, ok := s.users[id]; !ok {
		return false
	}
	delete(s.users, id)
	return true
}
