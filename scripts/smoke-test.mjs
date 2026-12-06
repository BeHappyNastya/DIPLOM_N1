// Run only against a local test database. Creates two accounts and test records.
import assert from 'node:assert/strict';
const base=process.env.API_URL||'http://localhost:3001/api';
async function call(path,method='GET',body,token,expected=200){
  const res=await fetch(base+path,{method,headers:{...(body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:`Bearer ${token}`}:{})},...(body?{body:JSON.stringify(body)}:{}),signal:AbortSignal.timeout(20000)});
  const result=await res.json();assert.equal(res.status,expected,`${method} ${path}: ${JSON.stringify(result)}`);return result;
}
assert.equal((await call('/health')).status,'ok');
const places=await call('/places');assert.ok(places.length>=2);
const a=places[0].attraction_id,b=places[1].attraction_id;
const stamp=Date.now();const password='DemoPassword123!';
async function register(n){const email=`smoke-${stamp}-${n}@example.com`;const body={first_name:`Тэст 中文 ${n}`,email,password,confirmPassword:password,terms:true,allow_messages:true,allow_marketing:false};await call('/auth/register','POST',body);const login=await call('/auth/login','POST',{email,password});const me=await call('/auth/me','GET',undefined,login.accessToken);assert.equal(me.first_name,body.first_name);assert.equal(me.allow_messages,true);return {...me,token:login.accessToken};}
const u=await register(1),v=await register(2);
await call(`/favorites/${a}`,'POST',undefined,u.token);await call(`/favorites/${a}`,'POST',undefined,u.token);assert.equal((await call('/favorites','GET',undefined,u.token)).filter(x=>x.attraction_id===a).length,1);
await call(`/places/${a}/reviews`,'POST',{rating:4,review_text:'Тэст 中文',visited:'2025-01-01'},u.token);await call(`/places/${a}/reviews`,'POST',{rating:5,review_text:'Updated 中文'},u.token,409);
const reviews=await call(`/places/${a}/reviews`);const mine=reviews.filter(x=>x.user_id===u.user_id);assert.equal(mine.length,1);assert.equal(mine[0].rating,4);const review=mine[0].review_id;
await call(`/places/reviews/${review}/comments`,'POST',{comment_text:'Test comment'},v.token);
const route={title:'Тэст 中文',transport:'foot',points:[{attraction_id:a,day_number:1},{attraction_id:b,day_number:2}],plan:{start:'2026-12-10',currency:'BYN',notes:'Тэст',stays:[{days:0,hours:2},{days:0,hours:3}],legs:[{mode:'car',minutes:60,km:100,consumption:8,fuelPrice:2,ticket:'TEST-01',ticketPrice:5}]}};
const saved=await call('/routes','POST',route,u.token);assert.ok(saved.route_id);await call(`/routes/${saved.route_id}`,'PUT',route,u.token);assert.equal((await call('/routes','GET',undefined,u.token)).find(x=>x.route_id===saved.route_id).points.length,2);
const stored=(await call('/routes','GET',undefined,u.token)).find(x=>x.route_id===saved.route_id);const plan=typeof stored.plan==='string'?JSON.parse(stored.plan):stored.plan;assert.equal(Number(plan.summary.cost),21);assert.equal(plan.summary.finalArrival,'2026-12-10 03:00');
await call(`/routes/${saved.route_id}`,'PUT',route,v.token,404);
await call('/profile/companions','POST',{name:'Test companion',notes:'Тэст'},u.token);const ex=await call('/profile/extras','GET',undefined,u.token);assert.equal(ex.companions.length,1);assert.ok(ex.reviews.some(r=>r.review_id===review));await call('/profile/companions/'+ex.companions[0].companion_id,'DELETE',undefined,u.token);
const msg=await call('/messages','POST',{recipient_id:v.user_id,message_text:'Test 中文'},u.token);assert.ok(msg.message_id);assert.ok((await call('/messages','GET',undefined,v.token)).some(x=>x.message_id===msg.message_id));
await call('/auth/me','PATCH',{first_name:v.first_name,allow_messages:false,allow_marketing:false},v.token);await call('/messages','POST',{recipient_id:v.user_id,message_text:'Blocked'},u.token,403);
await call(`/routes/${saved.route_id}`,'DELETE',undefined,u.token);await call(`/places/reviews/${review}`,'DELETE',undefined,u.token);await call(`/favorites/${a}`,'DELETE',undefined,u.token);
assert.ok(!(await call('/routes','GET',undefined,u.token)).some(x=>x.route_id===saved.route_id));
console.log('PASS: database health, Unicode, login, favorites, unique review, comments, route CRUD/ownership, messages/privacy. Test accounts and messages remain.');
