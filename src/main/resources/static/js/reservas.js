(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const hoy = new Date(new Date().toLocaleDateString('sv-SE', {timeZone:'America/Bogota'}) + 'T12:00:00');
  const limite = new Date(hoy);
  limite.setDate(hoy.getDate() + 100);
  let mes = new Date(hoy.getFullYear(), hoy.getMonth(), 1);
  let ids = [], dias = [], franjas = [];
  let fecha = '', hora = '', barbero = null;
  let consulta = 0, cargando = false, enviando = false, terminado = false;

  function limpiarHora() {
    hora = '';
    barbero = null;
  }

  function opcion(plantilla, valor, marcado, elegir) {
    const boton = $(plantilla).content.firstElementChild.cloneNode(true);
    boton.dataset.opcion = valor;
    boton.classList.toggle('is-selected', marcado);
    boton.setAttribute('aria-checked', String(marcado));
    boton.onclick = elegir;
    return boton;
  }

  function mostrar(aviso = '') {
    $('calPrev').disabled = mes <= new Date(hoy.getFullYear(), hoy.getMonth(), 1);
    $('calNext').disabled = mes >= new Date(limite.getFullYear(), limite.getMonth(), 1);
    const foco = document.activeElement.dataset.opcion;
    renderCalendar(mes, dias, fecha, dia => {
      fecha = dia;
      limpiarHora();
      actualizar();
    });

    const turno = franjas.find(f => f.inicio === hora);
    if (!turno) limpiarHora();
    if (!turno?.barberos.some(b => b.id === barbero?.id)) barbero = null;

    $('slots').replaceChildren();
    for (const f of franjas) {
      const boton = opcion('slotTemplate', f.inicio, f === turno, () => {
        hora = f.inicio;
        barbero = null;
        mostrar();
      });
      boton.textContent = f.inicio;
      boton.title = f.inicio + ' – ' + f.fin;
      $('slots').append(boton);
    }
    $('slotsHint').textContent = aviso || (!ids.length ? 'Elige los servicios.' :
      !dias.length ? 'Sin cupos este mes.' : !fecha ? 'Selecciona un día.' :
      !franjas.length ? 'Sin cupos este día.' :
      'Horarios disponibles entre ' + franjas[0].inicio + ' y ' + franjas.at(-1).fin);

    $('horarioTexto').textContent = franjas.length
      ? 'Disponibilidad del ' + fecha + ' · ' + franjas[0].inicio + ' a ' + franjas.at(-1).fin
      : 'Elige tus servicios, día y hora para ver los barberos libres.';
    $('barbers').replaceChildren();
    for (const b of turno?.barberos || []) {
      const boton = opcion('barberCardTemplate', b.id, b.id === barbero?.id, () => {
        barbero = b;
        mostrar();
      });
      boton.querySelector('.service__name').textContent = b.nombre;
      $('barbers').append(boton);
    }
    $('barbersHint').textContent = turno ? 'Elige un barbero.' : 'Primero elige la hora.';
    $('sum-date').textContent = fecha || '—';
    $('sum-time').textContent = turno ? hora + ' – ' + turno.fin : '—';
    $('sum-barber').textContent = barbero?.nombre || '—';
    $('datetime').value = turno ? fecha + ' · ' + $('sum-time').textContent : '';
    $('submitBtn').disabled = enviando || !barbero;
    if (foco) document.querySelector('[data-opcion="' + foco + '"]')?.focus({preventScroll:true});
  }

  async function actualizar(refresco = false) {
    const numero = ++consulta;
    if (!refresco) {
      franjas = [];
      mostrar(ids.length ? 'Cargando disponibilidad…' : '');
    }
    cargando = ids.length > 0;
    if (!cargando) return;
    const periodo = mes.getFullYear() + '-' + String(mes.getMonth()+1).padStart(2, '0');
    const filtro = '&servicioIds=' + ids.join(',');
    try {
      const [calendario, horarios] = await Promise.all([
        api.get('/api/publico/calendario?mes=' + periodo + filtro),
        fecha ? api.get('/api/publico/disponibilidad?fecha=' + fecha + filtro) : []
      ]);
      // Una respuesta antigua no puede sustituir la última selección.
      if (numero !== consulta) return;
      dias = calendario.filter(dia => dia <= limite.toLocaleDateString('sv-SE'));
      franjas = dias.includes(fecha) ? horarios : [];
      mostrar();
    } catch {
      if (numero !== consulta) return;
      franjas = [];
      mostrar('Error al cargar. Reintentaremos en 10 segundos.');
    } finally {
      if (numero === consulta) cargando = false;
    }
  }

  function cambiarMes(paso) {
    mes = new Date(mes.getFullYear(), mes.getMonth() + paso, 1);
    dias = [];
    fecha = '';
    actualizar();
  }
  $('calPrev').onclick = () => cambiarMes(-1);
  $('calNext').onclick = () => cambiarMes(1);
  document.addEventListener('serviciosElegidos', evento => {
    ids = evento.detail;
    dias = [];
    if (!ids.length) fecha = '';
    actualizar();
  });
  setInterval(() => {
    if (ids.length && !cargando && !enviando && !terminado) actualizar(true);
  }, 10000);

  function comprobante(cita) {
    $('c-id').textContent = 'RB-' + cita.id;
    $('c-name').textContent = cita.nombreCliente;
    $('c-barber').textContent = cita.nombreBarbero;
    $('c-date').textContent = cita.fecha;
    $('c-time').textContent = cita.horaInicio + ' – ' + cita.horaFin;
    $('c-service').textContent = cita.servicios.map(s => s.nombre + ' ($' +
      s.precio.toLocaleString('es-CO') + ', ' + s.duracionMinutos + ' min)').join(' + ');
    $('c-duration').textContent = cita.duracionMinutos + ' min';
    $('c-total').textContent = '$' + cita.total.toLocaleString('es-CO');
    $('bookingForm').style.display = 'none';
    $('confirmCard').classList.add('is-visible');
    $('confirmCard').focus();
  }

  $('bookingForm').onsubmit = async evento => {
    evento.preventDefault();
    if (enviando || terminado || !barbero) return;
    enviando = true;
    consulta++;
    cargando = false;
    $('bookingForm').inert = true;
    $('submitBtn').disabled = true;
    $('mensajeReserva').textContent = 'Guardando…';
    try {
      const cita = await api.post('/api/publico/citas', {
        nombre: $('name').value, correo: $('email').value,
        servicioIds: ids, barberoId: barbero.id, fecha, hora
      });
      terminado = true;
      $('mensajeReserva').textContent = '';
      comprobante(cita);
    } catch (error) {
      $('mensajeReserva').textContent = error.message;
      if (error.status === 409) {
        limpiarHora();
        actualizar();
      }
    } finally {
      enviando = false;
      $('bookingForm').inert = false;
      $('submitBtn').disabled = !barbero;
    }
  };

  $('newBooking').onclick = () => {
    terminado = false;
    $('bookingForm').reset();
    $('bookingForm').style.display = '';
    $('confirmCard').classList.remove('is-visible');
    for (const campo of document.querySelectorAll('#confirmCard [id^="c-"]')) campo.textContent = '';
    mes = new Date(hoy.getFullYear(), hoy.getMonth(), 1);
    document.dispatchEvent(new Event('limpiarServicios'));
    $('services').querySelector('button')?.focus();
  };
  mostrar();
})();
