// Pruebas de comportamiento del adaptador real y del módulo de servicios con DOM/fetch simulados.
// Ejecutar desde la raíz: node --test src/test/js/servicios-admin.test.cjs
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const vm = require('node:vm');
const script = name => readFileSync(`src/main/resources/static/js/${name}.js`, 'utf8');
const tick = () => new Promise(resolve => setImmediate(resolve));

function entorno() {
  class Elemento {
    constructor() {
      this.value = ''; this.textContent = ''; this.checked = false; this.hidden = false;
      this.disabled = false; this.dataset = {}; this.events = {}; this.children = [];
      this.classes = new Set(); this.classList = {add: x => this.classes.add(x), remove: x => this.classes.delete(x), toggle: (x,v) => v ? this.classes.add(x) : this.classes.delete(x)};
      this.parts = new Map();
    }
    addEventListener(n,f) { this.events[n] = f; }
    fire(n) { this.events[n]?.({preventDefault(){}}); }
    querySelector(q) { if (!this.parts.has(q)) this.parts.set(q,new Elemento()); return this.parts.get(q); }
    querySelectorAll(q) { return q === 'button' ? this.children.flatMap(t => t.buttons || []) : []; }
    setAttribute() {} focus() {} reset() {} insertAdjacentHTML() {}
    replaceChildren() { this.children = []; }
    append(x) { this.children.push(x); }
  }
  const nodes = new Map();
  const $ = id => { if (!nodes.has(id)) nodes.set(id,new Elemento()); return nodes.get(id); };
  const crearFila = () => {
    const tr = new Elemento(); tr.cells = Array.from({length:6}, () => new Elemento());
    tr.buttons = Array.from({length:3},() => new Elemento()); tr.querySelectorAll = () => tr.buttons;
    return tr;
  };
  $('serviceRowTemplate').content = {firstElementChild:{cloneNode:crearFila}};
  $('serviceForm').hidden = true;
  $('serviceForm').querySelector = q => q.includes(':checked') ? {value:'scissors'} : new Elemento();
  $('servActivo').checked = true;
  let rows = [{id:17,nombre:'Corte',precio:9999999,precioExacto:'9999999.000000000001',duracionMinutos:30,descripcion:null,icono:null,activo:true}];
  let fallo = null, llamadas = [], eventos = [], confirmaciones = [];
  const responder = (status, data) => ({status,ok:status>=200&&status<300,json:async()=>data});
  const fetch = async (url,options={}) => {
    const method = options.method || 'GET'; const body = options.body === undefined ? undefined : JSON.parse(options.body);
    llamadas.push({url,method,body,headers:options.headers});
    if (fallo && fallo.url === url && fallo.method === method) {
      const f = fallo; fallo = null;
      if (f.red) throw new TypeError('sin red');
      return responder(f.status, f.data);
    }
    assert.ok(url.startsWith('/api/admin/servicios'));
    // Lecturas y escrituras llevan el JWT de la sesión.
    assert.equal(options.headers.Authorization,'Bearer sintetico');
    if (method === 'GET') return responder(200,rows.map(r=>({...r})));
    if (method === 'POST') { rows.push({id:18,...body}); return responder(201,rows.at(-1)); }
    const id = Number(url.split('/')[4]);
    const row = rows.find(r=>r.id===id);
    if (method === 'DELETE') { rows=rows.filter(r=>r.id!==id); return responder(204,null); }
    Object.assign(row,body); return responder(200,row);
  };
  const document={getElementById:$,dispatchEvent:event=>eventos.push(event.type)};
  const context=vm.createContext({window:{},document,fetch,TypeError,Intl,console,ICONOS:{scissors:'<svg/>'},ICONOS_SERVICIO:[{id:'scissors'}],CustomEvent:class {constructor(type){this.type=type;}},confirm:m=>{confirmaciones.push(m);return true;}});
  vm.runInContext(script('api'),context); context.window.api.usarToken('sintetico');
  vm.runInContext(script('servicios-admin'),context);
  return {$,llamadas,eventos,confirmaciones,fail:f=>fallo=f,filas:()=>rows};
}
const base='/api/admin/servicios';
async function abrir(e){e.$('openServicesBtn').fire('click'); await tick();}
function llenar(e,nombre='Corte nuevo') {
  e.$('servNombre').value=nombre; e.$('servPrecio').value='20000.50'; e.$('servDuracion').value='45';
  e.$('servDescripcion').value=''; e.$('servActivo').checked=true;
}

