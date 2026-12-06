package main

import (
	"fmt"
	"os"
	"sync"
	"time"

	"github.com/dop251/goja"
)

// Engine runs effects.js (the same file the settings page uses) inside an embedded JS runtime.
type Engine struct {
	mu      sync.Mutex
	path    string
	mod     time.Time
	vm      *goja.Runtime
	frame   goja.Callable
	key     goja.Callable
	sideFor goja.Callable
	LastErr string
}

func NewEngine(path string) (*Engine, error) {
	e := &Engine{path: path}
	return e, e.load()
}

func (e *Engine) load() error {
	st, err := os.Stat(e.path)
	if err != nil {
		return err
	}
	src, err := os.ReadFile(e.path)
	if err != nil {
		return err
	}
	vm := goja.New()
	if _, err := vm.RunScript("effects.js", string(src)); err != nil {
		return fmt.Errorf("effects.js: %w", err)
	}
	get := func(name string) (goja.Callable, error) {
		f, ok := goja.AssertFunction(vm.Get(name))
		if !ok {
			return nil, fmt.Errorf("effects.js: %s() is missing", name)
		}
		return f, nil
	}
	frame, err := get("pulseFrame")
	if err != nil {
		return err
	}
	key, err := get("pulseKey")
	if err != nil {
		return err
	}
	side, err := get("pulseSideFor")
	if err != nil {
		return err
	}
	// smoke test so a broken edit never replaces a working engine
	if _, err := frame(goja.Undefined(), vm.ToValue(0.0), vm.ToValue(map[string]any{"fx": "rainbowWave"})); err != nil {
		return fmt.Errorf("effects.js: %w", err)
	}
	e.mu.Lock()
	e.vm, e.frame, e.key, e.sideFor, e.mod, e.LastErr = vm, frame, key, side, st.ModTime(), ""
	e.mu.Unlock()
	return nil
}

// ReloadIfChanged reloads effects.js after an edit; on error the old engine keeps running.
func (e *Engine) ReloadIfChanged() (bool, error) {
	st, err := os.Stat(e.path)
	if err != nil || !st.ModTime().After(e.mod) {
		return false, nil
	}
	if err := e.load(); err != nil {
		e.mu.Lock()
		e.mod, e.LastErr = st.ModTime(), err.Error()
		e.mu.Unlock()
		return false, err
	}
	return true, nil
}

func toBytes(v goja.Value) []byte {
	arr, _ := v.Export().([]any)
	out := make([]byte, len(arr))
	for i, x := range arr {
		switch n := x.(type) {
		case int64:
			out[i] = byte(n)
		case float64:
			out[i] = byte(n)
		}
	}
	return out
}

// Frame returns key colors (3 bytes per key) and mouse colors (6 bytes).
func (e *Engine) Frame(dt float64, cfg map[string]any) (keys, mouse []byte, err error) {
	e.mu.Lock()
	defer e.mu.Unlock()
	res, err := e.frame(goja.Undefined(), e.vm.ToValue(dt), e.vm.ToValue(cfg))
	if err != nil {
		return nil, nil, err
	}
	o := res.ToObject(e.vm)
	return toBytes(o.Get("keys")), toBytes(o.Get("mouse")), nil
}

func (e *Engine) Key(code string) {
	e.mu.Lock()
	defer e.mu.Unlock()
	e.key(goja.Undefined(), e.vm.ToValue(code))
}

type SideAuto struct {
	Mode  int
	Mix   bool
	Color string
}

func (e *Engine) SideFor(cfg map[string]any) (SideAuto, error) {
	e.mu.Lock()
	defer e.mu.Unlock()
	res, err := e.sideFor(goja.Undefined(), e.vm.ToValue(cfg))
	if err != nil {
		return SideAuto{}, err
	}
	o := res.ToObject(e.vm)
	return SideAuto{Mode: int(o.Get("mode").ToInteger()), Mix: o.Get("mix").ToBoolean(), Color: o.Get("color").String()}, nil
}
