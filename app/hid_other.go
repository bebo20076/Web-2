//go:build !windows

package main

import "errors"

// Non-Windows builds have no HID backend; they are only used for testing the engine and web UI.
func hidEnumerate() []HidInfo            { return nil }
func hidOpen(HidInfo) (HidDevice, error) { return nil, errors.New("HID not supported on this OS") }
