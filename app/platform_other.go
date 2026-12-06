//go:build !windows

package main

import (
	"fmt"
	"os"
	"os/signal"
)

func openURL(u string)            { fmt.Println("open", u) }
func showError(title, msg string) { fmt.Fprintln(os.Stderr, title+": "+msg) }
func autostartEnabled() bool      { return false }
func setAutostart(bool) error     { return nil }
func pollKeys(func(string))       {}
func runTray(a *App) {
	c := make(chan os.Signal, 1)
	signal.Notify(c, os.Interrupt)
	<-c
}
