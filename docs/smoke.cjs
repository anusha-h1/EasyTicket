// Exercise the exported collection without mutating any existing account or booking.
const fs=require('node:fs')
const newman=require('newman')
const collection=JSON.parse(fs.readFileSync('postman/EasyTicket.postman_collection.json','utf8'))
const target=process.env.SMOKE_URL||'http://127.0.0.1:8080'
if(!/^http:\/\/127\.0\.0\.1:\d+$/.test(target))throw Error('Use a local demo only')
for(const folder of collection.item)for(const item of folder.item){
 const req=item.request
 const path=req.url.replace('{{baseUrl}}','')
 const read=req.method==='GET'&&/^\/api\/(events|catalog|shows)/.test(path)
 const auth=path.startsWith('/api/auth/')
 if(auth)req.body.raw='{}'
 const expected=read?200:auth?400:401
 item.event[0].script.exec=['pm.test("Expected '+expected+'",()=>pm.response.to.have.status('+expected+'))']
 req.auth={type:'noauth'}
}
newman.run({collection,envVar:[{key:'baseUrl',value:target}],reporters:[],timeoutRequest:20000},(err,s)=>{
 if(err)throw err
 for(const f of s.run.failures)console.log(f.source.name,f.error.message)
 console.log(s.run.stats)
 if(s.run.failures.length)process.exitCode=1
})
