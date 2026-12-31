"""Optional rebuild step: download only pinned official release assets, verify SHA256."""
from pathlib import Path
import re, hashlib, urllib.request, os
root=Path(__file__).resolve().parent
spec=(root/'box/scripts/box.core').read_text()
assets=re.findall(r'CORE_FILE="([^"]+)"; CORE_GZ_SHA="([0-9a-f]{64})"; CORE_SHA="([0-9a-f]{64})"',spec)
assert len(assets)==1
dest=root/'core-upstream';dest.mkdir(exist_ok=True)
def digest(p):
    h=hashlib.sha256()
    with p.open('rb') as f:
        for block in iter(lambda:f.read(1024*1024),b''):h.update(block)
    return h.hexdigest()
for name,expected,_ in assets:
    target=dest/name
    if target.exists() and digest(target)==expected:
        print(name,'verified; skip');continue
    temp=dest/(name+'.part')
    url='https://github.com/MetaCubeX/mihomo/releases/download/v1.19.36/'+name
    with urllib.request.urlopen(url,timeout=60) as r,temp.open('wb') as f:
        for block in iter(lambda:r.read(1024*1024),b''):f.write(block)
    if digest(temp)!=expected:
        temp.unlink(missing_ok=True);raise SystemExit('SHA256 mismatch: '+name)
    os.replace(temp,target);print(name,'verified')
