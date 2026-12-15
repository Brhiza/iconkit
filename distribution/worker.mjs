// Serve only public Toast Release assets; this is not a general-purpose proxy.
const ALLOWED = /^\/releases\/download\/(toast-v[0-9]+\.[0-9]+\.[0-9]+)\/(toast-icon-pack-[0-9]+\.[0-9]+\.[0-9]+\.apk(?:\.sha256)?)$/;
export default {
  async fetch(request) {
    const url = new URL(request.url);
    if (url.pathname === '/health' && (request.method === 'GET' || request.method === 'HEAD'))
      return request.method === 'HEAD' ? new Response(null,{status:200}) : Response.json({ok:true, service:'toast-release-download'});
    if (request.method !== 'GET' && request.method !== 'HEAD')
      return new Response('Method Not Allowed', {status:405, headers:{Allow:'GET, HEAD'}});
    const match = ALLOWED.exec(url.pathname);
    if (!match || url.search || match[1].slice(7) !== match[2].match(/^toast-icon-pack-([0-9.]+)\.apk/)[1])
      return new Response('Not Found', {status:404});
    const headers = new Headers();
    for (const name of ['range','if-range','if-none-match','if-modified-since']) {
      const value = request.headers.get(name);
      if (value) headers.set(name,value);
    }
    const source = `https://github.com/Brhiza/iconkit${url.pathname}`;
    try {
      const upstream = await fetch(source, {method:request.method, headers, redirect:'follow'});
      const out = new Headers(upstream.headers);
      out.set('X-Content-Type-Options','nosniff');
      if (upstream.ok) out.set('Cache-Control','public, max-age=3600');
      return new Response(upstream.body,{status:upstream.status,headers:out});
    } catch {
      return new Response('下载源暂不可用，请稍后重试', {status:502});
    }
  }
};
