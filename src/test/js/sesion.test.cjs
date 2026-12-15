const {test}=require('node:test');
const assert=require('node:assert/strict');
const {readFileSync}=require('node:fs');
const {JSDOM,VirtualConsole}=require('jsdom');
const root='src/main/resources/static/';
const tick=()=>new Promise(r=>setImmediate(r));
const perfil={usuarioId:1,rol:'admin',barberoId:null,nombre:'Administración QA',correo:'admin@example.test'};

function entorno(){
  // location.reload no está implementado en jsdom: se ignora su aviso.
  const consola=new VirtualConsole();
  const dom=new JSDOM(readFileSync(root+'admin.html','utf8'),{runScripts:'outside-only',url:'http://localhost:8080/admin.html',virtualConsole:consola});
  const w=dom.window,d=w.document,$=id=>d.getElementById(id);
  w.setInterval=()=>0;
  const llamadas=[],eventos=[];
  let vigente=true;
  const res=(status,data)=>({status,ok:status<400,json:async()=>JSON.parse(JSON.stringify(data))});
  w.fetch=async(url,op={})=>{
    const method=op.method||'GET',auth=op.headers?.Authorization;
    llamadas.push({url,method,auth,body:op.body&&JSON.parse(op.body)});
    if(url==='/api/sesion'&&method==='POST'){
      const b=JSON.parse(op.body);
      if(b.correo!=='admin@example.test'||b.contrasena!=='clave-correcta')return res(401,{mensaje:'No autorizado'});
      return res(200,{accessToken:'jwt-qa',tokenType:'Bearer',expiresIn:3600,perfil});
    }
    if(url==='/api/sesion')return vigente&&auth==='Bearer jwt-qa'?res(200,perfil):res(401,{mensaje:'Inicia sesión para continuar.'});
    throw Error('ruta inesperada '+url);
  };
  for(const n of ['barberia:sesion-iniciada','barberia:sesion-invalidada'])d.addEventListener(n,()=>eventos.push(n));
  for(const n of ['api','sesion'])w.eval(readFileSync(root+'js/'+n+'.js','utf8'));
  const entrar=(correo,clave)=>{
    $('adminUser').value=correo;$('adminPass').value=clave;
    $('adminLoginForm').dispatchEvent(new w.Event('submit',{cancelable:true}));
  };
  return {w,d,$,llamadas,eventos,entrar,caducar:()=>{vigente=false;},close:()=>w.close()};
}

test('sin token no consulta la sesión y muestra el acceso',async()=>{
  const e=entorno();try{
    await tick();
    assert.equal(e.llamadas.length,0);
    assert.equal(e.$('adminLoginSection').style.display,'');
    assert.equal(e.$('adminMainPanel').style.display,'none');
  }finally{e.close();}
});

test('credenciales incorrectas no guardan token',async()=>{
  const e=entorno();try{
    e.entrar('admin@example.test','otra');await tick();await tick();
    assert.equal(e.$('loginError').textContent,'Correo o contraseña incorrectos.');
    assert.equal(e.w.api.tieneToken(),false);
    assert.equal(e.$('adminPass').value,'');
  }finally{e.close();}
});

test('el login guarda el JWT solo en memoria y lo envía como Bearer',async()=>{
  const e=entorno();try{
    e.entrar(' admin@example.test ','clave-correcta');await tick();await tick();
    const login=e.llamadas.find(x=>x.method==='POST');
    assert.deepEqual(login.body,{correo:'admin@example.test',contrasena:'clave-correcta',panel:'admin'});
    assert.equal(login.auth,undefined);
    assert.equal(e.w.api.tieneToken(),true);
    assert.deepEqual({...e.w.api.autorizacion()},{Authorization:'Bearer jwt-qa'});
    assert.equal(e.$('adminMainPanel').style.display,'');
    assert.equal(e.$('adminGreeting').textContent,'Administración QA');
    assert.deepEqual(e.eventos,['barberia:sesion-iniciada']);
    // Ni localStorage, ni sessionStorage, ni cookies.
    assert.equal(e.w.localStorage.length,0);
    assert.equal(e.w.sessionStorage.length,0);
    assert.equal(e.d.cookie,'');
    e.w.dispatchEvent(new e.w.Event('focus'));await tick();await tick();
    assert.equal(e.llamadas.at(-1).auth,'Bearer jwt-qa');
    assert.deepEqual(e.eventos,['barberia:sesion-iniciada']);
  }finally{e.close();}
});

test('un token caducado vuelve al acceso',async()=>{
  const e=entorno();try{
    e.entrar('admin@example.test','clave-correcta');await tick();await tick();
    e.caducar();
    e.w.dispatchEvent(new e.w.Event('focus'));await tick();await tick();
    assert.equal(e.w.api.tieneToken(),false);
    assert.ok(e.eventos.includes('barberia:sesion-invalidada'));
    assert.equal(e.$('adminMainPanel').style.display,'none');
  }finally{e.close();}
});

test('cerrar sesión descarta el token sin llamar al servidor',async()=>{
  const e=entorno();try{
    e.entrar('admin@example.test','clave-correcta');await tick();await tick();
    const antes=e.llamadas.length;
    e.$('logoutBtn').click();await tick();
    assert.equal(e.llamadas.length,antes);
    assert.equal(e.w.api.tieneToken(),false);
    assert.ok(e.eventos.includes('barberia:sesion-invalidada'));
  }finally{e.close();}
});
