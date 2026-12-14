(() => {
  const admin = document.getElementById('adminLoginForm');
  const rol = admin ? 'admin' : 'barbero';
  const form = admin || document.getElementById('loginForm');
  const entrada = document.getElementById(admin ? 'adminLoginSection' : 'loginSection');
  const panel = document.getElementById(admin ? 'adminMainPanel' : 'barberDashboard');
  const saludo = document.getElementById(admin ? 'adminGreeting' : 'barberGreeting');
  const nombre = admin ? saludo : document.getElementById('barberNameText');
  const entrar = form.querySelector('button[type=submit]');
  const mensaje = document.getElementById('loginError');
  const clave = form.querySelector('input[type=password]');
  const correo = form.querySelector('input[type=email]');
  const salir = document.getElementById('logoutBtn');
  const aviso = 'barberia:sesion';
  let usuario;
  let revision = 0;
  let ocupada = false;

  function aplicar(perfil) {
    const visible = perfil?.rol === rol;
    if (usuario !== undefined && (!visible || usuario !== perfil.usuarioId)) {
      document.dispatchEvent(new Event('barberia:sesion-invalidada'));
      panel.style.display = 'none';
      location.reload();
      return;
    }

    const nueva = visible && usuario === undefined;
    usuario = visible ? perfil.usuarioId : undefined;
    entrada.style.display = visible ? 'none' : '';
    panel.style.display = visible ? '' : 'none';
    saludo.style.display = salir.style.display = visible ? '' : 'none';
    nombre.textContent = visible ? perfil.nombre : '';
    // Avisa a los módulos del panel para que carguen sus datos.
    if (nueva) document.dispatchEvent(new CustomEvent('barberia:sesion-iniciada', { detail: perfil }));
    if (visible) document.dispatchEvent(new CustomEvent('barberia:sesion-verificada', { detail: perfil }));
  }

  async function consultar() {
    if (ocupada) return;
    const solicitud = ++revision;
    try {
      const respuesta = await fetch('/api/sesion', { cache: 'no-store' });
      const perfil = respuesta.ok ? await respuesta.json() : null;
      if (solicitud === revision) aplicar(perfil);
    } catch {
      if (solicitud === revision) aplicar(null);
    }
  }

  async function enviar(metodo, datos) {
    const solicitud = await fetch('/api/sesion/csrf', { cache: 'no-store' });
    if (!solicitud.ok) throw new Error('No se pudo establecer la sesión.');
    const { headerName, token } = await solicitud.json();
    return fetch('/api/sesion', {
      method: metodo,
      headers: { [headerName]: token, 'Content-Type': 'application/json' },
      body: datos === undefined ? undefined : JSON.stringify(datos)
    });
  }

  function avisar() {
    try {
      localStorage.setItem(aviso, crypto.randomUUID());
    } catch {
      // La consulta periódica también detecta cambios de sesión.
    }
  }

  form.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (ocupada) return;
    ++revision;
    ocupada = entrar.disabled = true;
    mensaje.textContent = '';
    try {
      const respuesta = await enviar('POST', {
        correo: correo.value.trim(), contrasena: clave.value, panel: rol
      });
      if (respuesta.status === 401) throw new Error('Correo o contraseña incorrectos.');
      if (respuesta.status === 403) throw new Error('La cuenta no tiene acceso a este panel.');
      if (respuesta.status === 400) throw new Error('Revisa el correo y la contraseña.');
      if (!respuesta.ok) throw new Error('No se pudo iniciar sesión.');
      aplicar(await respuesta.json());
      avisar();
    } catch (error) {
      mensaje.textContent = error.message;
    } finally {
      clave.value = '';
      ocupada = entrar.disabled = false;
    }
  });

  salir.addEventListener('click', async () => {
    if (ocupada) return;
    ++revision;
    ocupada = salir.disabled = true;
    try {
      const respuesta = await enviar('DELETE');
      if (!respuesta.ok && respuesta.status !== 401) throw new Error();
      avisar();
      aplicar(null);
    } catch {
      alert('No se pudo cerrar la sesión. Intenta nuevamente.');
    } finally {
      ocupada = salir.disabled = false;
    }
  });

  window.addEventListener('storage', evento => {
    if (evento.key === aviso) {
      document.dispatchEvent(new Event('barberia:sesion-invalidada'));
      consultar();
    }
  });
  window.addEventListener('focus', consultar);
  window.addEventListener('pageshow', evento => {
    if (evento.persisted) consultar();
  });
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden) consultar();
  });
  setInterval(consultar, 15_000);
  consultar();
  entrar.disabled = false;
})();
