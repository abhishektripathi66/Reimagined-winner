'use strict';
const https=require('https');
let cached=null,pending=null;
function parseNav(text){
  const rows=[];
  let navCol=4,dateCol=5;
  for(const line of String(text).split(/\r?\n/)){
    const f=line.split(';');if(f[0].trim()==='Scheme Code'){navCol=f.findIndex(x=>x.trim()==='Net Asset Value');dateCol=f.findIndex(x=>x.trim()==='Date');continue;}
    if(f.length<=Math.max(navCol,dateCol)||!/^\d{5,8}$/.test(f[0].trim()))continue;
    const nav=Number(f[navCol]);if(!(nav>0))continue;
    const name=f.slice(3,navCol).map(x=>x.trim()).filter(Boolean).join(' - ');
    rows.push({code:f[0].trim(),isin:f[1].trim(),name,nav,date:f[dateCol].trim()});
  }return rows;
}
function loadNav(){
  if(cached&&Date.now()-cached.at<1800000)return Promise.resolve(cached.rows);
  if(pending)return pending;
  pending=new Promise((resolve,reject)=>{
    const req=https.get('https://portal.amfiindia.com/spages/NAVAll.txt',{headers:{'User-Agent':'ReimaginedWinner/1.9'}},res=>{
      if(res.statusCode!==200){res.resume();reject(new Error('AMFI NAV HTTP '+res.statusCode));return;}
      let body='',size=0;res.setEncoding('utf8');res.on('data',chunk=>{size+=Buffer.byteLength(chunk);if(size>12000000){req.destroy(new Error('AMFI feed too large'));return;}body+=chunk;});
      res.on('end',()=>{const rows=parseNav(body);if(!rows.length){reject(new Error('AMFI returned no NAV rows'));return;}cached={at:Date.now(),rows};resolve(rows);});res.on('error',reject);
    });req.setTimeout(20000,()=>req.destroy(new Error('AMFI NAV request timed out')));req.on('error',reject);
  }).finally(()=>{pending=null;});return pending;
}
async function findNav(query,code){
  const rows=await loadNav();if(code){if(!/^\d{5,8}$/.test(code))throw new Error('Invalid scheme code');return rows.filter(r=>r.code===code).slice(0,1);}
  const terms=String(query||'').toLowerCase().trim().split(/\s+/).filter(Boolean);
  if(!terms.length||String(query).length>100)return [];
  return rows.filter(r=>terms.every(t=>(r.name+' '+r.code+' '+r.isin).toLowerCase().includes(t))).slice(0,40);
}
module.exports={parseNav,findNav};
