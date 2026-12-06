package main

import (
	"errors"
	"fmt"
	"math"
	"time"
)

/* ===================== AULA HERO 68 HE =====================
   Protocol per OpenAula (github.com/shizunavn/OpenAula, Apache-2.0)
   Report 9, 63-byte payload: [cmd, zone, reserved, total, seq, len, data(<=56)..., checksum]
   checksum = 0xFF - ((9 + sum(payload[0..61])) & 0xFF)
   0x08 zone 1: live RGB (not saved), groups of [r,g,b,count,pos...], max 32 groups
   0x08 zone 2 [0,0,0]: back to onboard lighting
   0x04 zone 6: side strip [mode, mix, r, g, b, brightness 0..4, speed 0..4] (saved)
*/

const aulaReportID = 9

// AULA key positions, in the same order as `keys` in effects.js
var aulaPositions = []byte{
	0x01, 0x0f, 0x10, 0x11, 0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0x18, 0x19, 0x1a, 0x1b, 0x62,
	0x1c, 0x1d, 0x1e, 0x1f, 0x20, 0x21, 0x22, 0x23, 0x24, 0x25, 0x26, 0x27, 0x28, 0x29, 0x63,
	0x2a, 0x2b, 0x2c, 0x2d, 0x2e, 0x2f, 0x30, 0x31, 0x32, 0x33, 0x34, 0x35, 0x36, 0x66,
	0x37, 0x38, 0x39, 0x3a, 0x3b, 0x3c, 0x3d, 0x3e, 0x3f, 0x40, 0x41, 0x42, 0x4a, 0x67,
	0x43, 0x44, 0x45, 0x46, 0x47, 0x48, 0x49, 0x4c, 0x4b, 0x4d,
}

type Aula struct{ dev HidDevice }

func findAula() (HidInfo, bool) {
	for _, d := range hidEnumerate() {
		if d.UsagePage == 0xFF60 && d.Usage == 0x61 && d.OutputLen == 64 && (d.VendorID == 0x372e || d.VendorID == 0x0c45) {
			return d, true
		}
	}
	return HidInfo{}, false
}

func (a *Aula) packet(cmd, zone, total, seq byte, data []byte) []byte {
	b := make([]byte, 64)
	b[0] = aulaReportID
	p := b[1:]
	p[0], p[1], p[3], p[4], p[5] = cmd, zone, total, seq, byte(len(data))
	copy(p[6:], data)
	sum := aulaReportID
	for i := 0; i < 62; i++ {
		sum += int(p[i])
	}
	p[62] = byte(0xFF - (sum & 0xFF))
	return b
}

func (a *Aula) LiveIdle() error { return a.dev.Write(a.packet(0x08, 2, 1, 0, []byte{0, 0, 0})) }

func (a *Aula) Side(mode int, mix bool, rgb [3]byte, bright, speed int) error {
	m := byte(0)
	if mix {
		m = 7
	}
	return a.dev.Write(a.packet(0x04, 6, 1, 0, []byte{byte(mode), m, rgb[0], rgb[1], rgb[2], byte(bright), byte(speed)}))
}

type colorGroup struct {
	c       [3]float64
	members []byte
	black   bool
}

// LiveFrame sends one frame; colors has 3 bytes per key in aulaPositions order.
func (a *Aula) LiveFrame(colors []byte) error {
	var groups []*colorGroup
	index := map[[3]byte]*colorGroup{}
	for i, pos := range aulaPositions {
		if i*3+2 >= len(colors) {
			break
		}
		k := [3]byte{colors[i*3], colors[i*3+1], colors[i*3+2]}
		g := index[k]
		if g == nil {
			g = &colorGroup{c: [3]float64{float64(k[0]), float64(k[1]), float64(k[2])}, black: k == [3]byte{}}
			index[k] = g
			groups = append(groups, g)
		}
		g.members = append(g.members, pos)
	}
	// merge the two closest (size-weighted) groups until <= 32; black stays exact
	for len(groups) > 32 {
		bi, bj, best := 0, 1, math.Inf(1)
		for i := 0; i < len(groups); i++ {
			for j := i + 1; j < len(groups); j++ {
				a, b := groups[i], groups[j]
				if a.black || b.black {
					continue
				}
				d := 0.0
				for c := 0; c < 3; c++ {
					d += (a.c[c] - b.c[c]) * (a.c[c] - b.c[c])
				}
				na, nb := float64(len(a.members)), float64(len(b.members))
				d *= na * nb / (na + nb)
				if d < best {
					best, bi, bj = d, i, j
				}
			}
		}
		ga, gb := groups[bi], groups[bj]
		na, nb := float64(len(ga.members)), float64(len(gb.members))
		for c := 0; c < 3; c++ {
			ga.c[c] = (ga.c[c]*na + gb.c[c]*nb) / (na + nb)
		}
		ga.members = append(ga.members, gb.members...)
		groups = append(groups[:bj], groups[bj+1:]...)
	}
	var body []byte
	for _, g := range groups {
		body = append(body, byte(math.Round(g.c[0])), byte(math.Round(g.c[1])), byte(math.Round(g.c[2])), byte(len(g.members)))
		body = append(body, g.members...)
	}
	total := (len(body) + 55) / 56
	for s := 0; s < total; s++ {
		end := (s + 1) * 56
		if end > len(body) {
			end = len(body)
		}
		if err := a.dev.Write(a.packet(0x08, 1, byte(total), byte(s), body[s*56:end])); err != nil {
			return err
		}
	}
	return nil
}

