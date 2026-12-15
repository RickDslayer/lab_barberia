const {test}=require('node:test');
const assert=require('node:assert/strict');
const {readFileSync}=require('node:fs');
const {JSDOM}=require('jsdom');
const root='src/main/resources/static/', ruta='/api/admin/vacaciones';
const tick=()=>new Promise(r=>setImmediate(r));
const v={id:1,barberoId:11,nombreBarbero:'<b>QA</b>',fechaInicio:'2026-12-20',fechaFin:'2026-12-27',motivo:'<i>privado</i>',estado:'pendiente',creadoEn:'2026-12-13T10:00:00Z',version:'qa-version'};
function entorno(){
  const dom=new JSDOM(readFileSync(root+'admin.html','utf8'),{runScripts:'outside-only',url:'http://localhost:8080/admin.html',pretendToBeVisual:true});
  const w=dom.window,d=w.document,$=id=>d.getElementById(id);
  let filas=[v],perfil={rol:'admin',usuarioId:1},error=null,demora=null,demoraEscritura=null,impacto=0;
  const llamadas=[];
  w.confirm=()=>true;
  const res=(status,data)=>({status,ok:status<400,json:async()=>JSON.parse(JSON.stringify(data))});
  w.fetch=async(url,op={})=>{
    const method=op.method||'GET', body=op.body&&JSON.parse(op.body);
    llamadas.push({url,method,body,auth:op.headers?.Authorization,ifMatch:op.headers?.['If-Match']});
    // Solo vale el JWT de la sesión vigente de la pestaña (qa-<usuarioId>).
    if(op.headers?.Authorization!=='Bearer qa-'+perfil.usuarioId)return res(401,{mensaje:'Token inválido'});
    if(url==='/api/sesion')return res(200,perfil);
    if(url==='/api/admin/barberos')return res(200,[{id:11,nombre:'QA',activo:true},{id:12,nombre:'Histórico',activo:false}]);
    if(url===ruta+'/pendientes/conteo'){if(error?.count){error=null;throw Error('red');}return res(200,{pendientes:filas.filter(x=>x.estado==='pendiente').length});}
    if(method==='GET'){if(demora){const p=demora;demora=null;return p;}return res(200,filas);}
    if(error && !error.count){const e=error;error=null;return res(e.status,e);}
    if(demoraEscritura){const p=demoraEscritura;demoraEscritura=null;return p;}
    const escritura=x=>({...x,citasAfectadas:x.estado==='aprobado'?impacto:null});
    if(method==='POST'){filas=[...filas,{...v,...body,id:2}];return res(201,escritura(filas.at(-1)));}
    if(method==='PUT'){filas=filas.map(x=>x.id===1?{...x,...body}:x);return res(200,escritura(filas[0]));}
    if(method==='PATCH'){filas=filas.map(x=>x.id===1?{...x,estado:body.estado}:x);return res(200,escritura(filas[0]));}
    if(method==='DELETE'){filas=[];return res(204,null);}
    throw Error(url);
  };
  w.eval(readFileSync(root+'js/api.js','utf8'));
  w.api.usarToken('qa-'+perfil.usuarioId);
  w.eval(readFileSync(root+'js/vacaciones-admin.js','utf8'));
  return {w,d,$,llamadas,res,close:()=>w.close(),iniciar:()=>d.dispatchEvent(new w.CustomEvent('barberia:sesion-iniciada',{detail:perfil})),
    verificar:()=>d.dispatchEvent(new w.CustomEvent('barberia:sesion-verificada',{detail:perfil})),
    salir:()=>d.dispatchEvent(new w.Event('barberia:sesion-invalidada')),
    enviar:()=>$('vacForm').dispatchEvent(new w.Event('submit',{cancelable:true})),perfil:p=>{perfil=p;w.api.usarToken('qa-'+p.usuarioId);},fallar:e=>{error=e;},demorar:p=>{demora=p;},impacto:n=>{impacto=n;},demorarEscritura:p=>{demoraEscritura=p;}};
}
test('lista segura, selector, estado esperado, contador y edición',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    assert.match(e.$('openBarbersBtn').textContent,/\(1\)/);
    assert.match(e.$('vacTbody').textContent,/<b>QA<\/b>/);
    assert.equal(e.$('vacTbody').querySelector('b'),null);
    assert.equal(e.$('vacBarbero').options.length,3);
    let botones=e.$('vacTbody').querySelectorAll('button');
    botones[0].click();await tick();
    assert.equal(e.llamadas.find(x=>x.method==='PATCH').body.estadoEsperado,'pendiente');
    assert.equal(e.llamadas.find(x=>x.method==='PATCH').auth,'Bearer qa-1');
    assert.equal(e.$('openBarbersBtn').textContent,'Gestionar barberos');
    botones=e.$('vacTbody').querySelectorAll('button');
    botones[2].click();e.$('vacMotivo').value='nuevo';e.enviar();e.enviar();await tick();
    const puts=e.llamadas.filter(x=>x.method==='PUT');
    assert.equal(puts.length,1);assert.equal(puts[0].body.original.estado,'aprobado');
    assert.equal(puts[0].body.motivo,'nuevo');assert.equal(puts[0].auth,'Bearer qa-1');
    e.$('vacTbody').querySelectorAll('button')[3].click();await tick();
    assert.equal(e.llamadas.find(x=>x.method==='DELETE').ifMatch,'"qa-version"');
    assert.equal(e.$('vacTbody').children.length,0);
  }finally{e.close();}
});
test('creación, errores, recuperación 409 y conteo desconocido',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    e.$('vacBarbero').value='12';e.$('vacInicio').value='2026-12-20';e.$('vacFin').value='2026-12-27';
    e.fallar({status:400,mensaje:'Revisa',errores:{motivo:'Demasiado largo'}});
    e.enviar();await tick();assert.match(e.$('vacMotivo').closest('.field').textContent,/Demasiado largo/);
    e.enviar();await tick();assert.equal(e.$('vacTbody').children.length,2);
    e.fallar({status:409,mensaje:'Cambió en otra sesión'});e.$('vacTbody').querySelector('button').click();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/Cambió/);
    e.fallar({count:true});e.verificar();await tick();
    assert.equal(e.$('openBarbersBtn').title,'Conteo no disponible');
    e.salir();assert.equal(e.$('vacTbody').children.length,0);assert.equal(e.$('vacFormSave').disabled,true);
  }finally{e.close();}
});
test('sesión antigua no escribe con token de nuevo administrador',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();e.perfil({rol:'admin',usuarioId:2});
    e.$('vacTbody').querySelector('button').click();await tick();
    assert.equal(e.llamadas.filter(x=>x.method==='PATCH').length,0);
    // El panel antiguo nunca envía el token de la nueva sesión.
    assert.ok(e.llamadas.every(x=>x.auth!=='Bearer qa-2'||!x.url.startsWith(ruta)));
    assert.equal(e.$('vacTbody').children.length,0);
  }finally{e.close();}
});

