import argparse,csv,urllib.request,urllib.error,zipfile,struct,io,re,hashlib,subprocess,concurrent.futures
from pathlib import Path
parser=argparse.ArgumentParser(description='核验 vivo 推荐清单的 APK 包名和启动入口')
parser.add_argument('--input',type=Path,required=True,help='vivo_store_audit.py 导出的 CSV')
parser.add_argument('--output',type=Path,required=True,help='输出目录，请放在项目外')
parser.add_argument('--only-unmatched',action='store_true')
args=parser.parse_args()
D=args.output
D.mkdir(parents=True,exist_ok=True)
aapt=Path.home()/'Library/Android/sdk/build-tools/37.0.0/aapt2'
class NoRedirect(urllib.request.HTTPRedirectHandler):
 def redirect_request(self,*args,**kwargs):return None
opener=urllib.request.build_opener(NoRedirect)
rows=list(csv.DictReader(args.input.open(encoding='utf-8-sig')))
if args.only_unmatched: rows=[row for row in rows if row.get('目录状态')=='未收录']
if not rows: raise SystemExit('没有待核验应用')
def inspect(row):
 p=row['包名']
 try:
  link='https://appstore.vivo.com.cn/appinfo/downloadApkFile-h5appstore?id='+row['应用ID']
  try:opener.open(link,timeout=15)
  except urllib.error.HTTPError as e:
   if e.code not in (301,302,303,307,308):raise
   url=e.headers['Location'].replace('http://','https://',1)
  assert re.match(r'https://[\w.-]+\.vivo\.com\.cn/',url)
  def get(a,b):
   req=urllib.request.Request(url,headers={'Range':f'bytes={a}-{b-1}'})
   with urllib.request.urlopen(req,timeout=30) as f:
    assert f.status==206
    content=f.read(b-a+1)
    assert len(content)==b-a
    return content
  req=urllib.request.Request(url,headers={'Range':'bytes=0-99'})
  with urllib.request.urlopen(req,timeout=20) as f:
   assert f.status==206
   n=int(f.headers['Content-Range'].split('/')[-1])
  tail=get(max(0,n-8192),n)
  end=tail.rindex(b'PK\x05\x06')
  size,offset=struct.unpack_from('<II',tail,end+12)
  assert size<15000000
  central=get(offset,offset+size)
  compact=central+tail[end:end+16]+bytes(4)+tail[end+20:]
  with zipfile.ZipFile(io.BytesIO(compact)) as z:
   entry=z.getinfo('AndroidManifest.xml')
   assert entry.file_size<4000000 and entry.compress_size<1500000
   pos=entry.header_offset
   data=get(pos,min(n,pos+entry.compress_size+4096))
   entry.header_offset=0;z.fp=io.BytesIO(data)
   manifest=z.read(entry)
  f=D/(p+'.zip')
  with zipfile.ZipFile(f,'w') as z:z.writestr('AndroidManifest.xml',manifest)
  tree=subprocess.check_output([aapt,'dump','xmltree','--file','AndroidManifest.xml',f],text=True)
  f.unlink()
  assert 'package="'+p+'"' in tree
  import sys
  sys.path.insert(0,str(Path(__file__).resolve().parent))
  from manifest_launchers import read_launchers
  (D/(p+'.tree')).write_text(tree)
  entries=read_launchers(D/(p+'.tree'))
  with (D/(p+'.entries.tsv')).open('w',encoding='utf-8') as output:
   for activity,kind in entries.items(): output.write(f'{p}\t{activity}\t{kind}\n')
  (D/(p+'.info')).write_text('vivo '+hashlib.sha256(manifest).hexdigest())
  (D/(p+'.source')).write_text(link)
  print(row['应用'],'ok',flush=True)
 except Exception as e:print(row['应用'],type(e).__name__,flush=True)
with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:list(pool.map(inspect,rows))

print('清单核验结束。已写入 .tree、.info、.source，无法下载的项目请另查。')