/* ===================== Logitech G502 HERO (HID++ 2.0, wired) =====================
   Long report 0x11, 20 bytes: [0x11, devIdx 0xFF, featIdx, fn<<4|swId, params...]
   0x8070 COLOR_LED_EFFECTS fn3 = SetZoneEffect(zone, effect=1 fixed, r, g, b, ..., persist=0)
   0x8100 ONBOARD_PROFILES fn1 = SetMode(1 onboard, 2 host)
*/

const hppSW = 0x0A

type G502 struct {
	dev         HidDevice
	led         byte
	onboard     byte
	last        [2][3]byte
	sent        [2]bool
	lastFull    time.Time
	writeFailed bool
	Zones       int
}

func findG502() (HidInfo, bool) {
	var fallback HidInfo
	found := false
	for _, d := range hidEnumerate() {
		if d.VendorID == 0x046d && d.UsagePage == 0xFF00 && d.OutputLen == 20 {
			if d.ProductID == 0xC08B { // G502 HERO
				return d, true
			}
			if !found && d.ProductID >= 0xC080 && d.ProductID < 0xC100 { // other wired Logitech G mice
				fallback, found = d, true
			}
		}
	}
	return fallback, found
}

func (m *G502) call(feat, fn byte, params []byte) ([]byte, error) {
	b := make([]byte, 20)
	b[0], b[1], b[2], b[3] = 0x11, 0xFF, feat, fn<<4|hppSW
	copy(b[4:], params)
	// drain stale input
	for len(m.dev.Input()) > 0 {
		<-m.dev.Input()
	}
	if err := m.dev.Write(b); err != nil {
		m.writeFailed = true
		return nil, err
	}
	deadline := time.After(300 * time.Millisecond)
	for {
		select {
		case r := <-m.dev.Input():
			if len(r) < 5 || (r[0] != 0x11 && r[0] != 0x10) {
				continue
			}
			if r[2] == 0xFF && r[3] == feat && r[4]&0x0F == hppSW { // HID++ 2.0 error
				return nil, fmt.Errorf("HID++ error 0x%02x", r[5])
			}
			if r[2] == feat && r[3] == fn<<4|hppSW {
				return r[4:], nil
			}
		case <-deadline:
			return nil, errors.New("no reply from mouse")
		}
	}
}

func (m *G502) feature(id uint16) (byte, error) {
	r, err := m.call(0x00, 0, []byte{byte(id >> 8), byte(id)})
	if err != nil {
		return 0, err
	}
	if r[0] == 0 {
		return 0, fmt.Errorf("feature 0x%04x not supported", id)
	}
	return r[0], nil
}

func (m *G502) Init() error {
	led, err := m.feature(0x8070)
	if err != nil {
		return err
	}
	m.led = led
	if info, err := m.call(led, 0, nil); err == nil {
		m.Zones = int(info[0])
	}
	if ob, err := m.feature(0x8100); err == nil {
		m.onboard = ob
		m.call(ob, 1, []byte{0x02}) // host mode so our colors are not overridden
	}
	return nil
}

var errMouseWrite = errors.New("mouse write failed")

// SetZones writes zone colors that changed (zone 0 = first, 1 = second) and waits for the
// mouse to confirm each one; colors are re-sent every few seconds in case one was missed.
// Returns errMouseWrite (wrapped) if the device is gone, other errors are protocol replies.
func (m *G502) SetZones(c [2][3]byte) error {
	refresh := time.Since(m.lastFull) > 3*time.Second
	var protoErr error
	for z := 0; z < 2; z++ {
		if !refresh && m.sent[z] && m.last[z] == c[z] {
			continue
		}
		p := make([]byte, 16)
		p[0], p[1], p[2], p[3], p[4] = byte(z), 0x01, c[z][0], c[z][1], c[z][2]
		if _, err := m.call(m.led, 3, p); err != nil {
			if m.writeFailed {
				return fmt.Errorf("%w: %v", errMouseWrite, err)
			}
			m.sent[z] = false
			protoErr = fmt.Errorf("zone %d: %v", z, err)
			continue
		}
		m.last[z], m.sent[z] = c[z], true
	}
	if refresh {
		m.lastFull = time.Now()
	}
	return protoErr
}

func (m *G502) HostMode() {
	if m.onboard != 0 {
		m.call(m.onboard, 1, []byte{0x02})
	}
}

// Release hands lighting back to the mouse's onboard profile.
func (m *G502) Release() {
	if m.onboard != 0 {
		m.call(m.onboard, 1, []byte{0x01})
	}
}
