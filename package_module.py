"""Package root module with already authenticated upstream core assets."""
import hashlib, pathlib, re, gzip, zipfile, sys
root=pathlib.Path(__file__).resolve().parent
out=pathlib.Path(sys.argv[1]).resolve() if len(sys.argv)>1 else root/'MonoBox_Safe_v6.6.1_ARM64-v8a.zip'
spec=(root/'box/scripts/box.core').read_text()
assets=re.findall(r'CORE_FILE="([^"]+)"; CORE_GZ_SHA="([0-9a-f]{64})"; CORE_SHA="([0-9a-f]{64})"',spec)
assert len(assets)==1
for name,expected,raw in assets:
    p=root/'core-upstream'/name
    if hashlib.sha256(p.read_bytes()).hexdigest()!=expected: raise SystemExit("Archive checksum mismatch: "+name)
    h=hashlib.sha256()
    with gzip.open(p,'rb') as f:
        for block in iter(lambda:f.read(1024*1024),b''):h.update(block)
    if h.hexdigest()!=raw: raise SystemExit("Raw core checksum mismatch: "+name)
assert (root/'webui/build/index.html').is_file()
with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
    for name in ['LICENSE','README.md','README_zh.md','README.en.md','module.prop','customize.sh','action.sh','box_service.sh','uninstall.sh','CORE_PROVENANCE.txt','README_SAFE_zh.txt']:
        z.write(root/name,name)
    for d in ['META-INF','box','core-upstream']:
        for p in sorted((root/d).rglob('*')):
            if p.is_file():
                z.write(p,p.relative_to(root).as_posix(),compress_type=zipfile.ZIP_STORED if p.suffix=='.gz' else zipfile.ZIP_DEFLATED)
    for p in sorted((root/'webui/build').rglob('*')):
        if p.is_file():z.write(p,'webroot/'+p.relative_to(root/'webui/build').as_posix())
print(out, out.stat().st_size)
