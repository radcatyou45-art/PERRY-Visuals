import pathlib
s=pathlib.Path("src/App.jsx").read_text(encoding="utf-8")
i=s.find("ad-badge")
seg=s[i:i+200]
print([hex(ord(c)) for c in seg[:40]])
