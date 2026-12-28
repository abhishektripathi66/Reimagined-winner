// Local Reimagined Winner backend. Loads secrets from the adjacent .env file.
// Start with: node dhan-proxy.js   then open http://127.0.0.1:8765/
'use strict';
const http=require('http'),https=require('https'),fs=require('fs'),path=require('path'),crypto=require('crypto');
const marketNews=require('./market-news.js');
const mutualNav=require('./mutual-nav.js');
const envFile=path.join(__dirname,'.env'),loadedEnvValues=new Map();

function loadEnv(file){
  if(!fs.existsSync(file))return 0;
  let count=0;
  for(const line of fs.readFileSync(file,'utf8').replace(/^\uFEFF/,'').split(/\r?\n/)){
    const s=line.trim();if(!s||s.startsWith('#'))continue;
    const m=s.match(/^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$/);if(!m)continue;
    let value=m[2].trim();
    if(value.startsWith('"')&&value.endsWith('"')){try{value=JSON.parse(value);}catch(e){value=value.slice(1,-1);}}
    else if(value.startsWith("'")&&value.endsWith("'"))value=value.slice(1,-1);
    else value=value.replace(/\s+#.*$/,'').trim();
    if(process.env[m[1]]===undefined)process.env[m[1]]=value;
    loadedEnvValues.set(m[1],value);
    count++;
  }
  return count;
}
const envCount=loadEnv(envFile);
const PORT=+(process.env.PORT||8765),HOST='127.0.0.1';
const UA='Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36';
const CORS={'Access-Control-Allow-Methods':'GET,POST,PUT,DELETE,OPTIONS','Access-Control-Allow-Headers':'accept,content-type','Access-Control-Max-Age':'600','Vary':'Origin'};
const allowedOrigins=new Set([`http://${HOST}:${PORT}`,`http://localhost:${PORT}`]);

const val=n=>String(process.env[n]||'').trim();
const has=(...names)=>names.every(n=>!!val(n));
const hint=s=>s?`••••${s.slice(-4)}`:'';
let googleKeyCache={keys:[],expires:0};
function httpsJson(url){return new Promise((resolve,reject)=>https.get(url,{headers:{'user-agent':UA,'accept':'application/json'}},r=>{let b='';r.setEncoding('utf8');r.on('data',x=>b+=x);r.on('end',()=>{try{const j=JSON.parse(b);if(r.statusCode<200||r.statusCode>=300)return reject(new Error('Google key service HTTP '+r.statusCode));resolve({json:j,headers:r.headers});}catch(e){reject(e);}});}).on('error',reject));}
async function googleKeys(){if(googleKeyCache.expires>Date.now()&&googleKeyCache.keys.length)return googleKeyCache.keys;const r=await httpsJson('https://www.googleapis.com/oauth2/v3/certs');googleKeyCache={keys:r.json.keys||[],expires:Date.now()+Math.max(300,Math.min(21600,+(String(r.headers['cache-control']||'').match(/max-age=(\d+)/)||[])[1]||3600))*1000};return googleKeyCache.keys;}
async function verifyGoogleIdToken(token){
  const parts=String(token||'').split('.');if(parts.length!==3)throw new Error('Google credential is malformed.');
  let header,claims;try{header=JSON.parse(Buffer.from(parts[0],'base64url').toString('utf8'));claims=JSON.parse(Buffer.from(parts[1],'base64url').toString('utf8'));}catch(e){throw new Error('Google credential is malformed.');}
  if(header.alg!=='RS256'||!header.kid)throw new Error('Google credential uses an unsupported signature.');
  const key=(await googleKeys()).find(k=>k.kid===header.kid&&k.use==='sig');if(!key)throw new Error('Google signing key was not found; retry sign-in.');
  const valid=crypto.verify('RSA-SHA256',Buffer.from(parts[0]+'.'+parts[1]),crypto.createPublicKey({key,format:'jwk'}),Buffer.from(parts[2],'base64url'));
  const now=Math.floor(Date.now()/1000),aud=val('GOOGLE_CLIENT_ID');
  if(!valid||!aud||claims.aud!==aud||!['accounts.google.com','https://accounts.google.com'].includes(claims.iss)||!claims.sub||!claims.email||claims.email_verified!==true||claims.exp<=now||claims.iat>now+60)throw new Error('Google sign-in could not be verified. Check the Web OAuth client ID and try again.');
  return{name:String(claims.name||claims.given_name||claims.email).slice(0,120),email:String(claims.email).slice(0,254),picture:String(claims.picture||'').slice(0,1000),subject:String(claims.sub)};
}
function configStatus(){return{
  ok:true,port:PORT,aiProvider:val('AI_PROVIDER')||'claude',defaultBroker:val('DEFAULT_BROKER').toLowerCase(),
  google:{configured:has('GOOGLE_CLIENT_ID'),clientId:val('GOOGLE_CLIENT_ID')},
  ai:{claude:{configured:has('ANTHROPIC_API_KEY'),model:val('ANTHROPIC_MODEL')||'claude-sonnet-4-20250514'},gemini:{configured:has('GEMINI_API_KEY'),model:val('GEMINI_MODEL')&&val('GEMINI_MODEL')!=='gemini-2.5-flash'?val('GEMINI_MODEL'):'gemini-3.5-flash-lite',fallbackModel:val('GEMINI_FALLBACK_MODEL')||'gemini-3.6-flash'},openai:{configured:has('OPENAI_API_KEY'),model:val('OPENAI_MODEL')||'gpt-4o-mini'}},
  brokers:{
    dhan:{configured:has('DHAN_CLIENT_ID','DHAN_ACCESS_TOKEN'),clientHint:hint(val('DHAN_CLIENT_ID'))},
    zerodha:{configured:has('ZERODHA_API_KEY','ZERODHA_ACCESS_TOKEN'),clientHint:hint(val('ZERODHA_CLIENT_ID'))},
    groww:{configured:has('GROWW_ACCESS_TOKEN'),clientHint:hint(val('GROWW_CLIENT_ID'))},
    upstox:{configured:has('UPSTOX_ACCESS_TOKEN'),marketData:has('UPSTOX_ANALYTICS_TOKEN')||has('UPSTOX_ACCESS_TOKEN'),orders:has('UPSTOX_ACCESS_TOKEN'),clientHint:hint(val('UPSTOX_CLIENT_ID'))},
    angel:{configured:has('ANGELONE_API_KEY','ANGELONE_ACCESS_TOKEN'),clientHint:hint(val('ANGELONE_CLIENT_ID'))},
    fyers:{configured:has('FYERS_APP_ID','FYERS_ACCESS_TOKEN'),clientHint:hint(val('FYERS_CLIENT_ID'))},
    aliceblue:{configured:has('ALICEBLUE_API_KEY','ALICEBLUE_ACCESS_TOKEN'),clientHint:hint(val('ALICEBLUE_CLIENT_ID'))},
    icicidirect:{configured:has('ICICIDIRECT_API_KEY','ICICIDIRECT_ACCESS_TOKEN'),clientHint:hint(val('ICICIDIRECT_CLIENT_ID'))},
    kotakneo:{configured:has('KOTAKNEO_API_KEY','KOTAKNEO_ACCESS_TOKEN'),clientHint:hint(val('KOTAKNEO_CLIENT_ID'))},
    custom1:{configured:has('BROKER_1_NAME','BROKER_1_BASE_URL','BROKER_1_ACCESS_TOKEN'),name:val('BROKER_1_NAME')},
    custom2:{configured:has('BROKER_2_NAME','BROKER_2_BASE_URL','BROKER_2_ACCESS_TOKEN'),name:val('BROKER_2_NAME')}
  }
};}
function readEnvValues(){
  const values={};if(!fs.existsSync(envFile))return values;
  for(const line of fs.readFileSync(envFile,'utf8').replace(/^\uFEFF/,'').split(/\r?\n/)){
    const s=line.trim();if(!s||s.startsWith('#'))continue;
    const m=s.match(/^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$/);if(!m)continue;
    let value=m[2].trim();if(value.startsWith('"')&&value.endsWith('"')){try{value=JSON.parse(value);}catch(e){value=value.slice(1,-1);}}
    else if(value.startsWith("'")&&value.endsWith("'"))value=value.slice(1,-1);else value=value.replace(/\s+#.*$/,'').trim();
    values[m[1]]=value;
  }
  return values;
}
function writeEnvValues(input){
  if(!input||typeof input!=='object'||Array.isArray(input))throw new Error('Expected an object of environment variables.');
  const entries=Object.entries(input);if(entries.length>200)throw new Error('The environment editor supports at most 200 entries.');
  const values={};let size=0;
  for(const [rawKey,rawValue] of entries){
    const key=String(rawKey).trim();if(!/^[A-Za-z_][A-Za-z0-9_]*$/.test(key))throw new Error('Invalid environment variable name: '+key.slice(0,80));
    const value=String(rawValue==null?'':rawValue);if(value.length>12000)throw new Error(key+' is too long.');size+=key.length+value.length+4;values[key]=value;
  }
  if(size>256*1024)throw new Error('Environment file exceeds 256 KB.');
  const text=Object.entries(values).map(([key,value])=>key+'='+JSON.stringify(value)).join('\n')+'\n';
  const temp=envFile+'.tmp';fs.writeFileSync(temp,text,{encoding:'utf8',mode:0o600});fs.renameSync(temp,envFile);
  for(const [key,oldValue] of loadedEnvValues)if(!(key in values)&&process.env[key]===oldValue)delete process.env[key];
  loadedEnvValues.clear();for(const [key,value] of Object.entries(values)){process.env[key]=value;loadedEnvValues.set(key,value);}
  return Object.keys(values).length;
}
function send(res,status,body,headers={}){res.writeHead(status,{...headers,'Cache-Control':'no-store'});res.end(body);}
function json(res,status,obj){send(res,status,JSON.stringify(obj),{'Content-Type':'application/json; charset=utf-8'});}
function allowed(req){
  const host=String(req.headers.host||'').toLowerCase();
  if(host!==`${HOST}:${PORT}`&&host!==`localhost:${PORT}`)return false;
  const origin=req.headers.origin;
  return !origin||allowedOrigins.has(origin);
}
function readBody(req){return new Promise((resolve,reject)=>{const chunks=[];let size=0;req.on('data',c=>{size+=c.length;if(size>2*1024*1024){reject(new Error('Request body too large'));req.destroy();return;}chunks.push(c);});req.on('end',()=>resolve(Buffer.concat(chunks)));req.on('error',reject);});}
function upstream(req,res,target,headers={},bodyOverride=null){
  readBody(req).then(original=>{
    let body=bodyOverride===null?original:bodyOverride;
    const h={accept:req.headers.accept||'application/json',...headers};
    if(req.headers['content-type'])h['content-type']=req.headers['content-type'];
    if(body.length)h['content-length']=body.length;
    const u=new URL(target),opts={hostname:u.hostname,port:u.port||443,path:u.pathname+u.search,method:req.method,headers:h};
    const up=https.request(opts,r=>{res.writeHead(r.statusCode||502,{'Content-Type':r.headers['content-type']||'application/json','Cache-Control':'no-store'});r.pipe(res);});
    up.on('error',e=>json(res,502,{errorMessage:'proxy: '+e.message}));
    if(body.length)up.write(body);up.end();
  }).catch(e=>json(res,413,{errorMessage:e.message||'Invalid request body'}));
}
function pathAfter(url,prefix){return url.pathname.slice(prefix.length-1)+url.search;}
function brokerRoute(name,req,res,url){
  let host='',prefix='',headers={};
  if(name==='zerodha'){
    if(!has('ZERODHA_API_KEY','ZERODHA_ACCESS_TOKEN'))return json(res,503,{errorMessage:'Zerodha credentials are missing from .env'});
    host='api.kite.trade';headers={'X-Kite-Version':'3','Authorization':'token '+val('ZERODHA_API_KEY')+':'+val('ZERODHA_ACCESS_TOKEN')};
  }else if(name==='groww'){
    if(!has('GROWW_ACCESS_TOKEN'))return json(res,503,{errorMessage:'Groww credentials are missing from .env'});
    host='growwbroking.com';prefix='/brokerage/v1';headers={'Authorization':'Bearer '+val('GROWW_ACCESS_TOKEN')};if(val('GROWW_API_KEY'))headers['X-API-Key']=val('GROWW_API_KEY');
  }else if(name==='upstox'){
    if(!has('UPSTOX_ACCESS_TOKEN'))return json(res,503,{errorMessage:'Upstox order access token is missing from .env'});
    host='api.upstox.com';headers={'Authorization':'Bearer '+val('UPSTOX_ACCESS_TOKEN'),'Accept':'application/json'};
  }else if(name==='angel'){
    if(!has('ANGELONE_API_KEY','ANGELONE_ACCESS_TOKEN'))return json(res,503,{errorMessage:'Angel One credentials are missing from .env'});
    host='apiconnect.angelbroking.com';headers={'Authorization':'Bearer '+val('ANGELONE_ACCESS_TOKEN'),'X-UserType':'USER','X-SourceID':'WEB','X-ClientLocalIP':'127.0.0.1','X-ClientPublicIP':'127.0.0.1','X-MACAddress':'00:00:00:00:00:00','X-PrivateKey':val('ANGELONE_API_KEY')};
  }else return json(res,404,{errorMessage:'Unknown broker'});
  const rest=url.pathname.slice(`/broker/${name}`.length)||'/';
  const target='https://'+host+prefix+rest+url.search;
  upstream(req,res,target,headers);
}
async function aiRoute(provider,req,res){
  if(req.method!=='POST')return json(res,405,{errorMessage:'Use POST'});
  const body=await readBody(req).catch(e=>null);if(!body)return json(res,400,{errorMessage:'Invalid request body'});
  let input;try{input=JSON.parse(body.toString('utf8'));}catch(e){return json(res,400,{errorMessage:'Expected JSON'});}
  const system=String(input.system||''),user=String(input.user||'');if(!user)return json(res,400,{errorMessage:'A user message is required'});
  let target,headers,bodyOut,geminiModels=null;
  if(provider==='claude'){
    if(!has('ANTHROPIC_API_KEY'))return json(res,503,{errorMessage:'ANTHROPIC_API_KEY is not configured in .env'});
    target='https://api.anthropic.com/v1/messages';headers={'x-api-key':val('ANTHROPIC_API_KEY'),'anthropic-version':'2023-06-01','content-type':'application/json'};
    bodyOut=JSON.stringify({model:val('ANTHROPIC_MODEL')||'claude-sonnet-4-20250514',max_tokens:800,system,messages:[{role:'user',content:user}]});
  }else if(provider==='gemini'){
    if(!has('GEMINI_API_KEY'))return json(res,503,{errorMessage:'GEMINI_API_KEY is not configured in .env'});
    const configuredModel=val('GEMINI_MODEL'),primary=configuredModel&&configuredModel!=='gemini-2.5-flash'?configuredModel:'gemini-3.5-flash-lite',fallback=val('GEMINI_FALLBACK_MODEL')||'gemini-3.6-flash';geminiModels=[...new Set([primary,fallback])];
    target='https://generativelanguage.googleapis.com/v1beta/models/'+encodeURIComponent(primary)+':generateContent';headers={'x-goog-api-key':val('GEMINI_API_KEY'),'content-type':'application/json'};
    bodyOut=JSON.stringify({contents:[{parts:[{text:system+'\n\n'+user}]}],generationConfig:{maxOutputTokens:800}});
  }else if(provider==='openai'){
    if(!has('OPENAI_API_KEY'))return json(res,503,{errorMessage:'OPENAI_API_KEY is not configured in .env'});
    target='https://api.openai.com/v1/chat/completions';headers={'Authorization':'Bearer '+val('OPENAI_API_KEY'),'content-type':'application/json'};
    bodyOut=JSON.stringify({model:val('OPENAI_MODEL')||'gpt-4o-mini',max_tokens:800,messages:[{role:'system',content:system},{role:'user',content:user}]});
  }else return json(res,404,{errorMessage:'Unknown AI provider'});
  if(provider==='gemini'){
    let last={status:502,body:{error:{message:'Gemini service did not return a response.'}}},failedModel=geminiModels[0];
    for(let mi=0;mi<geminiModels.length;mi++){
      const model=geminiModels[mi],url='https://generativelanguage.googleapis.com/v1beta/models/'+encodeURIComponent(model)+':generateContent';failedModel=model;
      for(let attempt=0;attempt<2;attempt++){
        const result=await postJson(url,headers,bodyOut);last=result;
        if(result.status>=200&&result.status<300)return json(res,result.status,result.body);
        const transient=[408,429,502,503,504].includes(result.status)||result.status>=500;
        if(attempt===0&&transient){await new Promise(resolve=>setTimeout(resolve,900));continue;}
        break;
      }
      const retryable=[404,408,429,502,503,504].includes(last.status)||last.status>=500;
      if(!retryable||mi===geminiModels.length-1)break;
    }
    const detail=last.body?.error?.message||last.body?.errorMessage||JSON.stringify(last.body).slice(0,240);return json(res,last.status||502,{...last.body,error:{...(last.body?.error||{}),message:'Gemini failed on '+failedModel+' after retry/fallback. '+detail}});
  }
  // Forward a generated provider request without re-reading the already consumed browser body.
  const u=new URL(target),h={...headers,'content-length':Buffer.byteLength(bodyOut)};
  const up=https.request({hostname:u.hostname,port:443,path:u.pathname+u.search,method:'POST',headers:h},r=>{const chunks=[];r.on('data',c=>chunks.push(c));r.on('end',()=>json(res,r.statusCode||502,(()=>{let x=Buffer.concat(chunks).toString('utf8');try{return JSON.parse(x);}catch(e){return{errorMessage:x.slice(0,500)};}})()));});
  up.on('error',e=>json(res,502,{errorMessage:'AI proxy: '+e.message}));up.end(bodyOut);
}

function postJson(target,headers,body){
  return new Promise(resolve=>{const u=new URL(target),req=https.request({hostname:u.hostname,port:443,path:u.pathname+u.search,method:'POST',headers:{...headers,'content-length':Buffer.byteLength(body)}},r=>{const chunks=[];let size=0;r.on('data',c=>{size+=c.length;if(size<=1024*1024)chunks.push(c);});r.on('end',()=>{const raw=Buffer.concat(chunks).toString('utf8');let parsed;try{parsed=JSON.parse(raw);}catch(e){parsed={error:{message:raw.slice(0,500)}};}resolve({status:r.statusCode||502,body:parsed});});});req.setTimeout(45000,()=>req.destroy(new Error('Gemini request timed out')));req.on('error',e=>resolve({status:502,body:{error:{message:'Gemini proxy: '+String(e.message||e).slice(0,200)}}}));req.end(body);});
}

const upstoxAttempts=new Map();
async function finishUpstox(code){
  const body=new URLSearchParams({code,client_id:val('UPSTOX_CLIENT_ID'),client_secret:val('UPSTOX_CLIENT_SECRET'),redirect_uri:val('UPSTOX_REDIRECT_URI'),grant_type:'authorization_code'}).toString();
  return new Promise((resolve,reject)=>{
    const req=https.request('https://api.upstox.com/v2/login/authorization/token',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded','Accept':'application/json','Content-Length':Buffer.byteLength(body)}},res=>{
      let raw='';res.setEncoding('utf8');res.on('data',c=>{raw+=c;if(raw.length>65536)req.destroy(new Error('Unexpected token response'));});
      res.on('end',()=>{try{const d=JSON.parse(raw);if(res.statusCode!==200||!d.access_token)throw new Error('Upstox token exchange failed.');resolve(d.access_token);}catch(e){reject(e);}});
    });req.setTimeout(20000,()=>req.destroy(new Error('Upstox login timed out.')));req.on('error',reject);req.end(body);
  });
}
const srv=http.createServer(async(req,res)=>{
  if(!allowed(req))return json(res,403,{errorMessage:'Only the local Reimagined Winner page may use this backend.'});
  const origin=req.headers.origin;if(origin&&allowedOrigins.has(origin))res.setHeader('Access-Control-Allow-Origin',origin);
  if(req.method==='OPTIONS')return send(res,204,'',CORS);
  const url=new URL(req.url,'http://127.0.0.1');
  if(req.method==='GET'&&url.pathname==='/mutual-nav'){
    try{return json(res,200,{items:await mutualNav.findNav(url.searchParams.get('q')||'',url.searchParams.get('code')||''),source:'AMFI India'});}
    catch(e){return json(res,503,{errorMessage:e.message||'AMFI NAV unavailable.'});}
  }
  if(req.method==='GET'&&url.pathname==='/market-news'){
    try{return json(res,200,await marketNews.getNews(url.searchParams.get('topic')||'indices',url.searchParams.get('symbol')||''));}
    catch(e){return json(res,503,{errorMessage:e.message||'News feed unavailable.'});}
  }
  if(req.method==='GET'&&(url.pathname==='/'||url.pathname==='/app'||url.pathname==='/reimagined-winner.html')){
    try{return send(res,200,fs.readFileSync(path.join(__dirname,'reimagined-winner.html')),{...CORS,'Content-Type':'text/html; charset=utf-8','Content-Security-Policy':"default-src 'self' https: data: blob:; script-src 'self' 'unsafe-inline' https:; style-src 'self' 'unsafe-inline' https:; img-src 'self' https: data:; connect-src 'self' https: wss:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'"});}catch(e){return json(res,500,{errorMessage:'Could not read reimagined-winner.html'});}
  }
  if(req.method==='GET'&&url.pathname==='/reimagined-winner-icon.png'){
    try{return send(res,200,fs.readFileSync(path.join(__dirname,'reimagined-winner-icon.png')),{...CORS,'Content-Type':'image/png'});}catch(e){return json(res,404,{errorMessage:'App icon not found'});}
  }
  if(req.method==='GET'&&url.pathname==='/reimagined-winner-icon.svg'){
    try{return send(res,200,fs.readFileSync(path.join(__dirname,'reimagined-winner-icon.svg')),{...CORS,'Content-Type':'image/svg+xml; charset=utf-8'});}catch(e){return json(res,404,{errorMessage:'App icon not found'});}
  }
  if(req.method==='GET'&&url.pathname==='/market-views.js'){
    try{return send(res,200,fs.readFileSync(path.join(__dirname,'market-views.js')),{...CORS,'Content-Type':'text/javascript; charset=utf-8'});}catch(e){return json(res,404,{errorMessage:'Market views module not found'});}
  }
  if(req.method==='GET'&&url.pathname==='/market-research.js'){
    try{return send(res,200,fs.readFileSync(path.join(__dirname,'market-research.js')),{...CORS,'Content-Type':'text/javascript; charset=utf-8'});}catch(e){return json(res,404,{errorMessage:'Market research module not found'});}
  }
  if(req.method==='GET'&&url.pathname==='/ping')return json(res,200,{app:'reimagined-winner-local-backend',ok:true,port:PORT,features:['env','env-editor','ai','brokers','dhan','upstox','yf','portfolio-research','turtle-soup']});
  if(req.method==='GET'&&url.pathname==='/config')return json(res,200,configStatus());
  if(req.method==='GET'&&url.pathname==='/auth/upstox/start'){
    if(!has('UPSTOX_CLIENT_ID','UPSTOX_CLIENT_SECRET','UPSTOX_REDIRECT_URI'))return send(res,503,'Set the Upstox client ID, secret and redirect URI in the configuration editor.',{'Content-Type':'text/plain; charset=utf-8'});
    const expected='http://'+req.headers.host+'/auth/upstox/callback';
    if(val('UPSTOX_REDIRECT_URI')!==expected)return send(res,400,'Register '+expected+' with Upstox and set UPSTOX_REDIRECT_URI to that exact address.',{'Content-Type':'text/plain; charset=utf-8'});
    for(const [k,t] of upstoxAttempts)if(Date.now()-t>600000)upstoxAttempts.delete(k);
    const state=crypto.randomBytes(24).toString('hex');upstoxAttempts.set(state,Date.now());
    const target=new URL('https://api.upstox.com/v2/login/authorization/dialog');
    target.search=new URLSearchParams({response_type:'code',client_id:val('UPSTOX_CLIENT_ID'),redirect_uri:expected,state}).toString();
    return send(res,302,'',{'Location':target.toString()});
  }
  if(req.method==='GET'&&url.pathname==='/auth/upstox/callback'){
    const state=url.searchParams.get('state')||'',at=upstoxAttempts.get(state),code=url.searchParams.get('code');upstoxAttempts.delete(state);
    if(!at||Date.now()-at>600000||!code)return send(res,400,'Upstox login expired or was cancelled. Start again.',{'Content-Type':'text/plain; charset=utf-8'});
    try{const token=await finishUpstox(code);writeEnvValues({...readEnvValues(),UPSTOX_ACCESS_TOKEN:token});return send(res,302,'',{'Location':'/?upstox=connected'});}
    catch(e){return send(res,502,'Upstox login could not be completed. Start again.',{'Content-Type':'text/plain; charset=utf-8'});}
  }

  if(req.method==='POST'&&url.pathname==='/auth/google'){
    if(!has('GOOGLE_CLIENT_ID'))return json(res,503,{errorMessage:'Set GOOGLE_CLIENT_ID in .env and restart the backend.'});
    const raw=await readBody(req).catch(()=>null);if(raw===null)return json(res,400,{errorMessage:'Could not read Google sign-in request.'});
    try{const body=JSON.parse(raw.toString('utf8')),user=await verifyGoogleIdToken(body.credential);return json(res,200,{ok:true,user:{name:user.name,email:user.email,picture:user.picture}});}
    catch(e){return json(res,401,{errorMessage:String(e.message||'Google sign-in failed').slice(0,200)});}
  }
  if(req.method==='GET'&&url.pathname==='/config/values')return json(res,200,{ok:true,values:readEnvValues()});
  if(req.method==='POST'&&url.pathname==='/config/values'){
    const raw=await readBody(req).catch(e=>null);if(raw===null)return json(res,400,{errorMessage:'Could not read configuration request.'});
    try{const body=JSON.parse(raw.toString('utf8')),count=writeEnvValues(body.values);return json(res,200,{ok:true,count,restartRequired:Number(process.env.PORT||8765)!==PORT,config:configStatus()});}
    catch(e){return json(res,400,{errorMessage:'Configuration was not saved: '+String(e.message||'invalid request').slice(0,180)});}
  }
  const ai=url.pathname.match(/^\/ai\/(claude|gemini|openai)$/);if(ai)return aiRoute(ai[1],req,res);
  const broker=url.pathname.match(/^\/broker\/(zerodha|groww|upstox|angel)(\/.*)?$/);if(broker)return brokerRoute(broker[1],req,res,url);
  const dk='/dhan/',uk='/upstox/',yk='/yf/';
  if(url.pathname.startsWith(dk)){
    if(!has('DHAN_CLIENT_ID','DHAN_ACCESS_TOKEN'))return json(res,503,{errorMessage:'Dhan credentials are missing from .env'});
    let body=null;if(['POST','PUT'].includes(req.method)){
      const raw=await readBody(req).catch(e=>null);if(raw===null)return json(res,400,{errorMessage:'Could not read request body'});
      if(raw.length&&String(req.headers['content-type']||'').includes('application/json')){try{const j=JSON.parse(raw.toString('utf8'));if(j&&typeof j==='object'&&!j.dhanClientId)j.dhanClientId=val('DHAN_CLIENT_ID');body=Buffer.from(JSON.stringify(j));}catch(e){body=raw;}}else body=raw;
    }
    const target='https://api.dhan.co'+pathAfter(url,dk);
    const u=new URL(target),h={'access-token':val('DHAN_ACCESS_TOKEN'),'client-id':val('DHAN_CLIENT_ID'),'content-type':req.headers['content-type']||'application/json'};
    if(req.method==='GET'||req.method==='HEAD')body=Buffer.alloc(0);if(body===null)body=Buffer.alloc(0);if(body.length)h['content-length']=body.length;
    const up=https.request({hostname:u.hostname,port:443,path:u.pathname+u.search,method:req.method,headers:h},r=>{res.writeHead(r.statusCode||502,{'Content-Type':r.headers['content-type']||'application/json','Cache-Control':'no-store'});r.pipe(res);});
    up.on('error',e=>json(res,502,{errorMessage:'proxy: '+e.message}));if(body.length)up.write(body);up.end();return;
  }
  if(url.pathname.startsWith(uk)){
    const streamAuthorize=url.pathname.includes('/v3/feed/market-data-feed/authorize');
    const token=streamAuthorize?(val('UPSTOX_ACCESS_TOKEN')||val('UPSTOX_ANALYTICS_TOKEN')):(val('UPSTOX_ANALYTICS_TOKEN')||val('UPSTOX_ACCESS_TOKEN'));if(!token)return json(res,503,{errorMessage:'Upstox token is missing from .env'});
    return upstream(req,res,'https://api.upstox.com'+pathAfter(url,uk),{'Authorization':'Bearer '+token,'Accept':'application/json'});
  }
  if(url.pathname.startsWith(yk))return upstream(req,res,'https://query1.finance.yahoo.com'+pathAfter(url,yk),{'user-agent':UA,'accept':'application/json'});
  json(res,404,{errorMessage:'Route not found'});
});
srv.on('error',e=>{console.error('Proxy error: '+e.message);process.exitCode=1;});
srv.listen(PORT,HOST,()=>console.log(`Reimagined Winner backend at http://${HOST}:${PORT}/ · loaded ${envCount} .env entries · Ctrl+C to stop`));
