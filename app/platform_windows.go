//go:build windows

package main

import (
	"bytes"
	"encoding/binary"
	"image"
	"image/color"
	"image/png"
	"math"
	"os"
	"runtime"

	"fyne.io/systray"
	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/registry"
)

func openURL(u string) {
	windows.ShellExecute(0, windows.StringToUTF16Ptr("open"), windows.StringToUTF16Ptr(u), nil, nil, windows.SW_SHOWNORMAL)
}

func showError(title, msg string) {
	windows.MessageBox(0, windows.StringToUTF16Ptr(msg), windows.StringToUTF16Ptr(title), windows.MB_ICONERROR)
}

/* ---------- start with Windows (HKCU Run key, off by default) ---------- */

const runKey = `Software\Microsoft\Windows\CurrentVersion\Run`

func autostartEnabled() bool {
	k, err := registry.OpenKey(registry.CURRENT_USER, runKey, registry.QUERY_VALUE)
	if err != nil {
		return false
	}
	defer k.Close()
	_, _, err = k.GetStringValue("PulseRGB")
	return err == nil
}

func setAutostart(on bool) error {
	k, err := registry.OpenKey(registry.CURRENT_USER, runKey, registry.SET_VALUE)
	if err != nil {
		return err
	}
	defer k.Close()
	if !on {
		err := k.DeleteValue("PulseRGB")
		if err == registry.ErrNotExist {
			return nil
		}
		return err
	}
	exe, err := os.Executable()
	if err != nil {
		return err
	}
	return k.SetStringValue("PulseRGB", `"`+exe+`"`)
}

/* ---------- typing-reactive effects (optional, off by default) ---------- */

var user32 = windows.NewLazySystemDLL("user32.dll")
var procGetAsyncKeyState = user32.NewProc("GetAsyncKeyState")

var vkCodes = map[string]uintptr{
	"Escape": 0x1B, "Digit1": 0x31, "Digit2": 0x32, "Digit3": 0x33, "Digit4": 0x34, "Digit5": 0x35, "Digit6": 0x36,
	"Digit7": 0x37, "Digit8": 0x38, "Digit9": 0x39, "Digit0": 0x30, "Minus": 0xBD, "Equal": 0xBB, "Backspace": 0x08,
	"Home": 0x24, "Tab": 0x09, "BracketLeft": 0xDB, "BracketRight": 0xDD, "Backslash": 0xDC, "Delete": 0x2E,
	"CapsLock": 0x14, "Semicolon": 0xBA, "Quote": 0xDE, "Enter": 0x0D, "PageUp": 0x21, "ShiftLeft": 0xA0,
	"Comma": 0xBC, "Period": 0xBE, "Slash": 0xBF, "ShiftRight": 0xA1, "ArrowUp": 0x26, "PageDown": 0x22,
	"ControlLeft": 0xA2, "MetaLeft": 0x5B, "AltLeft": 0xA4, "Space": 0x20, "AltRight": 0xA5, "ControlRight": 0xA3,
	"ArrowLeft": 0x25, "ArrowDown": 0x28, "ArrowRight": 0x27,
}

func init() {
	runtime.LockOSThread() // the tray's window and message loop must stay on one OS thread
	for c := 'A'; c <= 'Z'; c++ {
		vkCodes["Key"+string(c)] = uintptr(c)
	}
}

var keyWasDown = map[string]bool{}

// pollKeys reports keys that went down since the last poll. Only the press event is used,
// nothing is stored or sent anywhere.
func pollKeys(onDown func(string)) {
	for code, vk := range vkCodes {
		r, _, _ := procGetAsyncKeyState.Call(vk)
		down := r&0x8000 != 0
		if down && !keyWasDown[code] {
			onDown(code)
		}
		keyWasDown[code] = down
	}
}

/* ---------- tray icon ---------- */

func trayIcon(on bool) []byte {
	const n = 32
	img := image.NewNRGBA(image.Rect(0, 0, n, n))
	for y := 0; y < n; y++ {
		for x := 0; x < n; x++ {
			dx, dy := float64(x)-15.5, float64(y)-15.5
			d := math.Hypot(dx, dy)
			if d > 15 {
				continue
			}
			h := (math.Atan2(dy, dx)/(2*math.Pi) + 1)
			r, g, b := hsvRGB(h, 1, 1)
			if !on {
				r, g, b = 120, 120, 120
			}
			a := 255.0
			if d > 14 {
				a = 255 * (15 - d)
			}
			if d < 7 {
				r, g, b = 20, 22, 30
			}
			img.Set(x, y, color.NRGBA{r, g, b, uint8(a)})
		}
	}
	var pngBuf bytes.Buffer
	png.Encode(&pngBuf, img)
	// ICO container with one PNG image (Vista+)
	var ico bytes.Buffer
	binary.Write(&ico, binary.LittleEndian, []uint16{0, 1, 1})
	ico.Write([]byte{n, n, 0, 0})
	binary.Write(&ico, binary.LittleEndian, []uint16{1, 32})
	binary.Write(&ico, binary.LittleEndian, []uint32{uint32(pngBuf.Len()), 22})
	ico.Write(pngBuf.Bytes())
	return ico.Bytes()
}

func hsvRGB(h, s, v float64) (uint8, uint8, uint8) {
	h = math.Mod(h, 1) * 6
	i := math.Floor(h)
	f := h - i
	p, q, t := v*(1-s), v*(1-f*s), v*(1-(1-f)*s)
	var r, g, b float64
	switch int(i) % 6 {
	case 0:
		r, g, b = v, t, p
	case 1:
		r, g, b = q, v, p
	case 2:
		r, g, b = p, v, t
	case 3:
		r, g, b = p, q, v
	case 4:
		r, g, b = t, p, v
	default:
		r, g, b = v, p, q
	}
	return uint8(r * 255), uint8(g * 255), uint8(b * 255)
}

func runTray(a *App) {
	systray.Run(func() {
		iconOn, iconOff := trayIcon(true), trayIcon(false)
		systray.SetTitle("Pulse RGB")
		systray.SetTooltip("Pulse RGB")
		systray.SetIcon(iconOn)
		systray.SetOnTapped(func() { openURL(baseURL) })
		mOpen := systray.AddMenuItem("فتح الإعدادات", "")
		mToggle := systray.AddMenuItem("إيقاف الإضاءة", "")
		mAuto := systray.AddMenuItemCheckbox("التشغيل مع ويندوز", "", autostartEnabled())
		systray.AddSeparator()
		mQuit := systray.AddMenuItem("خروج", "")
		refresh := func() {
			if a.enabled() {
				mToggle.SetTitle("إيقاف الإضاءة")
				systray.SetIcon(iconOn)
			} else {
				mToggle.SetTitle("تشغيل الإضاءة")
				systray.SetIcon(iconOff)
			}
		}
		refresh()
		go func() {
			for {
				select {
				case <-mOpen.ClickedCh:
					openURL(baseURL)
				case <-mToggle.ClickedCh:
					a.setEnabled(!a.enabled())
					refresh()
				case <-mAuto.ClickedCh:
					on := !mAuto.Checked()
					if err := setAutostart(on); err == nil {
						if on {
							mAuto.Check()
						} else {
							mAuto.Uncheck()
						}
					}
				case <-mQuit.ClickedCh:
					systray.Quit()
					return
				}
			}
		}()
	}, func() {})
}
