package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import java.time.Instant;

// Credenciales en texto plano para el ejercicio local (A-03).
// @DynamicUpdate: al registrar un ingreso solo se escribe ultimo_ingreso, de modo que
// no se pisa un cambio de contraseña hecho a la vez desde el panel de administración.
@Entity
@Table(name = "usuarios")
@DynamicUpdate
public class Usuarios {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 100, unique = true)
    private String correo;

    @Column(length = 128)
    private String contrasena;

    // Último inicio de sesión. hibernate.jdbc.time_zone=UTC lo guarda en UTC en el DATETIME.
    @Column(name = "ultimo_ingreso")
    private Instant ultimoIngreso;

    protected Usuarios() {
    }

    public Usuarios(String correo, String contrasena) {
        asignarCredenciales(correo, contrasena);
    }

    // Una cuenta importada puede tener correo o contraseña vacíos: queda pendiente de aprovisionar.
    public boolean tieneCredenciales() {
        return correo != null && contrasena != null;
    }

    public boolean sinCredenciales() {
        return correo == null && contrasena == null;
    }

    public void asignarCredenciales(String correo, String contrasena) {
        this.correo = correo;
        this.contrasena = contrasena;
    }

    // Una cuenta importada sin credenciales nunca coincide.
    public boolean tieneContrasena(String candidata) {
        return contrasena != null && contrasena.equals(candidata);
    }

    public void registrarIngreso(Instant momento) {
        this.ultimoIngreso = momento;
    }

    public Long getId() {
        return id;
    }

    public String getCorreo() {
        return correo;
    }

    public Instant getUltimoIngreso() {
        return ultimoIngreso;
    }
}
