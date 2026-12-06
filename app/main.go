package main

// Pulse RGB background app: drives the AULA HERO 68 HE keyboard and the Logitech G502 HERO
// from effects.js, and serves the settings page on http://127.0.0.1:16969

import (
	"encoding/json"
	"errors"
	"fmt"
	"log"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

const port = 16969

var baseURL = fmt.Sprintf("http://127.0.0.1:%d/", port)

type SideCfg struct {
	Mode   int    `json:"mode"`
	Mix    bool   `json:"mix"`
	Bright int    `json:"bright"`
	Speed  int    `json:"speed"`
	Color  string `json:"color"`
	Sync   bool   `json:"sync"`
}

type Config struct {
	Enabled   bool    `json:"enabled"`
	Fx        string  `json:"fx"`
	Speed     float64 `json:"speed"`
	Bright    float64 `json:"bright"`
	Size      float64 `json:"size"`
	C1        string  `json:"c1"`
	C2        string  `json:"c2"`
	Dir       int     `json:"dir"`
	KbFps     int     `json:"kbFps"`
	SwapZones bool    `json:"swapZones"`
	Typing    bool    `json:"typing"`
	Side      SideCfg `json:"side"`
}

func defaultConfig() Config {
	return Config{Enabled: true, Fx: "rainbowWave", Speed: 1, Bright: 1, Size: 1, C1: "#7c5cff", C2: "#00e5ff", Dir: 1, KbFps: 30,
		Side: SideCfg{Mode: 1, Mix: true, Bright: 4, Speed: 2, Color: "#7c5cff", Sync: true}}
}

type App struct {
	dir     string
	mu      sync.Mutex
	cfg     Config
	cfgRev  int
	engine  *Engine
	aula    *Aula
	mouse   *G502
	lastKB  []byte
	lastMS  []byte
	status  map[string]string
	logBuf  []string
	sideKey string
	sideAt  time.Time
}

func (a *App) logf(format string, args ...any) {
	s := time.Now().Format("15:04:05 ") + fmt.Sprintf(format, args...)
	log.Println(s)
	a.mu.Lock()
	a.logBuf = append(a.logBuf, s)
	if len(a.logBuf) > 200 {
		a.logBuf = a.logBuf[len(a.logBuf)-200:]
	}
	a.mu.Unlock()
}

func (a *App) cfgPath() string { return filepath.Join(a.dir, "config.json") }

func (a *App) loadConfig() {
	a.cfg = defaultConfig()
	if b, err := os.ReadFile(a.cfgPath()); err == nil {
		json.Unmarshal(b, &a.cfg)
	}
	if a.cfg.KbFps <= 0 || a.cfg.KbFps > 60 {
		a.cfg.KbFps = 30
	}
}

func (a *App) saveConfig() {
	b, _ := json.MarshalIndent(a.cfg, "", "  ")
	os.WriteFile(a.cfgPath(), b, 0644)
}

func (a *App) cfgMap(c Config) map[string]any {
	return map[string]any{"fx": c.Fx, "speed": c.Speed, "bright": c.Bright, "size": c.Size, "c1": c.C1, "c2": c.C2, "dir": c.Dir}
}

func hexRGB(h string) [3]byte {
	h = strings.TrimPrefix(h, "#")
	if len(h) != 6 {
		return [3]byte{}
	}
	v, _ := strconv.ParseUint(h, 16, 32)
	return [3]byte{byte(v >> 16), byte(v >> 8), byte(v)}
}

/* ---------------- devices ---------------- */

func (a *App) setStatus(k, v string) {
	a.mu.Lock()
	a.status[k] = v
	a.mu.Unlock()
}

func (a *App) connectDevices() {
	if a.aula == nil {
		if info, ok := findAula(); ok {
			if d, err := hidOpen(info); err == nil {
				a.aula = &Aula{dev: d}
				a.sideKey = ""
				a.setStatus("keyboard", "متصل: "+info.Product)
				a.logf("keyboard connected: %s", info.Product)
			} else {
				a.setStatus("keyboard", "مشغول: "+err.Error())
			}
		} else {
			a.setStatus("keyboard", "غير موصول")
		}
	}
	if a.mouse == nil {
		if info, ok := findG502(); ok {
			if d, err := hidOpen(info); err == nil {
				m := &G502{dev: d}
				if err := m.Init(); err != nil {
					d.Close()
					a.setStatus("mouse", "خطأ: "+err.Error()+" (اقفل G HUB)")
					a.logf("mouse init failed: %v", err)
				} else {
					a.mouse = m
					a.setStatus("mouse", "متصل: "+info.Product)
					a.logf("mouse connected: %s (lighting zones: %d, led feature %d)", info.Product, m.Zones, m.led)
				}
			}
		} else {
			a.setStatus("mouse", "غير موصول")
		}
	}
}

func (a *App) dropAula(err error) {
	a.logf("keyboard lost: %v", err)
	a.aula.dev.Close()
	a.aula = nil
	a.setStatus("keyboard", "انفصل")
}

func (a *App) dropMouse(err error) {
	a.logf("mouse lost: %v", err)
	a.mouse.dev.Close()
	a.mouse = nil
	a.setStatus("mouse", "انفصل")
}

// release returns both devices to their own onboard lighting.
func (a *App) release() {
	if a.aula != nil {
		a.aula.LiveIdle()
	}
	if a.mouse != nil {
		a.mouse.Release()
		a.mouse.sent = [2]bool{}
	}
}

func (a *App) updateSide(c Config) {
	if a.aula == nil {
		return
	}
	s := c.Side
	if s.Sync {
		if auto, err := a.engine.SideFor(a.cfgMap(c)); err == nil {
			s.Mode, s.Mix, s.Color = auto.Mode, auto.Mix, auto.Color
		}
	}
	key := fmt.Sprintf("%d|%v|%s|%d|%d", s.Mode, s.Mix, s.Color, s.Bright, s.Speed)
	// the side setting is stored in the keyboard's memory: only write on change, at most every 1.5 s
	if key == a.sideKey || time.Since(a.sideAt) < 1500*time.Millisecond {
		return
	}
	if err := a.aula.Side(s.Mode, s.Mix, hexRGB(s.Color), s.Bright, s.Speed); err != nil {
		a.dropAula(err)
		return
	}
	a.sideKey, a.sideAt = key, time.Now()
}

/* ---------------- main loop ---------------- */

func (a *App) run() {
	tick := time.NewTicker(33 * time.Millisecond)
	defer tick.Stop()
	last := time.Now()
	var lastConnect, lastReload, lastKB, lastMS, lastMouseErr time.Time
	var mouseBusy, mouseDead atomic.Bool
	wasEnabled := false
	sideCheckAfter := time.Time{}
	lastFx := ""
	for now := range tick.C {
		dt := now.Sub(last).Seconds()
		last = now
		if now.Sub(lastConnect) > 2*time.Second {
			lastConnect = now
			a.connectDevices()
		}
		if now.Sub(lastReload) > 2*time.Second {
			lastReload = now
			if ok, err := a.engine.ReloadIfChanged(); ok {
				a.logf("effects.js reloaded")
			} else if err != nil {
				a.logf("effects.js error (still using the previous version): %v", err)
			}
		}
		a.mu.Lock()
		c := a.cfg
		a.mu.Unlock()

		if !c.Enabled {
			if wasEnabled {
				a.release()
				a.sideKey = ""
			}
			wasEnabled = false
			continue
		}
		if !wasEnabled && a.mouse != nil {
			a.mouse.HostMode()
		}
		wasEnabled = true
		if c.Typing {
			pollKeys(a.engine.Key)
		}
		keys, mouse, err := a.engine.Frame(dt, a.cfgMap(c))
		if err != nil {
			a.logf("effect error: %v", err)
			continue
		}
		a.mu.Lock()
		a.lastKB, a.lastMS = keys, mouse
		a.mu.Unlock()

		if a.aula != nil && now.Sub(lastKB) >= time.Second/time.Duration(c.KbFps) {
			lastKB = now
			if err := a.aula.LiveFrame(keys); err != nil {
				a.dropAula(err)
			}
		}
		if mouseDead.Load() && !mouseBusy.Load() && a.mouse != nil {
			mouseDead.Store(false)
			a.dropMouse(errMouseWrite)
		}
		if a.mouse != nil && len(mouse) == 6 && now.Sub(lastMS) >= 50*time.Millisecond {
			lastMS = now
			z := [2][3]byte{{mouse[0], mouse[1], mouse[2]}, {mouse[3], mouse[4], mouse[5]}}
			if c.SwapZones {
				z[0], z[1] = z[1], z[0]
			}
			// mouse replies are awaited, so do it off the main loop (keyboard frames never wait on it)
			if !mouseBusy.Load() {
				mouseBusy.Store(true)
				go func(m *G502) {
					defer mouseBusy.Store(false)
					if err := m.SetZones(z); err != nil {
						if errors.Is(err, errMouseWrite) {
							mouseDead.Store(true)
						} else if time.Since(lastMouseErr) > 5*time.Second {
							lastMouseErr = time.Now()
							a.logf("mouse lighting: %v", err)
						}
					}
				}(a.mouse)
			}
		}
		// side strip: check shortly after the effect changes (so the averaged color is settled)
		if c.Fx != lastFx {
			lastFx = c.Fx
			sideCheckAfter = now.Add(500 * time.Millisecond)
		}
		if now.After(sideCheckAfter) {
			a.updateSide(c)
			sideCheckAfter = now.Add(1600 * time.Millisecond)
		}
	}
}

/* ---------------- HTTP (settings page) ---------------- */

func (a *App) allowed(r *http.Request) bool {
	host := r.Host
	if host != fmt.Sprintf("127.0.0.1:%d", port) && host != fmt.Sprintf("localhost:%d", port) {
		return false
	}
	if o := r.Header.Get("Origin"); o != "" && o != strings.TrimSuffix(baseURL, "/") && o != fmt.Sprintf("http://localhost:%d", port) {
		return false
	}
	return true
}

func (a *App) routes() http.Handler {
	mux := http.NewServeMux()
	ui := http.FileServer(http.Dir(filepath.Join(a.dir, "ui")))
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		if !a.allowed(r) {
			http.Error(w, "forbidden", 403)
			return
		}
		w.Header().Set("Cache-Control", "no-store")
		ui.ServeHTTP(w, r)
	})
	mux.HandleFunc("/effects.js", func(w http.ResponseWriter, r *http.Request) {
		if !a.allowed(r) {
			http.Error(w, "forbidden", 403)
			return
		}
		w.Header().Set("Cache-Control", "no-store")
		http.ServeFile(w, r, filepath.Join(a.dir, "effects.js"))
	})
	mux.HandleFunc("/api/state", func(w http.ResponseWriter, r *http.Request) {
		if !a.allowed(r) {
			http.Error(w, "forbidden", 403)
			return
		}
		a.mu.Lock()
		ints := func(b []byte) []int {
			o := make([]int, len(b))
			for i, v := range b {
				o[i] = int(v)
			}
			return o
		}
		out := map[string]any{"config": a.cfg, "rev": a.cfgRev, "status": a.status, "keys": ints(a.lastKB), "mouse": ints(a.lastMS),
			"log": a.logBuf, "effectsError": a.engine.LastErr, "autostart": autostartEnabled()}
		b, _ := json.Marshal(out)
		a.mu.Unlock()
		w.Header().Set("Content-Type", "application/json")
		w.Write(b)
	})
	mux.HandleFunc("/api/config", func(w http.ResponseWriter, r *http.Request) {
		if !a.allowed(r) || r.Method != http.MethodPost || !strings.HasPrefix(r.Header.Get("Content-Type"), "application/json") {
			http.Error(w, "forbidden", 403)
			return
		}
		a.mu.Lock()
		next := a.cfg
		err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<16)).Decode(&next)
		if err == nil {
			if next.KbFps <= 0 || next.KbFps > 60 {
				next.KbFps = 30
			}
			a.cfg = next
			a.cfgRev++
			a.saveConfig()
		}
		a.mu.Unlock()
		if err != nil {
			http.Error(w, err.Error(), 400)
			return
		}
		w.Write([]byte(`{"ok":true}`))
	})
	mux.HandleFunc("/api/autostart", func(w http.ResponseWriter, r *http.Request) {
		if !a.allowed(r) || r.Method != http.MethodPost {
			http.Error(w, "forbidden", 403)
			return
		}
		on := r.URL.Query().Get("on") == "1"
		if err := setAutostart(on); err != nil {
			http.Error(w, err.Error(), 500)
			return
		}
		w.Write([]byte(`{"ok":true}`))
	})
	return mux
}

