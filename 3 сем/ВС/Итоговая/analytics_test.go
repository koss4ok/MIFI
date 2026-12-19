package main

import (
	"math"
	"testing"
)

func TestWindowAndAnomaly(t *testing.T) {
	var w window
	for i := 0; i < 50; i++ {
		w.observe(50)
	}
	r := w.observe(90)
	if !r.Anomaly || r.Prediction != 50 || r.Samples != 50 {
		t.Fatalf("unexpected result: %+v", r)
	}
	for i := 0; i < 50; i++ {
		w.observe(60)
	}
	if got := w.observe(60); math.Abs(got.Prediction-60) > 1e-8 || got.Anomaly {
		t.Fatalf("window eviction failed: %+v", got)
	}
}

func TestSyntheticQuality(t *testing.T) {
	var w window
	const n = 1000
	var normal, falsePositives, predicted, correct, spikes, detected int
	for i := 0; i < n; i++ {
		v := 50 + 3*math.Sin(float64(i)*0.13)
		spike := i >= 50 && i%100 == 0
		if spike {
			v = 90
			spikes++
		}
		r := w.observe(v)
		if i >= 50 && !spike {
			normal++
			if r.Anomaly {
				falsePositives++
			}
			predicted++
			if math.Abs(r.Prediction-v) <= v*0.10 {
				correct++
			}
		}
		if spike && r.Anomaly {
			detected++
		}
	}
	t.Logf("10%%-tolerance accuracy %.2f%% (%d/%d); false positives %.2f%% (%d/%d); spikes detected %d/%d",
		100*float64(correct)/float64(predicted), correct, predicted,
		100*float64(falsePositives)/float64(normal), falsePositives, normal, detected, spikes)
	if float64(correct)/float64(predicted) < .7 || float64(falsePositives)/float64(normal) >= .1 || detected != spikes {
		t.Fatal("synthetic quality targets not met")
	}
}

func BenchmarkObserve(b *testing.B) {
	var w window
	for i := 0; i < 50; i++ {
		w.observe(50 + float64(i%5))
	}
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		w.observe(50 + float64(i%5))
	}
}

func TestOptimizedAgainstReference(t *testing.T) {
	var w window
	var history []float64
	for i := 0; i < 20000; i++ {
		value := 50 + 10*math.Sin(float64(i)*0.15)
		got := w.observe(value)
		if len(history) >= 10 {
			var sum, sq float64
			for _, x := range history {
				sum += x
			}
			mean := sum / float64(len(history))
			for _, x := range history {
				sq += (x - mean) * (x - mean)
			}
			z := (value - mean) / math.Sqrt(sq/float64(len(history)))
			if math.Abs(got.Prediction-mean) > 1e-7 || math.Abs(got.ZScore-z) > 1e-6 || got.Anomaly != (math.Abs(z) > 2) {
				t.Fatalf("iteration %d got %+v, mean=%v z=%v", i, got, mean, z)
			}
		}
		history = append(history, value)
		if len(history) > windowSize {
			history = history[1:]
		}
	}
}
