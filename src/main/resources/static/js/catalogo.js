(function () {
  'use strict';

  const services = document.getElementById('services');
  const hint = document.getElementById('servicesHint');
  const template = document.getElementById('serviceCardTemplate');
  const seleccion = new Map();

  function precioEnPesos(precio) {
    return '$' + precio.toLocaleString('es-CO', { maximumFractionDigits: 2 });
  }

  function actualizarResumen() {
    hint.textContent = 'Puedes elegir hasta seis servicios.';
    document.dispatchEvent(new CustomEvent('serviciosElegidos', { detail: [...seleccion.keys()] }));
    const elegidos = Array.from(seleccion.values());
    const minutos = elegidos.reduce((total, servicio) => total + servicio.duracionMinutos, 0);
    const centavos = elegidos.reduce((total, servicio) => total + Math.round(servicio.precio * 100), 0);

    document.getElementById('sum-service').textContent = elegidos.map(servicio => servicio.nombre).join(' + ') || '—';
    document.getElementById('sum-duration').textContent = minutos ? minutos + ' min' : '—';
    document.getElementById('sum-total').textContent = elegidos.length ? precioEnPesos(centavos / 100) : '—';
  }

  function crearTarjeta(servicio) {
    const tarjeta = template.content.firstElementChild.cloneNode(true);
    tarjeta.dataset.serviceId = servicio.id;
    tarjeta.querySelector('.service__icon').innerHTML = iconoServicio(servicio.icono);
    tarjeta.querySelector('.service__name').textContent = servicio.nombre;
    tarjeta.querySelector('.service__meta').textContent = servicio.duracionMinutos + ' min';
    tarjeta.querySelector('.service__price').textContent = precioEnPesos(servicio.precio);

    tarjeta.addEventListener('click', () => {
      const marcar = !seleccion.has(servicio.id);
      if (marcar) {
        if (seleccion.size === 6) {
          hint.textContent = 'Puedes elegir hasta seis servicios.';
          return;
        }
        seleccion.set(servicio.id, servicio);
      } else {
        seleccion.delete(servicio.id);
      }
      tarjeta.classList.toggle('is-selected', marcar);
      tarjeta.setAttribute('aria-checked', String(marcar));
      actualizarResumen();
    });
    return tarjeta;
  }

  async function cargarServicios() {
    hint.textContent = 'Cargando servicios…';
    try {
      const respuesta = await fetch('/api/publico/servicios', { cache: 'no-store' });
      if (!respuesta.ok) {
        throw new Error('HTTP ' + respuesta.status);
      }
      const catalogo = await respuesta.json();
      services.replaceChildren(...catalogo.map(crearTarjeta));
      hint.textContent = catalogo.length
        ? 'Puedes elegir varios servicios.'
        : 'No hay servicios disponibles.';
    } catch {
      hint.textContent = 'No se pudieron cargar los servicios.';
    }
  }

  document.addEventListener('limpiarServicios', () => {
    seleccion.clear();
    for (const tarjeta of services.querySelectorAll('.is-selected')) {
      tarjeta.classList.remove('is-selected');
      tarjeta.setAttribute('aria-checked', 'false');
    }
    actualizarResumen();
  });

  cargarServicios();
})();
