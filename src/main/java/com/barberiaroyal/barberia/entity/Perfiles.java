package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;

// Perfil de la cuenta: comparte el id con su usuario. barbero queda vacío para el admin.
@Entity
@Table(name = "perfiles")
public class Perfiles {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id")
    private Usuarios usuario;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false, columnDefinition = "enum('admin','barbero')")
    private String rol;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "barbero_id", unique = true)
    private Barberos barbero;

    // Identificador de Supabase de un perfil importado.
    @Column(name = "uuid_origen", unique = true, columnDefinition = "char(36)")
    private String uuidOrigen;

    protected Perfiles() {
    }

    public static Perfiles barbero(Usuarios usuario, Barberos barbero) {
        return new Perfiles(usuario, barbero.getNombre(), "barbero", barbero);
    }

    public static Perfiles admin(Usuarios usuario, String nombre) {
        return new Perfiles(usuario, nombre, "admin", null);
    }

    private Perfiles(Usuarios usuario, String nombre, String rol, Barberos barbero) {
        this.usuario = usuario;
        this.nombre = nombre;
        this.rol = rol;
        this.barbero = barbero;
    }

    public boolean esBarbero() {
        return "barbero".equals(rol);
    }

    // El barbero se muestra con el nombre vigente de su ficha, no con el copiado al crear la cuenta.
    public String nombreVisible() {
        return esBarbero() && barbero != null ? barbero.getNombre() : nombre;
    }

    public Long getId() {
        return id;
    }

    public Usuarios getUsuario() {
        return usuario;
    }

    public String getRol() {
        return rol;
    }

    public Barberos getBarbero() {
        return barbero;
    }
}
