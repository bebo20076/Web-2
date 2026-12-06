//go:build windows

package main

// Minimal Windows HID access with plain Win32 calls (no cgo):
// enumerate HID interfaces, read their caps, and do overlapped reads/writes.

import (
	"errors"
	"sync"
	"time"
	"unsafe"

	"golang.org/x/sys/windows"
)

var (
	hidDLL                    = windows.NewLazySystemDLL("hid.dll")
	procHidDGetHidGuid        = hidDLL.NewProc("HidD_GetHidGuid")
	procHidDGetAttributes     = hidDLL.NewProc("HidD_GetAttributes")
	procHidDGetPreparsedData  = hidDLL.NewProc("HidD_GetPreparsedData")
	procHidDFreePreparsedData = hidDLL.NewProc("HidD_FreePreparsedData")
	procHidPGetCaps           = hidDLL.NewProc("HidP_GetCaps")
	procHidDGetProductString  = hidDLL.NewProc("HidD_GetProductString")
)

type hidAttributes struct {
	Size          uint32
	VendorID      uint16
	ProductID     uint16
	VersionNumber uint16
}

type hidpCaps struct {
	Usage                     uint16
	UsagePage                 uint16
	InputReportByteLength     uint16
	OutputReportByteLength    uint16
	FeatureReportByteLength   uint16
	Reserved                  [17]uint16
	NumberLinkCollectionNodes uint16
	NumberInputButtonCaps     uint16
	NumberInputValueCaps      uint16
	NumberInputDataIndices    uint16
	NumberOutputButtonCaps    uint16
	NumberOutputValueCaps     uint16
	NumberOutputDataIndices   uint16
	NumberFeatureButtonCaps   uint16
	NumberFeatureValueCaps    uint16
	NumberFeatureDataIndices  uint16
}

func hidEnumerate() []HidInfo {
	var guid windows.GUID
	procHidDGetHidGuid.Call(uintptr(unsafe.Pointer(&guid)))
	paths, err := windows.CM_Get_Device_Interface_List("", &guid, windows.CM_GET_DEVICE_INTERFACE_LIST_PRESENT)
	if err != nil {
		return nil
	}
	var out []HidInfo
	for _, p := range paths {
		p16, err := windows.UTF16PtrFromString(p)
		if err != nil {
			continue
		}
		// access 0: we only query attributes, works even for devices the OS holds exclusively
		h, err := windows.CreateFile(p16, 0, windows.FILE_SHARE_READ|windows.FILE_SHARE_WRITE, nil, windows.OPEN_EXISTING, 0, 0)
		if err != nil {
			continue
		}
		info := HidInfo{Path: p}
		attr := hidAttributes{Size: uint32(unsafe.Sizeof(hidAttributes{}))}
		if r, _, _ := procHidDGetAttributes.Call(uintptr(h), uintptr(unsafe.Pointer(&attr))); r != 0 {
			info.VendorID, info.ProductID = attr.VendorID, attr.ProductID
		}
		var pp uintptr
		if r, _, _ := procHidDGetPreparsedData.Call(uintptr(h), uintptr(unsafe.Pointer(&pp))); r != 0 {
			var caps hidpCaps
			procHidPGetCaps.Call(pp, uintptr(unsafe.Pointer(&caps)))
			info.UsagePage, info.Usage = caps.UsagePage, caps.Usage
			info.InputLen, info.OutputLen = int(caps.InputReportByteLength), int(caps.OutputReportByteLength)
			procHidDFreePreparsedData.Call(pp)
		}
		var name [128]uint16
		if r, _, _ := procHidDGetProductString.Call(uintptr(h), uintptr(unsafe.Pointer(&name[0])), uintptr(len(name)*2)); r != 0 {
			info.Product = windows.UTF16ToString(name[:])
		}
		windows.CloseHandle(h)
		out = append(out, info)
	}
	return out
}

type winHid struct {
	h       windows.Handle
	info    HidInfo
	in      chan []byte
	closed  chan struct{}
	once    sync.Once
	writeMu sync.Mutex
	wev     windows.Handle
}

func hidOpen(info HidInfo) (HidDevice, error) {
	p16, err := windows.UTF16PtrFromString(info.Path)
	if err != nil {
		return nil, err
	}
	h, err := windows.CreateFile(p16, windows.GENERIC_READ|windows.GENERIC_WRITE,
		windows.FILE_SHARE_READ|windows.FILE_SHARE_WRITE, nil, windows.OPEN_EXISTING, windows.FILE_FLAG_OVERLAPPED, 0)
	if err != nil {
		return nil, err
	}
	wev, _ := windows.CreateEvent(nil, 1, 0, nil)
	d := &winHid{h: h, info: info, in: make(chan []byte, 64), closed: make(chan struct{}), wev: wev}
	if info.InputLen > 0 {
		go d.readLoop()
	}
	return d, nil
}

func (d *winHid) Info() HidInfo { return d.info }

// Write sends one report; b[0] must be the report ID. It is padded to the device's output length.
func (d *winHid) Write(b []byte) error {
	d.writeMu.Lock()
	defer d.writeMu.Unlock()
	buf := make([]byte, d.info.OutputLen)
	copy(buf, b)
	windows.ResetEvent(d.wev)
	ov := windows.Overlapped{HEvent: d.wev}
	var n uint32
	err := windows.WriteFile(d.h, buf, &n, &ov)
	if err != nil && err != windows.ERROR_IO_PENDING {
		return err
	}
	if err == windows.ERROR_IO_PENDING {
		r, _ := windows.WaitForSingleObject(d.wev, 1000)
		if r != windows.WAIT_OBJECT_0 {
			windows.CancelIoEx(d.h, &ov)
			windows.GetOverlappedResult(d.h, &ov, &n, true)
			return errors.New("write timeout")
		}
		if err := windows.GetOverlappedResult(d.h, &ov, &n, false); err != nil {
			return err
		}
	}
	return nil
}

func (d *winHid) readLoop() {
	ev, _ := windows.CreateEvent(nil, 1, 0, nil)
	defer windows.CloseHandle(ev)
	for {
		select {
		case <-d.closed:
			return
		default:
		}
		buf := make([]byte, d.info.InputLen)
		windows.ResetEvent(ev)
		ov := windows.Overlapped{HEvent: ev}
		var n uint32
		err := windows.ReadFile(d.h, buf, &n, &ov)
		if err == windows.ERROR_IO_PENDING {
			for {
				r, _ := windows.WaitForSingleObject(ev, 200)
				if r == windows.WAIT_OBJECT_0 {
					err = windows.GetOverlappedResult(d.h, &ov, &n, false)
					break
				}
				select {
				case <-d.closed:
					windows.CancelIoEx(d.h, &ov)
					windows.GetOverlappedResult(d.h, &ov, &n, true)
					return
				default:
				}
			}
		}
		if err != nil {
			time.Sleep(50 * time.Millisecond)
			select {
			case <-d.closed:
				return
			default:
				continue
			}
		}
		select {
		case d.in <- buf[:n]:
		default: // drop if nobody is listening
		}
	}
}

func (d *winHid) Input() <-chan []byte { return d.in }

func (d *winHid) Close() {
	d.once.Do(func() {
		close(d.closed)
		time.Sleep(250 * time.Millisecond) // let the reader cancel
		windows.CloseHandle(d.h)
		windows.CloseHandle(d.wev)
	})
}
