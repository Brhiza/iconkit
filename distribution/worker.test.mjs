import {test} from 'node:test';
import assert from 'node:assert/strict';
import worker from './worker.mjs';

test('only matching Toast release files are proxied', async () => {
  let target;
  const old=globalThis.fetch;
  globalThis.fetch=async (url,options)=>{target={url,options};return new Response('ok',{status:206});};
  try {
    let res=await worker.fetch(new Request('https://download.tusi.cc/releases/download/toast-v1.9.2/toast-icon-pack-1.9.2.apk',{headers:{Range:'bytes=0-1'}}));
    assert.equal(res.status,206);
    assert.equal(target.url,'https://github.com/Brhiza/iconkit/releases/download/toast-v1.9.2/toast-icon-pack-1.9.2.apk');
    assert.equal(target.options.headers.get('range'),'bytes=0-1');
    for(const path of ['/releases/download/toast-v1.9.3/toast-icon-pack-1.9.2.apk','/https://example.com/','/releases/download/toast-v1.9.2/toast-icon-pack-1.9.2.apk?x=1'])
      assert.equal((await worker.fetch(new Request('https://download.tusi.cc'+path))).status,404);
    assert.equal((await worker.fetch(new Request('https://download.tusi.cc/health'))).status,200);
  } finally {globalThis.fetch=old;}
});
