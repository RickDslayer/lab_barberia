"""Carga local y transaccional de los CSV de negocio de Supabase."""
import argparse
import csv
import os
import re
from collections import Counter
from datetime import date, datetime, timedelta, timezone
from decimal import Decimal
from pathlib import Path
from uuid import UUID

import mysql.connector


def instante(valor):
    fecha = datetime.fromisoformat(valor)
    if fecha.tzinfo is None:
        raise ValueError("instante sin zona horaria")
    return fecha.astimezone(timezone.utc).replace(tzinfo=None)


def hora(valor):
    match = re.fullmatch(r'([01]\d|2[0-4]):([0-5]\d)(?::00(?:\.0+)?)?', valor)
    if not match or valor.startswith("24:") and match[2] != "00":
        raise ValueError("hora inválida o con segundos")
    horas, minutos = map(int, match.groups())
    return timedelta(minutes=horas * 60 + minutos)


def precio(valor):
    numero = Decimal(valor)
    if not numero.is_finite() or not 0 <= numero < 10**18 or numero != round(numero, 12):
        raise ValueError("precio fuera de precisión")
    return numero


def booleano(valor):
    return {"true": 1, "false": 0, "t": 1, "f": 0, "1": 1, "0": 0}[valor.lower()]


def uuid(valor):
    return str(UUID(valor))


COLUMNAS = {
    "clientes": "id nombre correo creado_en email",
    "barberos": "id nombre telefono activo creado_en",
    "servicios": "id nombre descripcion precio duracion_minutos activo creado_en icono",
    "perfiles": "id nombre rol barbero_id creado_en",
    "horarios_barberos": "id barbero_id dia_semana hora_inicio hora_fin activo",
    "vacaciones_barberos": "id barbero_id fecha_inicio fecha_fin motivo estado creado_en",
    "citas": ("id cliente_id barbero_id servicio_id fecha hora_inicio hora_fin estado observaciones "
              "creado_en recordatorio_enviado_en recordatorio_bloqueado_en"),
    "cita_servicios": "cita_id servicio_id orden precio duracion_minutos",
}
NULOS = {"email", "telefono", "descripcion", "icono", "motivo", "observaciones",
         "recordatorio_enviado_en", "recordatorio_bloqueado_en"}
CONVERTIR = {
    **dict.fromkeys("id cliente_id barbero_id servicio_id dia_semana duracion_minutos orden cita_id".split(), int),
    **dict.fromkeys("fecha fecha_inicio fecha_fin".split(), date.fromisoformat),
    **dict.fromkeys("hora_inicio hora_fin".split(), hora),
    **dict.fromkeys("creado_en recordatorio_enviado_en recordatorio_bloqueado_en".split(), instante),
    "activo": booleano, "precio": precio,
}


def leer(directorio):
    filas = {}
    for tabla, especificacion in COLUMNAS.items():
        columnas = especificacion.split()
        filas[tabla] = []
        vistos = set()
        with (directorio / f"{tabla}.csv").open(encoding="utf-8-sig", newline="") as archivo:
            lector = csv.DictReader(archivo, strict=True)
            if set(lector.fieldnames or []) != set(columnas) or len(lector.fieldnames) != len(columnas):
                raise ValueError(f"{tabla}: columnas esperadas {especificacion}")
            for cruda in lector:
                try:
                    if None in cruda or None in cruda.values():
                        raise ValueError("cantidad de campos incorrecta")
                    fila = {}
                    for campo in columnas:
                        valor = cruda[campo]
                        if valor == "" and (campo in NULOS or (tabla, campo) == ("perfiles", "barbero_id")):
                            fila[campo] = None
                        elif valor == "":
                            raise ValueError(f"{campo} obligatorio")
                        else:
                            convertir = uuid if (tabla, campo) == ("perfiles", "id") else CONVERTIR.get(campo, str)
                            fila[campo] = convertir(valor)
                    clave = tuple(fila[c] for c in claves(tabla))
                    if clave in vistos:
                        raise ValueError("clave repetida")
                    vistos.add(clave)
                    if tabla == "clientes":
                        correo = fila["correo"].strip().lower()
                        if not correo or fila["email"] and fila["email"].strip().lower() != correo:
                            raise ValueError("correo vacío o discrepancia entre correo y email")
                    filas[tabla].append(fila)
                except (ValueError, KeyError, ArithmeticError) as error:
                    raise ValueError(f"{tabla}, línea {lector.line_num}: {error}") from error
    return filas


def claves(tabla):
    return ("cita_id", "servicio_id") if tabla == "cita_servicios" else ("id",)


def identificador(nombre):
    return f"`{nombre}`"


def guardar(cursor, tabla, fila):
    if tabla == "perfiles":
        fila = dict(fila)
        fila["uuid_origen"] = fila.pop("id")
        llave = ("uuid_origen",)
    else:
        llave = claves(tabla)
    columnas = ", ".join(map(identificador, fila))
    filtro = " AND ".join(f"{identificador(campo)} = %s" for campo in llave)
    valores_clave = tuple(fila[campo] for campo in llave)
    consulta = f"SELECT {columnas} FROM {tabla} WHERE {filtro} FOR UPDATE"
    cursor.execute(consulta, valores_clave)
    existente = cursor.fetchone()
    esperado = tuple(fila.values())
    if existente is not None:
        if existente != esperado:
            raise ValueError("el registro existente difiere del origen")
        return "idénticas"
    if tabla == "perfiles":
        cursor.execute("INSERT INTO usuarios (correo, contrasena_hash) VALUES (NULL, NULL)")
        fila["id"] = cursor.lastrowid
    marcas = ", ".join(["%s"] * len(fila))
    cursor.execute(f"INSERT INTO {tabla} ({', '.join(map(identificador, fila))}) VALUES ({marcas})",
                   tuple(fila.values()))
    cursor.execute(consulta, valores_clave)
    if cursor.fetchone() != esperado:
        raise ValueError("la base modificó el dato durante la escritura")
    return "insertadas"


def importar(conexion, filas):
    conteos = {tabla: Counter() for tabla in filas}
    with conexion.cursor() as cursor:
        cursor.execute("SET SESSION time_zone = '+00:00'")
        cursor.execute("SET SESSION sql_mode = 'STRICT_ALL_TABLES,NO_AUTO_VALUE_ON_ZERO'")
        conexion.start_transaction()
        try:
            for tabla, registros in filas.items():
                for fila in registros:
                    clave = tuple(fila[campo] for campo in claves(tabla))
                    try:
                        conteos[tabla][guardar(cursor, tabla, fila)] += 1
                    except (ValueError, mysql.connector.Error) as error:
                        detalle = f"error MySQL {error.errno}" if isinstance(error, mysql.connector.Error) else str(error)
                        raise ValueError(f"{tabla} {clave}: {detalle}. Carga revertida") from error
            conexion.commit()
        except BaseException:
            conexion.rollback()
            raise
    return conteos


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directorio", type=Path)
    parser.add_argument("--base", required=True)
    args = parser.parse_args()
    try:
        filas = leer(args.directorio)
        with mysql.connector.connect(host="127.0.0.1", port=int(os.getenv("MYSQL_PORT", "3306")),
                                     user=os.getenv("SPRING_DATASOURCE_USERNAME", "barberia"),
                                     password=os.environ["SPRING_DATASOURCE_PASSWORD"],
                                     database=args.base) as conexion:
            for tabla, conteo in importar(conexion, filas).items():
                print(f"{tabla}: {conteo['insertadas']} insertadas, {conteo['idénticas']} idénticas")
    except (OSError, ValueError, KeyError, csv.Error, mysql.connector.Error) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
