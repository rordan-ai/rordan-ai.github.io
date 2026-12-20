import hashlib,json,pathlib
p=pathlib.Path
sources=[p(n).read_bytes() for n in ['old.apk','Joyride-Guide-HE.mp4','Joyride-Guide-EN.mp4','source/app/src/main/res/raw/joy_preview.wav','delta.bin']]
assert hashlib.sha256(sources[0]).hexdigest()=='d36fe23b2c7e642a7fd181672484b6599a058b1c273976dbe7103f54ab658e16'
out=p('Joyride-Orange-0.6.10-release.apk')
with out.open('wb') as f:
    for source,start,size in json.loads(p('parts.json').read_text()):
        f.write(sources[source][start:start+size])
digest=hashlib.sha256(out.read_bytes()).hexdigest()
assert digest=='3996fbd9b7e69c40092f54283e5ad99eb622322a1322fa9c63d92e8bc0ed424e'
p('SHA256SUMS.txt').write_text(digest+'  '+out.name+'\n')
