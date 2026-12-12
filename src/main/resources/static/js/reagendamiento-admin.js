(function () {

    const tbody = document.getElementById("tbody");
    const modal = document.getElementById("modal");
    const newDate = document.getElementById("newDate");
    const newTime = document.getElementById("newTime");
    const modalSave = document.getElementById("modalSave");
    const dateErr = document.getElementById("dateErr");

    let citaSeleccionada = null;
    let solicitudOpciones = 0;
    let guardando = false;

    // Consultar las citas desde MySQL.
    async function cargarCitas() {

        try {
            const citas = [];

            for (let pagina = 1; ; pagina++) {

                const respuesta = await fetch(
                    `/api/admin/citas?pagina=${pagina}&limite=100`
                );

                if (!respuesta.ok) {
                    throw new Error("No se pudieron consultar las citas");
                }

                const datos = await respuesta.json();

                citas.push(...datos);

                if (datos.length < 100) {
                    break;
                }
            }

            tbody.replaceChildren();

            citas.forEach(cita => mostrarCita(cita));

            document.getElementById("empty").hidden =
                citas.length > 0;

            document.getElementById("empty").textContent =
                "No hay citas registradas.";

        } catch (error) {

            tbody.replaceChildren();

            document.getElementById("empty").hidden = false;

            document.getElementById("empty").textContent =
                error.message;
        }
    }

    // Mostrar cada cita en la tabla.
    function mostrarCita(cita) {

        const plantilla = document.getElementById(
            "appointmentRowTemplate"
        );

        const fila = plantilla.content.cloneNode(true);

        const celdas = fila.querySelectorAll("td");

        celdas[0].textContent = cita.cliente.nombre;
        celdas[1].textContent = cita.cliente.correo;
        celdas[2].textContent = cita.servicios.join(", ");
        celdas[3].textContent = cita.fecha;

        celdas[4].textContent =
            `${cita.horaInicio} - ${cita.horaFin}`;

        celdas[5].querySelector(".badge").textContent =
            cita.estado;

        const boton = celdas[6].querySelector("button");

        // Solamente las citas pendientes o confirmadas.
        boton.disabled =
            cita.estado !== "pendiente" &&
            cita.estado !== "confirmada";

        boton.addEventListener("click", () => {

            if (!guardando) {
                abrirModal(cita);
            }

        });

        tbody.appendChild(fila);
    }

    // Abrir el formulario de reagendamiento.
    function abrirModal(cita) {

        citaSeleccionada = cita;

        document.getElementById("modalWho").textContent =
            cita.cliente.nombre;

        newDate.value = cita.fecha;

        dateErr.textContent = "";

        modal.classList.add("is-open");

        modal.setAttribute("aria-hidden", "false");

        cargarOpciones();
    }

    // Consultar los horarios disponibles.
    async function cargarOpciones() {

        const solicitud = ++solicitudOpciones;

        newTime.replaceChildren();

        modalSave.disabled = true;

        dateErr.textContent = "";

        newTime.add(new Option("Seleccione una hora", ""));

        if (!citaSeleccionada || !newDate.value) {
            return;
        }

        try {

            const respuesta = await fetch(
                `/api/admin/citas/${citaSeleccionada.id}/opciones` +
                `?fecha=${encodeURIComponent(newDate.value)}`
            );

            if (solicitud !== solicitudOpciones) {
                return;
            }

            if (!respuesta.ok) {

                throw new Error(
                    "La fecha no es válida o la cita no está disponible"
                );
            }

            const horarios = await respuesta.json();

            if (solicitud !== solicitudOpciones) {
                return;
            }

            horarios.forEach(horario => {

                newTime.add(new Option(
                    `${horario.inicio} - ${horario.fin}`,
                    horario.inicio
                ));

            });

            if (horarios.length === 0) {

                dateErr.textContent =
                    "No hay horarios disponibles.";
            }

        } catch (error) {

            if (solicitud === solicitudOpciones) {
                dateErr.textContent = error.message;
            }
        }
    }

    // Guardar el nuevo horario.
    async function guardarHorario() {

        if (!citaSeleccionada || !newDate.value ||
            !newTime.value || guardando) {

            return;
        }

        guardando = true;

        modalSave.disabled = true;
        newDate.disabled = true;
        newTime.disabled = true;

        dateErr.textContent = "";

        const cita = citaSeleccionada;

        try {

            // Obtener el token CSRF.
            const respuestaToken = await fetch(
                "/api/admin/citas/csrf"
            );

            if (!respuestaToken.ok) {

                throw new Error(
                    "No se pudo obtener el token"
                );
            }

            const csrf = await respuestaToken.json();

            // Enviar la solicitud PATCH.
            const respuesta = await fetch(
                `/api/admin/citas/${cita.id}/horario`,
                {
                    method: "PATCH",

                    headers: {
                        "Content-Type": "application/json",
                        [csrf.headerName]: csrf.token
                    },

                    body: JSON.stringify({

                        fecha: newDate.value,
                        hora: newTime.value,

                        original: {

                            fecha: cita.fecha,
                            inicio: cita.horaInicio,
                            fin: cita.horaFin

                        }

                    })
                }
            );

            // Manejar conflictos de horario.
            if (respuesta.status === 409) {

                await cargarCitas();
                await cargarOpciones();

                citaSeleccionada = null;

                dateErr.textContent =
                    "Conflicto de horario. Cierra el formulario " +
                    "y vuelve a seleccionar la cita actualizada.";

                return;
            }

            if (!respuesta.ok) {

                throw new Error(
                    "No se pudo reagendar la cita"
                );
            }

            // Cerrar el formulario.
            modal.classList.remove("is-open");

            modal.setAttribute("aria-hidden", "true");

            citaSeleccionada = null;

            // Actualizar la tabla.
            await cargarCitas();

            alert("Cita reagendada correctamente");

        } catch (error) {

            dateErr.textContent = error.message;

        } finally {

            guardando = false;

            newDate.disabled = false;
            newTime.disabled = false;

            modalSave.disabled =
                !citaSeleccionada || !newTime.value;
        }
    }

    // Eventos del formulario.
    newDate.addEventListener("change", cargarOpciones);

    newTime.addEventListener("change", () => {

        modalSave.disabled =
            !citaSeleccionada || !newTime.value || guardando;

    });

    modalSave.addEventListener("click", guardarHorario);

    // Consultar las citas al abrir el panel.
    document.getElementById("previewOpen")
        .addEventListener("click", cargarCitas);

})();