(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const form = $('vacForm'), tbody = $('vacTbody');
  if (!form || !tbody || !$('vacFormSave')) return;
  const ruta = '/api/admin/vacaciones', save = $('vacFormSave'), reset = $('vacFormReset');
  const empty = $('vacEmpty'), mensaje = $('vacAdminMensaje'), tab = document.querySelector('[data-tab="tab-vacaciones"]');
  const abrir = $('openBarbersBtn');
  const campos = {barberoId:$('vacBarbero'), fechaInicio:$('vacInicio'), fechaFin:$('vacFin'), motivo:$('vacMotivo'), estado:$('vacEstado')};
  const estados = {pendiente:['Pendiente','badge--pending'], aprobado:['Aprobado','badge--done'], rechazado:['Rechazado','badge--cancel']};
  let sesion = null, editando = null, ocupado = false, filas = [], contador = null;
  const vigente = s => !!s && sesion === s && !s.abort.signal.aborted;
  const opciones = s => ({signal:s.abort.signal, proteccionSesion:s.token});
  const avisar = t => { mensaje.textContent = t; };
  function errores(datos = {}) {
    for (const [nombre,input] of Object.entries(campos)) {
      const campo = input.closest('.field'), texto = datos[nombre] || '';
      campo.classList.toggle('has-error', !!texto);
      const etiqueta = campo.querySelector('.field__error');
      if (etiqueta) etiqueta.textContent = texto;
      input.setAttribute('aria-invalid', String(!!texto));
    }
  }
  function indicador(n) {
    contador = n;
    const sufijo = n === null ? '' : n ? ' (' + n + ')' : '';
    abrir.textContent = 'Gestionar barberos' + sufijo;
    tab.textContent = 'Vacaciones' + sufijo;
    const nota = n === null ? 'Conteo no disponible' : n + ' solicitudes pendientes';
    abrir.title = tab.title = nota;
  }
  function controles() {
    save.disabled = ocupado || !sesion?.token;
    reset.disabled = ocupado;
    Object.values(campos).forEach(n => n.disabled = ocupado || !sesion?.token);
    for (const b of tbody.querySelectorAll('button')) b.disabled = ocupado || !sesion?.token || b.hidden;
  }
  function limpiar() {
    editando = null; form.reset(); campos.barberoId.value = ''; errores();
    $('vacFormTitle').textContent = 'Nuevas vacaciones';
    save.textContent = 'Agregar vacaciones'; reset.hidden = true;
  }
  function invalidar() {
    if (sesion) sesion.abort.abort();
    sesion = null; ocupado = false; filas = [];
    limpiar(); tbody.replaceChildren();
    campos.barberoId.replaceChildren(new Option('Selecciona un barbero',''));
    empty.hidden = false; empty.style.display = ''; empty.textContent = 'Inicia sesión para consultar vacaciones.';
    indicador(null); avisar(''); controles();
  }
  function pintar(datos) {
    filas = datos;
    tbody.replaceChildren();
    for (const v of filas) {
      const nodo = $('vacationRowTemplate').content.cloneNode(true);
      nodo.querySelector('[data-label="Barbero"]').textContent = v.nombreBarbero;
      nodo.querySelector('[data-label="Fechas"]').textContent = v.fechaInicio + ' – ' + v.fechaFin;
      nodo.querySelector('[data-label="Motivo"]').textContent = v.motivo || '—';
      const badge = nodo.querySelector('.badge'), estado = estados[v.estado];
      badge.textContent = estado?.[0] || v.estado;
      if (estado) badge.classList.add(estado[1]);
      const [aprobar,rechazar,editar,eliminar] = nodo.querySelectorAll('button');
      aprobar.hidden = v.estado === 'aprobado'; rechazar.hidden = v.estado === 'rechazado';
      aprobar.addEventListener('click', () => decidir(v,'aprobado'));
      rechazar.addEventListener('click', () => decidir(v,'rechazado'));
      editar.addEventListener('click', () => editarFila(v));
      eliminar.addEventListener('click', () => borrar(v));
      tbody.append(nodo);
    }
    empty.hidden = filas.length > 0; empty.style.display = filas.length ? 'none' : '';
    empty.textContent = 'No hay vacaciones.'; controles();
  }
  function selector(barberos) {
    const anterior = campos.barberoId.value;
    campos.barberoId.replaceChildren(new Option('Selecciona un barbero',''), ...barberos.map(b =>
      new Option(b.nombre + (b.activo ? '' : ' (inactivo)'), String(b.id))));
    campos.barberoId.value = anterior;
    if (!campos.barberoId.value) campos.barberoId.value = '';
  }
  async function verificar(s) {
    const perfil = await api.get('/api/sesion', opciones(s));
    if (!vigente(s)) return false;
    if (perfil?.rol !== 'admin' || perfil.usuarioId !== s.usuarioId) { invalidar(); return false; }
    return true;
  }
  function fallo(s,e) {
    if (!vigente(s)) return;
    if (e.status === 401 || e.status === 403) { invalidar(); avisar('Sesión no autorizada. Inicia sesión de nuevo.'); return; }
    errores(e.errores); avisar(e.message || 'No se pudo completar la operación.');
  }
  async function cargar(s, completa = false) {
    if (!vigente(s) || !s.token) return;
    if (s.lectura) {
      if (!completa || s.completa) return s.lectura;
      await s.lectura;
      if (!vigente(s)) return;
      if (s.lectura) return cargar(s, completa);
    }
    const trabajo = (async () => {
      try {
        const [conteo, datos, barberos] = await Promise.all([
          api.get(ruta+'/pendientes/conteo', opciones(s)),
          completa ? api.get(ruta, opciones(s)) : null,
          completa ? api.get('/api/admin/barberos', opciones(s)) : null
        ]);
        if (!vigente(s) || !await verificar(s)) return;
        indicador(conteo.pendientes);
        if (completa) { selector(barberos); pintar(datos); }
      } catch(e) {
        if (vigente(s)) {
          indicador(null); fallo(s,e);
          if (vigente(s) && completa) { empty.hidden = false; empty.style.display = ''; empty.textContent = 'No se pudieron actualizar las vacaciones.'; }
        }
      }
    })();
    s.lectura = trabajo; s.completa = completa;
    try { await trabajo; } finally { if (s.lectura === trabajo) { s.lectura = null; s.completa = false; } }
  }
  function refrescar(completa = false) {
    if (!ocupado && sesion?.token) return cargar(sesion, completa);
  }
  async function iniciar(perfil) {
    if (perfil?.rol !== 'admin' || perfil.usuarioId == null) { if (sesion) invalidar(); return; }
    if (sesion?.usuarioId === perfil.usuarioId) return;
    invalidar();
    const s = sesion = {usuarioId:perfil.usuarioId, abort:new AbortController()};
    try {
      if (!await verificar(s)) return;
      s.token = await api.proteccionSesion({signal:s.abort.signal});
      if (!vigente(s) || !await verificar(s)) return;
      controles(); await cargar(s,true);

    } catch(e) { fallo(s,e); if (vigente(s)) { const t = mensaje.textContent; invalidar(); avisar(t); } }
  }
  function editarFila(v) {
    if (ocupado || !sesion?.token) return;
    limpiar(); editando = v;
    campos.barberoId.value = String(v.barberoId);
    campos.fechaInicio.value = v.fechaInicio; campos.fechaFin.value = v.fechaFin;
    campos.motivo.value = v.motivo || ''; campos.estado.value = v.estado;
    $('vacFormTitle').textContent = 'Editar vacaciones';
    save.textContent = 'Guardar cambios'; reset.hidden = false;
  }
  function warnCitas(cantidad) {
    if (!Number.isSafeInteger(cantidad) || cantidad < 0) return 'No se pudo obtener el conteo de citas afectadas.';
    if (cantidad === 0) return 'No hay citas afectadas.';
    if (cantidad === 1) return 'Hay 1 cita activa dentro de este intervalo que requiere revisión desde la agenda administrativa.';
    return 'Hay ' + cantidad + ' citas activas dentro de este intervalo. Revísalas desde la agenda administrativa.';
  }
  async function mutar(operacion, texto) {
    const s = sesion;
    if (!vigente(s) || ocupado || !s.token) return;
    ocupado = true; controles(); errores(); avisar('');
    try {
      if (s.lectura) await s.lectura;
      if (!vigente(s) || !await verificar(s)) return;
      const resultado = await operacion(opciones(s));
      if (!vigente(s) || !await verificar(s)) return;
      const exito = resultado?.estado === 'aprobado' ? texto + ' ' + warnCitas(resultado.citasAfectadas) : texto;
      limpiar(); avisar(exito);
      await cargar(s,true);
      // Un fallo al refrescar no convierte una escritura confirmada en una operación fallida.
      // Si se invalidó la sesión, no restaurar datos de la sesión anterior.
      if (vigente(s) && mensaje.textContent !== exito) avisar(exito + ' ' + mensaje.textContent);
    } catch(e) {
      fallo(s,e);
      if (vigente(s) && (e.status === 409 || e.status === 404)) {
        limpiar(); await cargar(s,true);
      }
    } finally { if (vigente(s)) { ocupado = false; controles(); } }
  }
  form.addEventListener('submit', e => {
    e.preventDefault();
    const original = editando;
    const datos = {barberoId:campos.barberoId.value ? Number(campos.barberoId.value) : null,
      fechaInicio:campos.fechaInicio.value || null, fechaFin:campos.fechaFin.value || null,
      motivo:campos.motivo.value || null, estado:campos.estado.value};
    mutar(o => original ? api.put(ruta+'/'+original.id,{...datos,original},o) : api.post(ruta,datos,o),
      original ? 'Vacaciones actualizadas.' : 'Vacaciones registradas.');
  });
  function decidir(v,estado) {
    if (ocupado || !sesion?.token || !confirm('¿Cambiar a '+estado+' las vacaciones de '+v.nombreBarbero+'?')) return;
    mutar(o => api.patch(ruta+'/'+v.id+'/estado',{estadoEsperado:v.estado,estado,original:v},o), 'Vacaciones '+estado+'s.');
  }
  function borrar(v) {
    if (ocupado || !sesion?.token || !confirm('¿Eliminar las vacaciones de '+v.nombreBarbero+'?')) return;
    mutar(o => api.delete(ruta+'/'+v.id+'?estadoEsperado='+encodeURIComponent(v.estado), {...o, ifMatch:'"'+v.version+'"'}), 'Vacaciones eliminadas.');
  }
  reset.addEventListener('click', () => { if (!ocupado) limpiar(); });
  abrir.addEventListener('click', () => refrescar(true));
  tab.addEventListener('click', () => refrescar(true));
  document.addEventListener('barberia:barberos-actualizados', () => refrescar(true));
  document.addEventListener('barberia:sesion-iniciada', e => iniciar(e.detail));
  // El monitor común verifica sesión cada 15 segundos y al recuperar foco.
  document.addEventListener('barberia:sesion-verificada', e => {
    if (sesion?.usuarioId !== e.detail?.usuarioId || e.detail?.rol !== 'admin') return iniciar(e.detail);
    if (!document.hidden) refrescar(!$('tab-vacaciones').hidden && $('barbersModal').classList.contains('is-open'));
  });
  document.addEventListener('barberia:sesion-invalidada', invalidar);
  save.removeAttribute('title'); invalidar();
})();
