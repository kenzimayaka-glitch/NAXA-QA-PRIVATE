from pathlib import Path
import hashlib
s=Path('src/main/java/qa/choices/Choices.kt').read_bytes().splitlines(keepends=True)
seen=[]
for line in Path('ranges.tsv').read_text().splitlines():
    name,blob,first,last,a,b,h=line.split('\t')
    a,b=int(a),int(b)
    assert b-a==int(last)-int(first)
    actual=hashlib.sha256(b''.join(s[a-1:b])).hexdigest()
    assert actual==h
    seen.extend(range(a,b+1))
    if name=='WorkUx.kt':
        assert (first,last,blob)==('168','212','5a44b95cb528b959abcba5a09c94afe947b89197')
        print('COMPOSABLE_SHA256',h)
        print('BODY_169_212_SHA256',hashlib.sha256(b''.join(s[a:b])).hexdigest())
assert len(seen)==len(set(seen))
assert all(i in seen or not l.strip() or l.startswith((b'package ',b'import ')) for i,l in enumerate(s,1))
print('ORIGIN 909c04492123b506c06072d5b12fb691998afa54 ranges',len(Path('ranges.tsv').read_text().splitlines()),'lines',len(seen))
