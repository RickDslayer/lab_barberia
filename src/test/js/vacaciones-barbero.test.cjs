const {test}=require('node:test');
const assert=require('node:assert/strict');
const {readFileSync}=require('node:fs');
const {JSDOM}=require('jsdom');
const root='src/main/resources/static/';
const tick=()=>new Promise(r=>setImmediate(r));
const ruta='/api/barbero/vacaciones';
const v={id:1,fechaInicio:'2026-12-20',fechaFin:'2026-12-27',motivo:'<b>QA</b>',estado:'pendiente'};
function entorno(){
  const dom=new JSDOM(readFileSync(root+'barbero.html','utf8'),{runScripts:'outside-only',url:'http://localhost:8080/barbero.html'});
  const w=dom.window,d=w.document,$=id=>d.getElementById(id);
  let filas=[v,{...v,id:2,estado:'aprobado'}], perfil={rol:'barbero',usuarioId:1}, fallo, demora;
  const llamadas=[];
  w.confirm=()=>true;
  const respuesta=(status,data)=>({status,ok:status<400,json:async()=>JSON.parse(JSON.stringify(data))});
  w.fetch=async(url,op={})=>{
    const method=op.method||'GET';
    llamadas.push({url,method,body:op.body&&JSON.parse(op.body),auth:op.headers?.Authorization});
    // Solo vale el JWT de la sesión vigente de la pestaña (qa-<usuarioId>).
    if(op.headers?.Authorization!=='Bearer qa-'+perfil.usuarioId)return respuesta(401,{mensaje:'Token inválido'});
    if(url==='/api/sesion')return respuesta(200,perfil);
    if(fallo){const e=fallo;fallo=null;if(e.status===0)throw Error('red');return respuesta(e.status,e);}
    if(method==='GET'){if(demora){const p=demora;demora=null;return p;}return respuesta(200,filas);}
    if(method==='POST'){filas=[...filas,{...v,...JSON.parse(op.body),id:3}];return respuesta(201,filas.at(-1));}
    if(method==='DELETE'){filas=filas.filter(x=>x.id!==Number(url.split('/').at(-1)));return respuesta(204,null);}
  };
  w.eval(readFileSync(root+'js/api.js','utf8'));
  w.api.usarToken('qa-'+perfil.usuarioId);
  w.eval(readFileSync(root+'js/vacaciones-barbero.js','utf8'));
  return {w,d,$,llamadas, iniciar:()=>d.dispatchEvent(new w.CustomEvent('barberia:sesion-iniciada',{detail:perfil})),
    salir:()=>d.dispatchEvent(new w.Event('barberia:sesion-invalidada')),
    enviar:()=> $('vacForm').dispatchEvent(new w.Event('submit',{cancelable:true})),
    falla:e=>{fallo=e;},demorar:p=>{demora=p;},perfil:p=>{perfil=p;w.api.usarToken('qa-'+p.usuarioId);},respuesta,
    close:()=>w.close()};
}
test('carga personal, fecha civil, estado y texto seguro; retirada solo pendiente',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    assert.equal(e.$('vacTbody').children.length,2);
    assert.match(e.$('vacTbody').textContent,/20\/12\/2026/);
    assert.match(e.$('vacTbody').textContent,/<b>QA<\/b>/);
    assert.equal(e.$('vacTbody').querySelector('b'),null);
    const botones=e.$('vacTbody').querySelectorAll('button');
    assert.equal(botones[0].disabled,false);assert.equal(botones[1].disabled,true);
    botones[0].click();await tick();assert.equal(e.$('vacTbody').children.length,1);
    assert.equal(e.llamadas.filter(x=>x.method==='DELETE').length,1);
  }finally{e.close();}
});
test('POST evita doble envío, errores por campo y fallo de red',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    e.$('vacInicio').value='2026-12-20';e.$('vacFin').value='2026-12-27';
    e.falla({status:400,mensaje:'Revisa',errores:{fechaInicio:'Fecha inválida'}});
    e.enviar();e.enviar();await tick();
    assert.match(e.$('f-vac-inicio').textContent,/Fecha inválida/);
    assert.equal(e.llamadas.filter(x=>x.method==='POST').length,1);
    e.falla({status:0});e.enviar();await tick();assert.match(e.$('vacMensaje').textContent,/conexión/);
    e.enviar();await tick();assert.equal(e.$('vacTbody').children.length,3);
    assert.equal(e.$('vacInicio').value,'');
  }finally{e.close();}
});
test('sesión invalidada descarta respuesta anterior y limpia formulario',async()=>{
  const e=entorno();try{
    let resolver;e.demorar(new Promise(r=>{resolver=r;}));
    e.iniciar();await tick();e.salir();e.perfil({rol:'barbero',usuarioId:2});e.iniciar();
    await tick();const antes=e.$('vacTbody').textContent;
    resolver(e.respuesta(200,[{...v,motivo:'SECRETO ANTERIOR'}]));await tick();
    assert.equal(e.$('vacTbody').textContent,antes);
    e.$('vacMotivo').value='privado';e.salir();
    assert.equal(e.$('vacTbody').children.length,0);assert.equal(e.$('vacMotivo').value,'');
    assert.equal(e.$('vacSave').disabled,true);
  }finally{e.close();}
});
test('sesión expirada durante operación borra lista',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();e.falla({status:401});
    e.enviar();await tick();
    assert.equal(e.$('vacTbody').children.length,0);assert.match(e.$('vacMensaje').textContent,/expiró/);
  }finally{e.close();}
});

test('un panel desactualizado no usa el token de una nueva sesión',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    e.$('vacInicio').value='2026-12-20';e.$('vacFin').value='2026-12-27';
    // La pestaña ya tiene el token de otro usuario; el panel conserva el que capturó al iniciar.
    e.perfil({rol:'barbero',usuarioId:2});
    e.enviar();await tick();
    assert.equal(e.llamadas.find(x=>x.method==='POST').auth,'Bearer qa-1');
    assert.equal(e.$('vacTbody').children.length,0);
    assert.equal(e.$('vacSave').disabled,true);
  }finally{e.close();}
});

test('refresco administrativo conserva formulario personal en edición',async()=>{
  const e=entorno();try{
    Object.defineProperty(e.d,'hidden',{value:false,configurable:true});
    e.iniciar();await tick();
    e.$('vacMotivo').value='Borrador personal';
    e.$('vacInicio').value='2026-12-20';
    e.demorar(Promise.resolve(e.respuesta(200,[{...v,estado:'aprobado'}])));
    e.d.dispatchEvent(new e.w.CustomEvent('barberia:sesion-verificada',{detail:{rol:'barbero',usuarioId:1}}));
    await tick();
    assert.equal(e.$('vacMotivo').value,'Borrador personal');
    assert.equal(e.$('vacInicio').value,'2026-12-20');
    assert.equal(e.$('vacTbody').querySelector('button').disabled,true);
    assert.match(e.$('vacTbody').textContent,/Aprobado/);
  }finally{e.close();}
});
