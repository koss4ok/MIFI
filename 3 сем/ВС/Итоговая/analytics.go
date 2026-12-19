package main

import "math"

const windowSize = 50

// window keeps centered moments for constant-time updates on a bounded window.
type window struct {
	values [windowSize]float64
	count  int
	next   int
	mean   float64
	m2     float64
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
		r.Prediction = w.mean
		std := math.Sqrt(math.Max(0, w.m2) / float64(w.count))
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
	if w.count == windowSize {
		old := w.values[w.next]
		newMean := (float64(w.count)*w.mean - old) / float64(w.count-1)
		w.m2 -= (old - w.mean) * (old - newMean)
		w.mean = newMean
		w.count--
	}
	w.count++
	delta := value - w.mean
	w.mean += delta / float64(w.count)
	w.m2 += delta * (value - w.mean)
	if w.m2 < 0 { // clamp tiny floating-point round-off
		w.m2 = 0
	}
	w.values[w.next] = value
	w.next = (w.next + 1) % windowSize
	return r
}
