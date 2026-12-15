from pathlib import Path
import re

def read_launchers(f):
 s=f.read_text()
 pkg=f.stem
 n=len(re.search(r'^( *)E: activity(?:-alias)? ',s,re.M)[1])-10
 if n:s='\n'.join(line[n:] for line in s.splitlines())
 assert re.search('^ +A: package="'+re.escape(pkg)+'"',s,re.M)
 rows={}
 for record in re.split(r'(?=^          E: )',s,flags=re.M):
  if not re.match('          E: activity(?:-alias)? ',record):continue
  attr=record.split('              E: ')[0]
  if ':exported(0x01010010)=false' in attr:continue
  for ch in re.split(r'(?=^              E: )',record,flags=re.M):
   if not ch.startswith('              E: intent-filter '): continue
   if 'E: data ' in ch:continue
   if not ('="android.intent.action.MAIN"' in ch and '="android.intent.category.LAUNCHER"' in ch):continue
   name=re.search(r':name\(0x01010003\)="([^"]+)"',attr)[1]
   if name.startswith('.'):name=pkg+name
   elif '.' not in name:name=pkg+'.'+name
   assert re.fullmatch(r'[\w.$]+',name)
   rows[name]=('alias' if 'E: activity-alias' in attr else 'activity')+(' (optional)' if ':enabled(0x0101000e)=false' in attr else '')
 return rows
