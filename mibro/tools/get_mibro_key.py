#!/usr/bin/env python3
# Fetch your Mibro Watch handshake key from Mibro's server.
# Runs entirely on YOUR computer. Your email/password are sent only to Mibro's
# own server (exactly like the Mibro Fit app does) and are never stored or shown.
# No external libraries needed - pure Python 3 standard library.
#
# Usage:  python3 get_mibro_key.py
import json, os, ssl, sys, time, urllib.request, getpass

# Mibro password RSA public key (3072-bit), extracted from the Mibro Fit app.
E = 65537
N = 0x9d1572a7fd3aa2e779897982e3d3480899839ff08407071f89bab40d0a14eb5461435651567fc27d2d0064426ff8cbc89e10fd38e914a34a923c834aeb38d2b4df653e939d2309c770f418d3b1586be1813820f1c12b48ded7d8f15e270fb19fb8090673492856a06c3f1ff47c942ba88a2afd1b2963764b9f3ef9bf44ee2906de47a5b7570cf6378ad447949e083a96e0fffbc526eca3d92dc749421a216fec6fd4c0120f14b4dbf7fe35327922822d00ae6760f2b7729a6ceaed2e83ee6b24546e893287a2b91ce5d88dc4ac812f045a7288fb29bc47a10f9c95be5847bc2fec3975c86e8ec4f6c86c2e7e2bc1e9ab94898b5d529f9003c24b75fe680e593fb36bc24277f450655b720093825ef949841dcb4f51c951ad460d19334a734937ca5064aa0d06173c7df9701d1a61622001b502c05503578bc77129882133d96e92287df740f69cca45656d0581c74df828ab85e6318912f910e45f22bbfb4dfdf6b16f3441ad50511264c3b29e65c0d172a65c2a49b0ca92c10f7087ea2b8a01

import base64
def rsa_pkcs1_encrypt(msg: bytes) -> str:
    k = (N.bit_length() + 7) // 8
    if len(msg) > k - 11:
        raise ValueError("password too long")
    ps = bytearray()
    while len(ps) < k - 3 - len(msg):
        b = os.urandom(1)
        if b != b"\x00":
            ps += b
    em = b"\x00\x02" + bytes(ps) + b"\x00" + msg
    m = int.from_bytes(em, "big")
    c = pow(m, E, N)
    return base64.b64encode(c.to_bytes(k, "big")).decode()

BASES = ["https://xunwear.xunkids.com/xunwearapi",
         "https://center1wear.xunkids.com/xunwearapi"]

def headers(token=""):
    return {
        "token": token,
        "appTime": str(int(time.time())),
        "offSet": "0",
        "locale": "en",
        "watchLocale": "",
        "version": "",
        "appVersionName": "Android_1.6.19.17945",
        "os": "1",
        "Content-Type": "application/json; charset=utf-8",
    }

def post(url, body, token=""):
    data = json.dumps(body).encode() if body is not None else b""
    req = urllib.request.Request(url, data=data, headers=headers(token), method="POST")
    ctx = ssl.create_default_context()
    with urllib.request.urlopen(req, timeout=25, context=ctx) as r:
        return json.loads(r.read().decode())

def main():
    print("=== Mibro watch key fetcher ===")
    print("Your login goes only to Mibro's server, same as the app. Nothing is saved.\n")
    account = input("Mibro account (email or phone): ").strip()
    password = getpass.getpass("Mibro password: ")
    enc = rsa_pkcs1_encrypt(password.encode())
    ads = "Android_com.xiaoxun.xunoversea.mibrofit_0000000000000000_14_1.0_1_1.6.19_0_generic"

    token = None; base_used = None; last = None; uid = None
    for base in BASES:
        try:
            r = post(base + "/user/login", {"account": account, "password": enc, "ads": ads})
            last = r
            if r.get("code") == 200 and r.get("data", {}).get("token"):
                token = r["data"]["token"]; base_used = base
                uid = r["data"].get("uid")
                break
            else:
                print("login via %s -> code=%s msg=%s" % (base, r.get("code"), r.get("msg")))
        except Exception as e:
            print("login via %s failed: %s" % (base, e))
    if not token:
        print("\nLogin failed. Check your account/password. Last server reply:", last)
        sys.exit(1)
    print("\nLogin OK.")
    print("YOUR ACCOUNT NUMBER (uid): %s\n" % uid)

    r = post(base_used + "/sys/auth/keys", {}, token=token)
    if r.get("code") != 200 or not r.get("data"):
        print("Key fetch failed:", r); sys.exit(1)

    print("=== Handshake keys per watch model ===")
    target = None
    for item in r["data"]:
        name = item.get("bluetoothName"); keys = item.get("keys") or []
        print("\n%s:" % name)
        for i, k in enumerate(keys):
            print("   [%d] %s" % (i, k))
        if name and "lite3" in name.lower().replace(" ", ""):
            target = (name, keys)

    print("\n" + "=" * 50)
    if target:
        print("YOUR WATCH (%s) keys -- copy these to Claude:" % target[0])
        print(json.dumps(target[1]))
    else:
        print("Didn't find a 'Lite3' model above. Copy the whole list above to Claude.")

if __name__ == "__main__":
    main()
