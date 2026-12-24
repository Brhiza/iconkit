"""Build an offline, searchable gallery of dedicated illustrations, with no package list or network calls."""
from pathlib import Path
import json
import sys
root=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(root/'framework'))
from product import Product
name=Product(root).name
def load(path):
    return [line.split('\t') for line in (root/path).read_text(encoding='utf-8').splitlines() if line]
graded_dir = root/'dist/graded'
use_graded = Product(root).grade and graded_dir.is_dir()
img_dir = graded_dir if use_graded else root/'res/drawable-nodpi'
img_prefix = 'graded/' if use_graded else '../res/drawable-nodpi/'
available_ids = {p.stem for p in img_dir.glob('*.png')} if img_dir.is_dir() else set()
art_file = root/'design/illustrations.tsv'
if art_file.is_file():
    art = {k: (desc, group) for k, group, desc in load('design/illustrations.tsv')}
    icons = [[k, n, category] for k, n, category, *_ in load('assets/catalog.tsv') if k in art and (not available_ids or k in available_ids)]
else:
    icons = [[k, n, category] for k, n, category, *_ in load('assets/catalog.tsv')
             if not k.startswith('calendar_d') and (not available_ids or k in available_ids)]
data=json.dumps(icons,ensure_ascii=False).replace('<','\\u003c')
page="""<!doctype html>
<html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>__NAME__ · 重绘图册</title>
<style>
*{box-sizing:border-box}
body{background:#fff9f1;color:#40291c;max-width:1260px;margin:auto;padding:0 24px 48px;font-family:system-ui,sans-serif}
header,section{display:flex;align-items:center;gap:14px}header img{width:58px}
h1{font-size:24px;margin:28px 0 4px}p{color:#845f45;margin:0 0 22px;font-size:14px}
section{position:sticky;top:0;background:#fff9f1;padding:12px 0;gap:8px}
input,select{font:inherit;font-size:15px;min-width:0;border:1px solid #e8d6c4;background:white;padding:12px;color:#482818;border-radius:14px}input{flex:1}
main{display:grid;grid-template-columns:repeat(auto-fill,minmax(110px,1fr));gap:12px}
button{background:none;border:0;border-radius:18px;cursor:pointer;padding:14px 4px;color:inherit;font:inherit;font-size:14px}
button:hover,button:focus-visible{background:#fae9d5}
img{object-fit:contain}main img{display:block;width:76px;height:76px;margin:0 auto 12px}
small{display:block;color:#946f54;margin:7px 0}
dialog{border:none;border-radius:24px;background:#fffaf4;text-align:center;max-width:92%;padding:32px;color:#40291c}
dialog::backdrop{background:#44271966}dialog img{width:180px;height:180px}
dialog button{background:#462918;padding:10px 30px;color:white}
@media(max-width:550px){body{padding:0 12px 20px}main{grid-template-columns:repeat(3,minmax(0,1fr));gap:4px}h1{font-size:21px}}
</style>
<header><img src="../res/mipmap-xxhdpi/ic_launcher.png" alt=""><div><h1>__NAME__ · 重绘图册</h1><p id="count"></p></div></header>
<section><input type="search" placeholder="搜索应用名称" aria-label="搜索应用名称"><select aria-label="按分类筛选"><option value="">全部分类</option></select></section>
<main></main>
<dialog><img alt=""><h2></h2><p></p><button>关闭</button></dialog>
<script>
const icons=__ROWS__;
const $=s=>document.querySelector(s),modal=$('dialog'),filter=$('select'),q=$('input');
for(let value of [...new Set(icons.map(a=>a[2]))].sort((a,b)=>a.localeCompare(b,'zh-CN'))) filter.add(new Option(value,value));
function draw(){
 const body=$('main');body.replaceChildren();
 const text=q.value.trim().toLowerCase();
 const selected=icons.filter(([id,n,c])=>(!filter.value||filter.value===c)&&n.toLowerCase().includes(text));
 $('#count').textContent='共 '+selected.length+' 枚 · 点击查看大图';
 for(let [id,n,c] of selected){
  let b=document.createElement('button'),pic=new Image(),caption=document.createElement('small');
  pic.loading='lazy';pic.src='__IMG_PREFIX__'+id+'.png';pic.alt='';caption.textContent=c;b.append(pic,n,caption);
  b.onclick=()=>{modal.querySelector('img').src=pic.src;modal.querySelector('h2').textContent=n;modal.querySelector('p').textContent=c;modal.showModal()};
  body.append(b);
 }
}
modal.onclick=()=>modal.close();q.oninput=filter.onchange=draw;draw()
</script></html>"""
(root/'dist/toast-gallery.html').write_text(
    page.replace('__NAME__', name).replace('__ROWS__', data).replace('__IMG_PREFIX__', img_prefix),
    encoding='utf-8',
)
