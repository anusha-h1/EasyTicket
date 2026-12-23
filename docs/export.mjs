import fs from 'node:fs'
const spec=JSON.parse(fs.readFileSync('docs/openapi.json','utf8').replace(/^\uFEFF/,''))
const sample={email:'guest@example.test',password:'{{password}}',role:'CUSTOMER',name:'Asha',city:'Bengaluru',interests:'Concerts',token:'{{resetCode}}',showId:1,seats:[2],bookingId:1,method:'UPI',success:true,txn:'{{txn}}',code:'EASY10',title:'Monsoon Live',age:'12+',duration:120,category:1,language:'English',description:'An evening of music',venue:1,rows:6,columns:10,state:'Karnataka',address:'12 Park Rd',regular:199,premium:350,vip:499,rating:5,comment:'Great music',quantity:1,eventId:1,kind:'PERCENT',amount:10,minimum:100,cap:150,quota:100,firstOnly:false,reason:'Schedule conflict',confirm:false,opens:'2026-01-01T00:00:00Z',closes:'2030-04-02T10:00:00Z',starts:'2030-04-02T11:00:00Z',expires:'2030-04-01T00:00:00Z'}
let groups={},lines=[]
for(let [path,methods] of Object.entries(spec.paths)){
 for(let [method,op] of Object.entries(methods)){
 const tag=path.split('/')[2],name=method.toUpperCase()+' '+path
 const ref=op.requestBody?.content?.['application/json']?.schema||Object.values(op.requestBody?.content||{})[0]?.schema
 const schema=spec.components.schemas?.[ref?.$ref?.split('/').pop()]||ref
 let body=schema?Object.fromEntries(Object.keys(schema.properties||{name:''}).map(k=>[k,sample[k]??''])):undefined
 if(path.endsWith('/verify')&&tag==='tickets')body.code='{{ticketId}}'
 if(path.endsWith('register'))body.email='demo{{$timestamp}}@example.test'
 if(path.endsWith('/cancel'))body={reason:sample.reason}
 const request={method:method.toUpperCase(),url:'{{baseUrl}}'+path.replaceAll('{id}','{{id}}'),header:[],...(tag==='auth'?{auth:{type:'noauth'}}:{})}
 if(body){request.header.push({key:'Content-Type',value:'application/json'});request.body={mode:'raw',raw:JSON.stringify(body,null,2)}}
 let tests=['pm.test("No server error", () => pm.expect(pm.response.code).below(500))']
 if(path.endsWith('/login'))tests.push('if(pm.response.code===200)pm.collectionVariables.set("token",pm.response.json().token)')
 if(path.endsWith('/payments/create'))tests.push('if(pm.response.code===200)pm.collectionVariables.set("txn",pm.response.json().txn)')
 ;(groups[tag]??=[]).push({name,request,event:[{listen:'test',script:{type:'text/javascript',exec:tests}}]})
 lines.push('| '+name+' | '+(body?'\x60'+JSON.stringify(body)+'\x60':'—')+' |')
 }
}
const postman={info:{name:'EasyTicket',schema:'https://schema.getpostman.com/json/collection/v2.1.0/collection.json'},auth:{type:'bearer',bearer:[{key:'token',value:'{{token}}',type:'string'}]},variable:Object.entries({baseUrl:'http://localhost:8080',token:'',password:'',id:'1',ticketId:'1',txn:'',resetCode:''}).map(([key,value])=>({key,value})),item:Object.entries(groups).map(([name,item])=>({name,item}))}
fs.writeFileSync('postman/EasyTicket.postman_collection.json',JSON.stringify(postman,null,2))
fs.writeFileSync('docs/api-documentation.md',`# EasyTicket HTTP API

${lines.length} operations exported from the running Spring Boot server. See [OpenAPI](openapi.json) and /swagger-ui/index.html.

Set baseUrl and password locally. Login saves the bearer token. Change email to switch roles. Replace example IDs with values from your own database. Do not run management actions in bulk. The collection covers each method, not a sequenced test script.

Public reads include catalog, events and show inventory. Customers own bookings, tickets and social data. Organizer and admin routes require corresponding privileges. Admins also have organizer access. Authentication is stateless. Use Bearer in the Authorization header. Tokens expire in one hour.

GET /api/events/search accepts q, city, language, category name, date (IST), min, max, rating, sort (date, price, popularity, rating), page (zero based) and size (1–100). GET /api/events/{id}/shows returns show IDs. GET /api/shows/{id}/seats returns inventory IDs. Use those IDs for seats, never physical seat numbers.

For example a reservation returns HTTP 201 with {"id":42}. A conflicting request returns HTTP 409 with message "A seat is no longer available. Please choose again." Use booking ID 42 for the coupon and payment steps. Payment creation returns the server transaction identifier txn. Send that exact identifier with success true or false to resolve the simulation. Replaying the attempt returns its stored result. A delayed capture is refunded. GET /api/bookings/42 includes items, ticket references and server secondsLeft. PDF downloads require authentication.

Use ISO 8601 with UTC offsets for write requests. Show DATETIME values without an offset represent UTC. Money is in INR. For password changes token means the current password. For resets it means the emailed reset code. The review, scan, and coupon operations enforce eligibility server-side.

| Operation | Example JSON |
|---|---|
`+lines.join('\n')+'\n')
console.log(lines.length)
