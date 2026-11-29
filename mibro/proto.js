// Mibro Watch Lite3 watch-face installer protocol (SiFli watchface push over BLE).
// Reconstructed from Mibro Fit's bundled SiFli SDK and a real HCI capture.
(function (root) {
  'use strict';

  const UUID = {
    mibroService: 0x1912,
    mibroWrite: 0x2cb1,
    mibroNotify: 0x2cb0,
    sifliService: '00000000-0000-0000-6473-5f696c666973',
    sifliChar: '00000000-0000-0200-6473-5f696c666973',
  };

  const CATE = 0x04; // SiFli serial-transport category used for watchface push

  const u16 = (v) => [v & 0xff, (v >> 8) & 0xff];
  const u32 = (v) => [v & 0xff, (v >>> 8) & 0xff, (v >>> 16) & 0xff, (v >>> 24) & 0xff];
  const rd16 = (b, o) => b[o] | (b[o + 1] << 8);
  const rd32 = (b, o) => (b[o] | (b[o + 1] << 8) | (b[o + 2] << 16) | (b[o + 3] << 24)) >>> 0;
  const cat = (...parts) => {
    const n = parts.reduce((s, p) => s + p.length, 0);
    const out = new Uint8Array(n);
    let o = 0;
    for (const p of parts) { out.set(p, o); o += p.length; }
    return out;
  };
  const hex = (b) => Array.from(b, (x) => x.toString(16).padStart(2, '0')).join('');

  // SiFli watchface request: cmd(u16) len(u16) data
  function req(cmd, data) {
    data = data || new Uint8Array(0);
    return cat(new Uint8Array([...u16(cmd), ...u16(data.length)]), data);
  }

  // Split one message into BLE writes of at most `valueSize` bytes.
  function fragment(msg, valueSize) {
    const first = valueSize - 4;
    if (msg.length <= first) return [cat(new Uint8Array([CATE, 0, ...u16(msg.length)]), msg)];
    const out = [cat(new Uint8Array([CATE, 1, ...u16(msg.length)]), msg.subarray(0, first))];
    const mid = valueSize - 2;
    for (let o = first; o < msg.length; o += mid) {
      const end = Math.min(o + mid, msg.length);
      out.push(cat(new Uint8Array([CATE, end >= msg.length ? 3 : 2]), msg.subarray(o, end)));
    }
    return out;
  }

  // Reassembles incoming SiFli notifications into whole messages.
  class Reassembler {
    constructor(onMsg) { this.onMsg = onMsg; this.buf = null; }
    push(v) {
      if (v.length < 2) return;
      const flag = v[1];
      if (flag === 0) this.onMsg(v.slice(4, 4 + rd16(v, 2)));
      else if (flag === 1) this.buf = [v.slice(4)];
      else if (this.buf) {
        this.buf.push(v.slice(2));
        if (flag === 3) { this.onMsg(cat(...this.buf)); this.buf = null; }
      }
    }
  }

  // Order used by the SDK: non-GIF files by size desc, then GIF files by size desc.
  function orderFiles(files) {
    const bySize = (a, b) => b.data.length - a.data.length;
    const gif = files.filter((f) => f.name.toLowerCase().endsWith('.gif')).sort(bySize);
    const rest = files.filter((f) => !f.name.toLowerCase().endsWith('.gif')).sort(bySize);
    return rest.concat(gif);
  }

  // Fallback only. The real per-model handshake key is entered by the user and kept
  // in their browser (localStorage); it is never shipped in this file.
  const DEFAULT_KEY = '2151C24A5222FEA1';

  // First 16 bytes of AES-CBC(key, iv=key, PKCS7(plaint)). key/iv = the 16 ASCII key chars.
  async function aesHandshake(keyStr, plaintBytes) {
    const kb = new TextEncoder().encode(keyStr).subarray(0, 16);
    const key = await crypto.subtle.importKey('raw', kb, { name: 'AES-CBC' }, false, ['encrypt']);
    const ct = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-CBC', iv: kb }, key, plaintBytes));
    return ct.subarray(0, 16);
  }

  // 88 01 <cmd:1=u16> 01 02  (request the watch's challenge)
  function buildHandshakeFirst() {
    return new Uint8Array([0x88, 0x01, 1, 0, 1, 2]);
  }

  // 100-byte reply carrying the encrypted challenge + account fields.
  function buildHandshakeSecond(keyIdx, ct16, opts) {
    opts = opts || {};
    const b = new Uint8Array(100);
    b[0] = 0x88; b[1] = 0x01; b[2] = 1; b[3] = 0; b[4] = 2; b[5] = 2; b[6] = keyIdx & 0xff;
    b.set(ct16.subarray(0, 16), 7);
    const put = (s, off, len) => b.set(new TextEncoder().encode(s || '').subarray(0, len), off);
    put(opts.appToken || '00000000', 23, 32); // uid, zero-padded
    put(opts.userName || '', 55, 30);
    // deviceToken [85:93] = zeros
    put(opts.locale || 'en_xx', 93, 5);
    b[98] = opts.binding ? 1 : 0;
    b[99] = opts.classicBonded ? 1 : 0;
    return b;
  }

  function mibroDialReq(dialId, name, fileSizeBytes, majorVersion) {
    const b = new Uint8Array(56);
    b[0] = 0x88; b[1] = 0x01; b.set(u16(13), 2); b.set(u32(dialId), 4);
    const nb = new TextEncoder().encode(name).subarray(0, 40); b.set(nb, 8);
    b.set(u32(fileSizeBytes), 48); b.set(u16(0), 52); b[54] = majorVersion & 0xff; b[55] = 0;
    return b;
  }
  function mibroSwitchDial(dialId) {
    const b = new Uint8Array(8);
    b[0] = 0x88; b[1] = 0x01; b.set(u16(16), 2); b.set(u32(dialId), 4);
    return b;
  }
  // delete an installed dial to free space: 88 01 0f 00 <id u32> <name 40 bytes>
  function mibroRemoveDial(dialId, name) {
    const b = new Uint8Array(48);
    b[0] = 0x88; b[1] = 0x01; b.set(u16(15), 2); b.set(u32(dialId), 4);
    if (name) b.set(new TextEncoder().encode(name).subarray(0, 40), 8);
    return b;
  }
  // ask the watch for its current dial id + framework version: 88 01 0c 00
  function mibroReqDialInfo() { return new Uint8Array([0x88, 0x01, 0x0c, 0x00]); }

  const DEV_ERR = {
    1: 'خطأ عام من الساعة', 2: 'حجم الحزمة كبير', 3: 'مساحة غير كافية', 4: 'ترتيب حزم غلط',
    7: 'حزمة ناقصة', 8: 'فشل التحقق',
  };

  // link: { writeSifli(bytes), writeMibro(bytes) } ; feed notifications via installer.onSifli / onMibro
  class Installer {
    constructor(link, opts) {
      this.link = link;
      this.valueSize = (opts && opts.valueSize) || 244;
      this.log = (opts && opts.log) || (() => {});
      this.progress = (opts && opts.progress) || (() => {});
      this.timeoutMs = (opts && opts.timeoutMs) || 20000;
      this.waiters = [];
      this.queue = [];
      this.mibroWaiters = [];
      this.mibroQueue = [];
      this.reasm = new Reassembler((m) => this._onMsg(m));
      this.aborted = false;
    }
    onSifli(v) { this.reasm.push(v); }
    onMibro(v) {
      // Mibro frames start with 88 01; deliver to the first matching waiter.
      const i = this.mibroWaiters.findIndex((w) => w.match(v));
      if (i >= 0) { const w = this.mibroWaiters.splice(i, 1)[0]; clearTimeout(w.t); w.resolve(v); }
      else { this.mibroQueue.push(v); this.log('Mibro ← ' + hex(v)); }
    }
    _waitMibro(match, ms, label) {
      const qi = this.mibroQueue.findIndex(match);
      if (qi >= 0) return Promise.resolve(this.mibroQueue.splice(qi, 1)[0]);
      return new Promise((resolve, reject) => {
        const w = { match, resolve };
        w.t = setTimeout(() => {
          this.mibroWaiters = this.mibroWaiters.filter((x) => x !== w);
          reject(new Error('قناة Mibro مردتش' + (label ? ' (' + label + ')' : '')));
        }, ms || 8000);
        this.mibroWaiters.push(w);
      });
    }
    // Authenticate like Mibro Fit's bind handshake. keyStr defaults to the app's built-in key,
    // which an UNBOUND (factory-reset) watch accepts.
    async handshake(keyStr, keyIdx, account) {
      keyStr = keyStr || DEFAULT_KEY;
      keyIdx = keyIdx || 0;
      this.log('تسجيل الدخول → إرسال طلب التحدي' + (account ? ' (حساب ' + account + ')' : ''));
      await this.link.writeMibro(buildHandshakeFirst());
      const ch = await this._waitMibro((v) => v.length > 40 && v[0] === 0x88 && v[2] === 1 && v[3] === 0, 10000, 'تحدي');
      const secType = ch[53];
      const plaint = ch.subarray(54, 70);
      this.log('تحدي من الساعة: sec_type=' + secType + ' plaint=' + hex(plaint));
      let ct;
      if (secType === 1) ct = await aesHandshake(keyStr, plaint);
      else ct = new Uint8Array(16);
      // account present → reconnect to an already-bound watch (binding:false); absent → fresh bind
      await this.link.writeMibro(buildHandshakeSecond(keyIdx, ct, { binding: !account, appToken: account || '00000000' }));
      const ack = await this._waitMibro((v) => v.length >= 5 && v.length < 40 && v[0] === 0x88 && v[2] === 1 && v[3] === 0, 10000, 'رد الدخول');
      this.log('رد الدخول: ' + hex(ack) + ' (result=' + ack[4] + ')');
      if (ack[4] !== 0) throw new Error('الساعة رفضت تسجيل الدخول (result=' + ack[4] + '). غالباً الساعة لسه مربوطة بـ Mibro Fit — محتاجة factory reset.');
      this.log('✓ تسجيل الدخول نجح', 'ok');
      return true;
    }
    _onMsg(m) {
      const cmd = rd16(m, 0);
      const i = this.waiters.findIndex((w) => w.cmds.includes(cmd));
      if (i >= 0) { const w = this.waiters.splice(i, 1)[0]; clearTimeout(w.t); w.resolve(m); }
      else this.queue.push(m);
    }
    _wait(cmds) {
      const qi = this.queue.findIndex((m) => cmds.includes(rd16(m, 0)));
      if (qi >= 0) return Promise.resolve(this.queue.splice(qi, 1)[0]);
      return new Promise((resolve, reject) => {
        const w = { cmds, resolve };
        w.t = setTimeout(() => {
          this.waiters = this.waiters.filter((x) => x !== w);
          reject(new Error('الساعة مردتش (timeout) على الأمر ' + cmds.join('/')));
        }, this.timeoutMs);
        this.waiters.push(w);
      });
    }
    async _send(msg) {
      for (const f of fragment(msg, this.valueSize)) {
        if (this.aborted) throw new Error('اتلغى');
        await this.link.writeSifli(f);
      }
    }
    async mibroRequest(dialId, name, sizeBytes, majorVersion) {
      const pkt = mibroDialReq(dialId, name, sizeBytes, majorVersion);
      this.log('Mibro → طلب تثبيت ثيم رقم ' + dialId);
      await this.link.writeMibro(pkt);
      // dial request is cmd 13 (0x0d); reply is cmd 14 (0x0e)
      const v = await this._waitMibro((x) => x.length >= 4 && x[0] === 0x88 && rd16(x, 2) === 0x0e, 8000, 'رد الثيم');
      const status = v.length >= 12 ? rd32(v, 8) : -1;
      this.log('Mibro ← رد الساعة: ' + hex(v) + ' (الحالة ' + status + ')');
      return status;
    }
    // Tell the watch to abort an in-progress push so it frees staging space.
    async terminate(reason) {
      try { await this._send(req(12, new Uint8Array([reason == null ? 10 : reason]))); this.log('اتبعت أمر إلغاء النقل للساعة'); }
      catch (e) { /* link may be down */ }
    }
    async install(files, type) {
      files = orderFiles(files);
      const total = files.reduce((s, f) => s + f.data.length, 0);
      this.log('عدد الملفات ' + files.length + '، الحجم الكلي ' + total + ' بايت');
      // 1. entire start
      await this._send(req(0, new Uint8Array([...u16(type || 0), 2, ...u32(total)])));
      const es = await this._wait([1]);
      const result = rd16(es, 2), maxDataLen = rd16(es, 4), version = rd16(es, 6), blockLen = rd16(es, 8);
      this.log(`بداية: result=${result} maxDataLen=${maxDataLen} version=${version} block=${blockLen}`);
      if (result !== 0) throw new Error('الساعة رفضت البداية: ' + (DEV_ERR[result] || result));
      if (!maxDataLen) throw new Error('maxDataLen = 0');
      // 2. file space
      if (version > 0) {
        if (!blockLen) throw new Error('blockLength = 0');
        const blocks = files.reduce((s, f) => s + Math.ceil(f.data.length / blockLen), 0);
        await this._send(req(13, new Uint8Array(u32(blocks))));
        const sp = await this._wait([14]);
        if (rd16(sp, 2) !== 0) throw new Error('مفيش مساحة كفاية: ' + (DEV_ERR[rd16(sp, 2)] || rd16(sp, 2)));
      }
      const slice = Math.min(maxDataLen, 4096);
      let done = 0;
      for (const f of files) {
        const nameB = new TextEncoder().encode(f.name);
        await this._send(req(2, cat(new Uint8Array([...u32(f.data.length), ...u16(nameB.length)]), nameB)));
        const fs = await this._wait([3]);
        if (rd16(fs, 2) !== 0) throw new Error('رفض الملف ' + f.name + ': ' + rd16(fs, 2));
        const n = Math.ceil(f.data.length / slice);
        let idx = 0, retries = 0;
        while (idx < n) {
          const chunk = f.data.subarray(idx * slice, Math.min((idx + 1) * slice, f.data.length));
          await this._send(req(4, cat(new Uint8Array(u32(idx + 1)), chunk)));
          const r = await this._wait([5, 10]);
          const cmd = rd16(r, 0), res = rd16(r, 2), expect = r.length >= 8 ? rd32(r, 4) : 0;
          if (cmd === 5 && res === 0) { idx++; retries = 0; this.progress(done + Math.min(idx * slice, f.data.length), total); continue; }
          if (++retries > 5) throw new Error('إعادة إرسال كتير، جرّب حجم حزمة أصغر');
          if ((cmd === 5 && res === 4) || (cmd === 10 && (res === 7 || res === 2))) {
            if (expect > 0 && expect <= n) { idx = expect - 1; this.log('إعادة إرسال من الجزء ' + expect); continue; }
          }
          throw new Error(`خطأ أثناء الإرسال cmd=${cmd} result=${res} (${DEV_ERR[res] || ''})`);
        }
        await this._send(req(6));
        const fe = await this._wait([7]);
        if (rd16(fe, 2) !== 0) throw new Error('فشل إنهاء الملف ' + f.name + ': ' + rd16(fe, 2));
        done += f.data.length;
        this.log('✓ ' + f.name.split('/').pop());
      }
      await this._send(req(8));
      const ee = await this._wait([9]);
      if (rd16(ee, 2) !== 0) throw new Error('فشل الإنهاء: ' + rd16(ee, 2));
      this.progress(total, total);
    }
  }

  root.MibroProto = { UUID, Installer, fragment, req, orderFiles, mibroDialReq, mibroSwitchDial, mibroRemoveDial, mibroReqDialInfo, hex, Reassembler, aesHandshake, buildHandshakeFirst, buildHandshakeSecond, DEFAULT_KEY };
  if (typeof module !== 'undefined') module.exports = root.MibroProto;
})(typeof window !== 'undefined' ? window : globalThis);
