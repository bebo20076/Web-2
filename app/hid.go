package main

// HidInfo describes one HID interface (top-level collection).
type HidInfo struct {
	Path                string
	VendorID, ProductID uint16
	UsagePage, Usage    uint16
	InputLen, OutputLen int // byte lengths including the report ID byte
	Product             string
}

type HidDevice interface {
	Info() HidInfo
	Write(b []byte) error // b[0] = report ID
	Input() <-chan []byte // incoming reports, [0] = report ID
	Close()
}
