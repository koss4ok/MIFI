package main

import "math"

const windowSize = 50

// window deliberately computes statistics from the full window. Later
// optimization can be measured against this simple, readable baseline.
type window struct {
	values [windowSize]float64
	count  int
	next   int
}

type result struct {
	Prediction float64 `json:"prediction"`
	ZScore     float64 `json:"z_score"`
	Anomaly    bool    `json:"anomaly"`
	Samples    int     `json:"samples"`
}

// observe predicts and checks the current sample against prior observations,
// then incorporates it. This avoids contaminating the anomaly baseline.
func (w *window) observe(value float64) result {
	r := result{Samples: w.count}
	if w.count > 0 {
		var sum float64
		for i := 0; i < w.count; i++ {
			sum += w.values[i]
		}
		r.Prediction = sum / float64(w.count)
		var variance float64
		for i := 0; i < w.count; i++ {
			d := w.values[i] - r.Prediction
			variance += d * d
		}
		std := math.Sqrt(variance / float64(w.count))
		if w.count >= 10 {
			if std > 1e-9 {
				r.ZScore = (value - r.Prediction) / std
				r.Anomaly = math.Abs(r.ZScore) > 2
			} else if math.Abs(value-r.Prediction) > 1e-9 {
				// A constant baseline has zero variance; use a finite sentinel.
				r.ZScore = math.Copysign(100, value-r.Prediction)
				r.Anomaly = true
			}
		}
	}
	w.values[w.next] = value
	w.next = (w.next + 1) % windowSize
	if w.count < windowSize {
		w.count++
	}
	return r
}
