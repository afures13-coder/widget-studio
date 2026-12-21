"""RSS rehberindeki her kaynağı indirip başlık sayısını kontrol eder (CI'da çalışır)."""
import json, sys, urllib.request, xml.etree.ElementTree as ET
data = json.load(open(sys.argv[1], encoding="utf-8"))
ok = bad = 0
for f in data["feeds"]:
    try:
        req = urllib.request.Request(f["url"], headers={"User-Agent": "WidgetStudio/1.0 (Android)"})
        raw = urllib.request.urlopen(req, timeout=20).read()
        root = ET.fromstring(raw)
        items = [e for e in root.iter() if e.tag.split('}')[-1] in ("item", "entry")]
        if not items: raise Exception("oge yok")
        print(f"OK   {len(items):3d} {f['id']} {f['url']}"); ok += 1
    except Exception as e:
        print(f"FAIL {f['id']} {f['url']} -> {e}"); bad += 1
print(f"\nToplam: {ok} calisiyor, {bad} hatali")