test('impacto real de la respuesta en PATCH, POST y PUT; no hay consultas de citas',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    e.impacto(1);
    e.$('vacTbody').querySelectorAll('button')[0].click();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/Hay 1 cita activa/);
    assert.equal(e.$('openBarbersBtn').textContent,'Gestionar barberos');
    e.verificar();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/Hay 1 cita activa/);
    e.impacto(3);
    e.$('vacTbody').querySelectorAll('button')[2].click();e.enviar();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/Hay 3 citas activas/);
    e.impacto(0);
    e.$('vacBarbero').value='12';e.$('vacInicio').value='2026-12-20';e.$('vacFin').value='2026-12-27';e.$('vacEstado').value='aprobado';
    e.enviar();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/No hay citas afectadas/);
    e.$('vacTbody').querySelectorAll('button')[1].click();await tick();
    assert.doesNotMatch(e.$('vacAdminMensaje').textContent,/citas afectadas|citas? activas?/);
    assert.ok(e.llamadas.every(x=>[ruta,ruta+'/pendientes/conteo','/api/sesion','/api/admin/barberos',ruta+'/1',ruta+'/1/estado'].includes(x.url)));
    assert.equal(e.llamadas.filter(x=>x.method!=='GET').length,4);
  }finally{e.close();}
});
test('un conflicto no presenta impacto y una sesión invalidada limpia el aviso',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();e.impacto(2);
    e.fallar({status:409,mensaje:'Solicitud modificada'});
    e.$('vacTbody').querySelectorAll('button')[0].click();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/Solicitud modificada/);
    assert.doesNotMatch(e.$('vacAdminMensaje').textContent,/citas activas/);
    e.$('vacTbody').querySelectorAll('button')[0].click();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/Hay 2 citas activas/);
    e.salir();assert.equal(e.$('vacAdminMensaje').textContent,'');
  }finally{e.close();}
});

test('respuesta de aprobación tardía no reaparece al invalidar sesión',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    let resolver;
    e.demorarEscritura(new Promise(r=>{resolver=r;}));
    e.$('vacTbody').querySelectorAll('button')[0].click();await tick();
    assert.equal(e.llamadas.filter(x=>x.method==='PATCH').length,1);
    e.salir();
    resolver(e.res(200,{...v,estado:'aprobado',citasAfectadas:3}));
    await tick();
    assert.equal(e.$('vacAdminMensaje').textContent,'');
    assert.equal(e.$('vacTbody').children.length,0);
    assert.equal(e.$('vacFormSave').disabled,true);
  }finally{e.close();}
});
test('alta pendiente no muestra impacto y una recarga fallida conserva el aviso aprobado',async()=>{
  const e=entorno();try{
    e.iniciar();await tick();
    e.$('vacBarbero').value='12';e.$('vacInicio').value='2026-12-20';e.$('vacFin').value='2026-12-27';e.$('vacEstado').value='pendiente';
    e.enviar();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/registradas/);
    assert.doesNotMatch(e.$('vacAdminMensaje').textContent,/citas/);
    e.impacto(2);
    e.fallar({count:true});
    e.$('vacTbody').querySelectorAll('button')[0].click();await tick();
    assert.match(e.$('vacAdminMensaje').textContent,/Hay 2 citas activas/);
    assert.equal(e.$('openBarbersBtn').title,'Conteo no disponible');
  }finally{e.close();}
});