test('carga, crea sin doble envío, edita por ID, cambia estado y elimina con el token',async()=>{
  const e=entorno(); await abrir(e); assert.equal(e.$('serviceFormSave').disabled,false);
  e.$('newServiceBtn').fire('click'); llenar(e);
  e.$('serviceForm').fire('submit'); e.$('serviceForm').fire('submit'); await tick();
  assert.equal(e.llamadas.filter(x=>x.method==='POST').length,1); assert.equal(e.eventos.length,1);
  let fila=e.$('servicesTbody').children[1]; fila.buttons[0].onclick(); llenar(e,'Corte editado');
  e.$('serviceForm').fire('submit'); await tick();
  assert.ok(e.llamadas.some(x=>x.method==='PUT'&&x.url===base+'/18'));
  fila=e.$('servicesTbody').children[1]; fila.buttons[1].onclick(); await tick();
  assert.equal(e.filas().find(x=>x.id===18).activo,false);
  fila=e.$('servicesTbody').children[1]; fila.buttons[2].onclick(); await tick();
  assert.ok(e.llamadas.some(x=>x.method==='DELETE'&&x.url===base+'/18'));
  assert.equal(e.eventos.length,4); assert.equal(e.filas().length,1);
});
test('el botón Agregar servicio abre y cierra el formulario',async()=>{
  const e=entorno(); await abrir(e);
  assert.equal(e.$('serviceForm').hidden,true);
  e.$('newServiceBtn').fire('click');
  assert.equal(e.$('serviceForm').hidden,false);
  assert.equal(e.$('newServiceBtnText').textContent,'Cerrar formulario');
  e.$('newServiceBtn').fire('click');
  assert.equal(e.$('serviceForm').hidden,true);
  assert.equal(e.$('newServiceBtnText').textContent,'Agregar servicio');
});
test('409 de referencia permite desactivar sin borrar',async()=>{
  const e=entorno(); await abrir(e);
  e.fail({url:base+'/17',method:'DELETE',status:409,data:{mensaje:'Asociado a citas',errores:{id:'Asociado'}}});
  e.$('servicesTbody').children[0].buttons[2].onclick(); await tick();
  assert.equal(e.filas().length,1); assert.equal(e.filas()[0].activo,false);
  assert.equal(e.eventos.length,1); assert.equal(e.confirmaciones.length,2);
});
test('400 identifica el campo y no dispara actualización',async()=>{
  const e=entorno(); await abrir(e); llenar(e);
  e.fail({url:base,method:'POST',status:400,data:{mensaje:'Datos inválidos',errores:{nombre:'Nombre inválido'}}});
  e.$('serviceForm').fire('submit'); await tick();
  assert.equal(e.$('f-serv-nombre').querySelector('.field__error').textContent,'Nombre inválido');
  assert.equal(e.eventos.length,0); assert.equal(e.$('serviceFormSave').disabled,false);
});
test('error de red al cargar y sesión expirada bloquean las acciones',async()=>{
  const e=entorno(); e.fail({url:base,method:'GET',red:true}); await abrir(e);
  assert.match(e.$('servicesEmpty').textContent,/conexión/i); assert.equal(e.$('serviceFormSave').disabled,true);
  await abrir(e); llenar(e);
  e.fail({url:base,method:'POST',status:401,data:{mensaje:'Inicia sesión'}});
  e.$('serviceForm').fire('submit'); await tick();
  assert.equal(e.eventos.length,0); assert.equal(e.$('newServiceBtn').disabled,true);
});
test('si se guarda pero falla la recarga, informa del éxito y emite el evento',async()=>{
  const e=entorno(); await abrir(e); llenar(e);
  e.fail({url:base,method:'GET',red:true}); e.$('serviceForm').fire('submit'); await tick();
  assert.match(e.$('servicesMessage').textContent,/Cambios guardados, pero no se pudo recargar/);
  assert.equal(e.eventos.length,1); assert.equal(e.filas().length,2);
});

test('la edición transmite el decimal exacto importado sin convertirlo a Number',async()=>{
  const e=entorno(); await abrir(e);
  e.$('servicesTbody').children[0].buttons[0].onclick();
  assert.equal(e.$('servPrecio').value,'9999999.000000000001');
  e.fail({url:base+'/17',method:'PUT',status:400,data:{mensaje:'Datos inválidos',errores:{precio:'Máximo dos decimales'}}});
  e.$('serviceForm').fire('submit'); await tick();
  assert.equal(e.llamadas.find(x=>x.method==='PUT').body.precio,'9999999.000000000001');
  assert.equal(e.$('f-serv-precio').querySelector('.field__error').textContent,'Máximo dos decimales');
  assert.equal(e.eventos.length,0);
});
