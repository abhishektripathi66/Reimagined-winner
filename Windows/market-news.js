'use strict';
const https = require('https');
const TOPICS = {
  indices: 'Nifty 50 OR Bank Nifty OR Sensex India stock market',
  stocks: 'India stock market shares NSE earnings',
  events: 'India financial markets RBI monetary policy earnings economic calendar'
};
const cache = new Map(), pending = new Map();
function decode(s) {
  return String(s || '').replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1')
    .replace(/&#(x[\da-f]+|\d+);/gi, (_, n) => {
      const v = n[0].toLowerCase() === 'x' ? parseInt(n.slice(1), 16) : Number(n);
      return v > 0 && v <= 0x10ffff ? String.fromCodePoint(v) : '';
    }).replace(/&(amp|lt|gt|quot|apos|nbsp);/g, (_, k) =>
      ({amp:'&',lt:'<',gt:'>',quot:'"',apos:"'",nbsp:' '})[k]).trim();
}
function parseFeed(xml) {
  const items = [];
  for (const match of String(xml).matchAll(/<item\b[^>]*>([\s\S]*?)<\/item>/gi)) {
    const tag = name => decode((match[1].match(new RegExp('<'+name+'\\b[^>]*>([\\s\\S]*?)<\\/'+name+'>','i'))||[])[1]);
    const title = tag('title').replace(/<[^>]*>/g,'').slice(0,300), link = tag('link');
    let url; try { url = new URL(link); } catch { continue; }
    if (!title || url.protocol !== 'https:') continue;
    const date = Date.parse(tag('pubDate'));
    items.push({title, link:url.href, source:tag('source').slice(0,100) || 'Google News',
      published:Number.isFinite(date) ? date : null});
    if (items.length >= 25) break;
  }
  return items;
}
function feedUrl(topic, symbol) {
  if (!Object.prototype.hasOwnProperty.call(TOPICS, topic)) throw new Error('Unknown news topic.');
  const clean = String(symbol || '').toUpperCase();
  if (clean && !/^[A-Z0-9.&-]{1,20}$/.test(clean)) throw new Error('Invalid stock symbol.');
  const q = topic === 'stocks' && clean ? clean+' NSE stock India' : TOPICS[topic];
  const url = new URL('https://news.google.com/rss/search');
  url.search = new URLSearchParams({q,hl:'en-IN',gl:'IN',ceid:'IN:en'}).toString();
  return url;
}
function getNews(topic, symbol) {
  const url = feedUrl(topic, symbol), key = url.href, hit = cache.get(key);
  if (hit && Date.now()-hit.at < 300000) return Promise.resolve(hit.data);
  if (pending.has(key)) return pending.get(key);
  const request = new Promise((resolve,reject) => {
    const req = https.get(url,{headers:{'User-Agent':'ReimaginedWinner/1.9','Accept':'application/rss+xml,application/xml,text/xml'}},res => {
      if (res.statusCode !== 200) {res.resume();reject(new Error('News feed HTTP '+res.statusCode));return;}
      let body = '', size = 0; res.setEncoding('utf8');
      res.on('data',chunk => {size += Buffer.byteLength(chunk);if(size>1500000){req.destroy(new Error('News feed too large.'));return;}body+=chunk;});
      res.on('end',()=>resolve(parseFeed(body))); res.on('error',reject);
    });
    req.setTimeout(12000,()=>req.destroy(new Error('News feed timed out.')));req.on('error',reject);
  }).then(items=>{const data={items,source:'Google News RSS',fetchedAt:Date.now()};cache.set(key,{at:Date.now(),data});
    if(cache.size>100)cache.delete(cache.keys().next().value);return data;}).finally(()=>pending.delete(key));
  pending.set(key,request);return request;
}
module.exports={getNews,parseFeed,feedUrl};
