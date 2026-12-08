package co.edu.poligran.rrhh.datos;

import co.edu.poligran.rrhh.protocolo.Campo;

import java.sql.Types;

/**
 * Columnas de la tabla EMPLEADOS que se pueden insertar o actualizar desde el cliente.
 * <p>
 * Funciona como lista blanca: el repositorio solo arma sentencias SQL con estas columnas,
 * así que un dato desconocido nunca llega a la base de datos. Cada constante relaciona
 * la columna con el campo del protocolo, su tipo y sus reglas.
 * </p>
 * <p>
 * {@code empl_id} lo genera la base de datos (IDENTITY) y {@code empl_borrado} solo
 * cambia con el retiro, por eso no están aquí.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public enum CampoEmpleado {

    PRIMER_NOMBRE("empl_primer_nombre", Campo.PRIMER_NOMBRE, "primer nombre", Tipo.TEXTO, true, false),
    SEGUNDO_NOMBRE("empl_segundo_nombre", Campo.SEGUNDO_NOMBRE, "segundo nombre", Tipo.TEXTO, false, true),
    /** Correo electrónico (único). */
    EMAIL("empl_email", Campo.EMAIL, "correo", Tipo.TEXTO, true, false),
    FECHA_NACIMIENTO("empl_fecha_nac", Campo.FECHA_NACIMIENTO, "fecha de nacimiento", Tipo.FECHA, true, false),
    /** Sueldo mensual; debe estar en el rango del cargo. */
    SUELDO("empl_sueldo", Campo.SUELDO, "sueldo", Tipo.DECIMAL, true, false),
    /** Comisión en porcentaje; si no se indica, la base de datos pone 0. */
    COMISION("empl_comision", Campo.COMISION, "comisión", Tipo.DECIMAL, false, false),
    CARGO("empl_cargo_id", Campo.CARGO, "cargo", Tipo.ENTERO, true, false),
    DEPARTAMENTO("empl_dpto_id", Campo.DEPARTAMENTO, "departamento", Tipo.ENTERO, true, false),
    /** Jefe (otro empleado); NULL si no tiene. */
    GERENTE("empl_gerente_id", Campo.GERENTE, "jefe", Tipo.ENTERO, false, true),
    DOMICILIO("empl_localiz_id", Campo.DOMICILIO, "domicilio", Tipo.ENTERO, false, true);

    /** Tipo de dato de la columna. */
    public enum Tipo {
        TEXTO(Types.VARCHAR),
        ENTERO(Types.INTEGER),
        DECIMAL(Types.NUMERIC),
        FECHA(Types.DATE);

        /** Código JDBC del tipo, para enviar valores NULL. */
        private final int tipoSql;

        Tipo(int tipoSql) {
            this.tipoSql = tipoSql;
        }

        public int getTipoSql() {
            return tipoSql;
        }
    }

    /** Nombre de la columna en la tabla EMPLEADOS. */
    private final String columna;
    /** Nombre del campo en el protocolo. */
    private final String clave;
    /** Nombre legible para los mensajes. */
    private final String etiqueta;
    private final Tipo tipo;
    /** Si es obligatorio al insertar un empleado. */
    private final boolean obligatorio;
    private final boolean admiteNulo;

    CampoEmpleado(String columna, String clave, String etiqueta, Tipo tipo, boolean obligatorio, boolean admiteNulo) {
        this.columna = columna;
        this.clave = clave;
        this.etiqueta = etiqueta;
        this.tipo = tipo;
        this.obligatorio = obligatorio;
        this.admiteNulo = admiteNulo;
    }

    public String getColumna() {
        return columna;
    }

    public String getClave() {
        return clave;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public Tipo getTipo() {
        return tipo;
    }

    public boolean esObligatorio() {
        return obligatorio;
    }

    public boolean admiteNulo() {
        return admiteNulo;
    }
}
