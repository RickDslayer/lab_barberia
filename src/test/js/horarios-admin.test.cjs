const {test} = require('node:test');
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {JSDOM} = require('jsdom');
const root = 'src/main/resources/static/';
const tick = () => new Promise(r => setImmediate(r));
const ruta = '/api/admin/barberos';

function entorno() {
  const dom = new JSDOM(readFileSync(root+'admin.html','utf8'), {runScripts:'outside-only',url:'http://localhost:8080/admin.html'});
  const w=dom.window, d=w.document, $=id=>d.getElementById(id);
  w.setTimeout=()=>0; w.confirm=()=>true;
  const llamadas=[];
  let fallo=true;
  const horarios=[{diaSemana:0,horaInicio:'09:00:00',horaFin:'12:00:00',activo:true},
    {diaSemana:1,horaInicio:'09:00:00',horaFin:'12:00:00',activo:true},
    {diaSemana:1,horaInicio:'14:00:00',horaFin:'18:00:00',activo:true},
    {diaSemana:2,horaInicio:'09:00:00',horaFin:'19:00:00',activo:false}];
  let filas=[{id:17,nombre:'Barbero QA',telefono:null,activo:true,horarios}];
  const responder=(status,data)=>({status,ok:status<400,json:async()=>JSON.parse(JSON.stringify(data))});
  w.fetch=async(url,op={})=>{
    const method=op.method||'GET', body=op.body?JSON.parse(op.body):null;
    llamadas.push({url,method,body});
    // Todas las peticiones del panel llevan el JWT de la sesión.
    assert.equal(op.headers.Authorization,'Bearer qa');
    if(method==='GET')return responder(200,filas);
    if(method==='POST'){ const b={id:91,...body,horarios:[]}; filas.push(b);return responder(201,b); }
    const id=Number(url.split('/')[4]), b=filas.find(x=>x.id===id);
    if(url.endsWith('/horario')){
      if(fallo){fallo=false;return responder(400,{mensaje:'Jornada inválida'});}
      const dias=new Set(body.map(d=>d.dia));
      b.horarios=b.horarios.filter(h=>!dias.has(h.diaSemana)).concat(body.flatMap(d=>d.bloques.map(h=>({diaSemana:d.dia,horaInicio:h.inicio+':00',horaFin:h.fin+':00',activo:d.activo}))));
      return responder(200,b.horarios);
    }
    Object.assign(b,body);return responder(200,b);
  };
  w.eval(readFileSync(root+'js/api.js','utf8'));
  w.api.usarToken('qa');
  w.eval(readFileSync(root+'js/barberos-admin.js','utf8'));
  const enviar=()=> $('barberForm').dispatchEvent(new w.Event('submit',{cancelable:true}));
  return {w,d,$,llamadas,enviar,filas:()=>filas,close:()=>dom.window.close()};
}

test('alta y fallo de jornada: conserva editor e ID, reintenta sin duplicar POST',async()=>{
  const e=entorno();
  try {
    e.$('newBarberBtn').click();
    e.$('barberNombre').value='Nuevo QA';
    const lunes=e.d.querySelector('#barberHorario [data-dia="1"]');
    lunes.querySelectorAll('.horario-bloque input')[1].value='12:00';
    e.enviar();e.enviar();await tick();
    assert.match(e.$('f-barber-horario').querySelector('.field__error').textContent,/ID 91/);
    assert.equal(lunes.querySelectorAll('.horario-bloque input')[1].value,'12:00');
    e.enviar();await tick();
    assert.equal(e.llamadas.filter(x=>x.method==='POST').length,1);
    assert.equal(e.llamadas.filter(x=>x.url===ruta+'/91/horario').length,2);
    assert.equal(e.filas().filter(x=>x.id===91).length,1);
  } finally {e.close();}
});

test('edición sin cambios conserva descanso y domingo; día inactivo mantiene sus horas',async()=>{
  const e=entorno();
  try{
    e.$('openBarbersBtn').click();await tick();
    e.d.querySelector('#barbersTbody [data-accion="editar"]').click();
    assert.equal(e.d.querySelectorAll('#barberHorario [data-dia="1"] .horario-bloque').length,2);
    assert.match(e.d.querySelector('#barberHorario [data-dia="1"] .horario-resumen').textContent,/09:00–18:00/);
    assert.equal(e.d.querySelector('#barberHorario [data-dia="0"] input').disabled,true);
    assert.equal(e.d.querySelector('#barberHorario [data-dia="2"] .dia input').checked,false);
    assert.equal(e.d.querySelector('#barberHorario [data-dia="2"] .horario-bloque input').value,'09:00');
    e.enviar();await tick();
    assert.equal(e.llamadas.filter(x=>x.url.endsWith('/horario')).length,0);
    assert.equal(e.filas()[0].horarios.length,4);
  }finally{e.close();}
});