func (a *App) setEnabled(on bool) {
	a.mu.Lock()
	a.cfg.Enabled = on
	a.cfgRev++
	a.saveConfig()
	a.mu.Unlock()
}

func (a *App) enabled() bool {
	a.mu.Lock()
	defer a.mu.Unlock()
	return a.cfg.Enabled
}

func main() {
	exe, _ := os.Executable()
	dir := filepath.Dir(exe)
	if len(os.Args) > 1 && os.Args[1] == "--dir" && len(os.Args) > 2 {
		dir = os.Args[2]
	}
	if f, err := os.OpenFile(filepath.Join(dir, "log.txt"), os.O_CREATE|os.O_WRONLY|os.O_TRUNC, 0644); err == nil {
		log.SetOutput(f)
		log.SetFlags(0)
	}
	ln, err := net.Listen("tcp", fmt.Sprintf("127.0.0.1:%d", port))
	if err != nil { // already running: just open its page
		openURL(baseURL)
		return
	}
	a := &App{dir: dir, status: map[string]string{"keyboard": "...", "mouse": "..."}}
	a.loadConfig()
	eng, err := NewEngine(filepath.Join(dir, "effects.js"))
	if err != nil {
		showError("Pulse RGB", "مشكلة في ملف effects.js:\n"+err.Error())
		return
	}
	a.engine = eng
	go http.Serve(ln, a.routes())
	go a.run()
	a.logf("Pulse RGB started")
	runTray(a) // blocks until Exit
	a.release()
	time.Sleep(150 * time.Millisecond)
}
