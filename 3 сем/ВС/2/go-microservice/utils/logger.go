package utils

import (
	"log"
	"sync"
)

// Events uses a bounded queue so a burst cannot create unbounded goroutines.
// Close must be called after HTTP handlers have stopped.
type Events struct {
	queue chan string
	wg    sync.WaitGroup
}

func NewEvents(size int) *Events {
	e := &Events{queue: make(chan string, size)}
	e.wg.Add(1)
	go func() {
		defer e.wg.Done()
		for msg := range e.queue {
			log.Print(msg)
		}
	}()
	return e
}

func (e *Events) Send(msg string) {
	select {
	case e.queue <- msg:
	default:
		// Explicitly report dropped events rather than blocking HTTP requests.
		log.Print("event queue full; event dropped")
	}
}

func (e *Events) Close() { close(e.queue); e.wg.Wait() }
