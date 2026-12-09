(() => {
  const admin = document.getElementById('adminLoginForm');
  const form = admin || document.getElementById('loginForm');
  const entrar = form.querySelector('button[type=submit]');
  const mensaje = document.getElementById('loginError');
  const clave = form.querySelector('input[type=password]');
  const correo = form.querySelector('input[type=email]');
  const salir = document.getElementById('logoutBtn');

  async function enviar(ruta, datos) {
    const solicitud = await fetch('/api/sesion/csrf');
    if (!solicitud.ok) throw new Error('No se pudo establecer la sesión.');
    const { headerName, token } = await solicitud.json();
    return fetch(ruta, {
      method: 'POST',
      headers: { [headerName]: token, 'Content-Type': 'application/json' },
      body: datos === undefined ? undefined : JSON.stringify(datos)
    });
  }

  form.addEventListener('submit', async evento => {
    evento.preventDefault();
    entrar.disabled = true;
    mensaje.textContent = '';
    try {
      const respuesta = await enviar('/api/sesion', {
        correo: correo.value.trim(), contrasena: clave.value, panel: admin ? 'admin' : 'barbero'
      });
      if (respuesta.status === 401) throw new Error('Correo o contraseña incorrectos.');
      if (respuesta.status === 403) throw new Error('La cuenta no tiene acceso a este panel.');
      if (respuesta.status === 400) throw new Error('Revisa el correo y la contraseña.');
      if (!respuesta.ok) throw new Error('No se pudo iniciar sesión.');
      const perfil = await respuesta.json();
      document.getElementById(admin ? 'adminLoginSection' : 'loginSection').style.display = 'none';
      document.getElementById(admin ? 'adminMainPanel' : 'barberDashboard').style.display = '';
      const saludo = document.getElementById(admin ? 'adminGreeting' : 'barberGreeting');
      (admin ? saludo : document.getElementById('barberNameText')).textContent = perfil.nombre;
      saludo.style.display = '';
      salir.style.display = '';
    } catch (error) {
      mensaje.textContent = error.message;
    } finally {
      clave.value = '';
      entrar.disabled = false;
    }
  });

  salir.addEventListener('click', async () => {
    salir.disabled = true;
    try {
      const respuesta = await enviar('/api/sesion/salir');
      if (!respuesta.ok) throw new Error('No se pudo cerrar la sesión.');
      location.reload();
    } catch {
      alert('No se pudo cerrar la sesión. Intenta nuevamente.');
      salir.disabled = false;
    }
  });

  entrar.disabled = false;
})();
