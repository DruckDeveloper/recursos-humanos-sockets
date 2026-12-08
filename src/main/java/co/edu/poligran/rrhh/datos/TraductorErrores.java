package co.edu.poligran.rrhh.datos;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.sql.SQLException;
import java.util.Map;

/**
 * Traduce los errores de PostgreSQL a mensajes en español que entiende el usuario del cliente.
 * <p>
 * Las restricciones del modelo físico (PRIMARY KEY, FOREIGN KEY, UNIQUE y CHECK de la
 * entrega 2) son la última línea de defensa: si un dato las incumple, PostgreSQL rechaza
 * la sentencia y la transacción se deshace. Esta clase identifica la restricción por su
 * nombre y devuelve un mensaje claro en lugar del texto técnico del motor.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public final class TraductorErrores {

    /** Mensaje para cada restricción del esquema rrhh. */
    private static final Map<String, String> MENSAJES = Map.ofEntries(
            Map.entry("uq_paises_nombre", "Ya existe un país con ese nombre."),
            Map.entry("uq_ciudades_nombre_pais", "Ese país ya tiene una ciudad con ese nombre."),
            Map.entry("uq_departamentos_nombre", "Ya existe un departamento con ese nombre."),
            Map.entry("uq_cargos_nombre", "Ya existe un cargo con ese nombre."),
            Map.entry("uq_empleados_email", "Ya existe un empleado con ese correo."),
            Map.entry("ck_cargos_sueldo_minimo", "El sueldo mínimo del cargo debe ser mayor que cero."),
            Map.entry("ck_cargos_rango_sueldo", "El sueldo máximo del cargo no puede ser menor que el mínimo."),
            Map.entry("ck_empleados_email", "El correo no tiene un formato válido (ejemplo: nombre@empresa.com)."),
            Map.entry("ck_empleados_fecha_nac", "La fecha de nacimiento debe ser posterior a 1900-01-01."),
            Map.entry("ck_empleados_sueldo", "El sueldo debe ser mayor que cero."),
            Map.entry("ck_empleados_comision", "La comisión debe estar entre 0 y 100."),
            Map.entry("ck_empleados_gerente", "Un empleado no puede ser su propio jefe."),
            Map.entry("fk_ciudades_paises", "El país indicado no existe."),
            Map.entry("fk_localizaciones_ciudades", "La ciudad indicada no existe."),
            Map.entry("fk_departamentos_localizaciones", "La localización indicada no existe."),
            Map.entry("fk_empleados_cargos", "El cargo indicado no existe."),
            Map.entry("fk_empleados_gerente", "El jefe indicado no existe."),
            Map.entry("fk_empleados_departamentos", "El departamento indicado no existe."),
            Map.entry("fk_empleados_localizaciones", "La localización del domicilio no existe."),
            Map.entry("fk_historico_empleados", "El empleado tiene registros en el histórico y no se puede borrar físicamente."),
            Map.entry("fk_historico_cargos", "El cargo indicado no existe."),
            Map.entry("fk_historico_departamentos", "El departamento indicado no existe."));

    private TraductorErrores() {
    }

    /**
     * Convierte un error de la base de datos en un mensaje para el usuario.
     *
     * @param error excepción lanzada por JDBC
     * @return mensaje en español
     */
    public static String traducir(SQLException error) {
        String restriccion = restriccion(error);
        if (restriccion != null && MENSAJES.containsKey(restriccion)) {
            return MENSAJES.get(restriccion);
        }
        String estado = error.getSQLState() == null ? "" : error.getSQLState();
        switch (estado) {
            case "23505":
                return "Ya existe un registro con esos datos.";
            case "23503":
                return "Uno de los ID indicados no existe.";
            case "23514":
                return "Los datos no cumplen una regla de la base de datos (" + restriccion + ").";
            case "23502":
                return "Falta un dato obligatorio.";
            case "22001":
                return "Un texto supera la longitud máxima permitida por la base de datos.";
            case "22003":
                return "Un número supera el tamaño permitido por la base de datos.";
            case "28P01":
                return "El usuario o la clave de la base de datos son incorrectos.";
            default:
                if (estado.startsWith("08")) {
                    return "No hay conexión con la base de datos: " + error.getMessage();
                }
                return "Error de la base de datos (" + estado + "): " + error.getMessage();
        }
    }

    /**
     * Obtiene el nombre de la restricción incumplida, si PostgreSQL lo informa.
     *
     * @param error excepción lanzada por JDBC
     * @return nombre de la restricción, o {@code null}
     */
    private static String restriccion(SQLException error) {
        if (error instanceof PSQLException) {
            ServerErrorMessage detalle = ((PSQLException) error).getServerErrorMessage();
            if (detalle != null) {
                return detalle.getConstraint();
            }
        }
        return null;
    }
}
