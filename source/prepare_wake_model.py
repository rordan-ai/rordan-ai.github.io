#!/usr/bin/env python3
"""Install the pinned Vosk English model as inert APK assets (no model library manifest)."""
import argparse, hashlib, os, pathlib, shutil, stat, tempfile, urllib.request, zipfile

URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
SHA = "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"
ROOT = "vosk-model-small-en-us-0.15"
LIMIT = 150 * 1024 * 1024

def sha_file(p):
    h = hashlib.sha256()
    with p.open("rb") as f:
        for block in iter(lambda:f.read(1024*1024), b""): h.update(block)
    return h.hexdigest()

def install(source, archive):
    dest = source / "app/src/main/assets/model-en-us"
    if not (source / "app/build.gradle.kts").is_file(): raise ValueError("Invalid source")
    if sha_file(archive) != SHA: raise ValueError("Model SHA-256 mismatch")
    if dest.exists(): raise ValueError("Model assets already exist; use a clean source")
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent, prefix="wake-model-") as d:
        td = pathlib.Path(d)
        size, seen = 0, set()
        with zipfile.ZipFile(archive) as z:
            for ent in z.infolist():
                p = pathlib.PurePosixPath(ent.filename)
                if not p.parts or p.parts[0] != ROOT or any(x in {"..","."} for x in p.parts) or p.is_absolute():
                    raise ValueError("Unexpected model archive path")
                if stat.S_ISLNK(ent.external_attr >> 16): raise ValueError("Symlink in model")
                if len(p.parts) == 1:
                    if not ent.is_dir(): raise ValueError("Wrong archive root")
                    continue
                rel = pathlib.Path(*p.parts[1:])
                if rel in seen: raise ValueError("Duplicate archive entry")
                seen.add(rel)
                size += ent.file_size
                if size > LIMIT or len(seen) > 512: raise ValueError("Model archive too large")
                out = td / rel
                if ent.is_dir(): out.mkdir(parents=True,exist_ok=True)
                else:
                    if out.suffix.lower() in {".js",".mjs",".cjs",".qjs",".sh",".exe",".so",".dex",".jar",".apk"}: raise ValueError("Unexpected executable model asset")
                    out.parent.mkdir(parents=True,exist_ok=True)
                    with z.open(ent) as inf, out.open("xb") as outf: shutil.copyfileobj(inf,outf)
        if not (td/"am/final.mdl").is_file() or not (td/"conf/model.conf").is_file():
            raise ValueError("Incomplete model")
        # shutil.move within same filesystem; no external or runtime download.
        os.rename(td, dest)
    print("Verified Vosk model 0.15 installed as APK assets", SHA)

def main():
    p=argparse.ArgumentParser()
    p.add_argument("source",type=pathlib.Path)
    p.add_argument("--archive",type=pathlib.Path)
    args=p.parse_args()
    if args.archive: install(args.source.resolve(),args.archive.resolve())
    else:
        with tempfile.TemporaryDirectory() as tmp:
            archive=pathlib.Path(tmp)/"model.zip"
            with urllib.request.urlopen(URL, timeout=120) as r, archive.open("wb") as f:
                n=0
                while True:
                    b=r.read(1024*1024)
                    if not b:break
                    n+=len(b)
                    if n>LIMIT:raise ValueError("Model download too large")
                    f.write(b)
            install(args.source.resolve(), archive)
if __name__=="__main__":main()
