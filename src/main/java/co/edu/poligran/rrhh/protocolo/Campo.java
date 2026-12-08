package co.edu.poligran.rrhh.protocolo;

/**
 * Nombres de los campos que viajan en las peticiones ({@code campo=valor}).
 * <p>
 * El cliente y el servidor usan estas mismas constantes, así que un error de escritura
 * en un nombre de campo se detecta al compilar y no en tiempo de ejecución.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public final class Campo {

    /** Nombre del usuario del cliente (comando CONECTAR). */
    public static final String USUARIO = "usuario";
    /** Nombre de un país, una ciudad, un departamento o un cargo. */
    public static final String NOMBRE = "nombre";
    /** ID de un país. */
    public static final String PAIS = "pais";
    /** ID de una ciudad. */
    public static final String CIUDAD = "ciudad";
    /** Dirección física de una localización. */
    public static final String DIRECCION = "direccion";
    /** ID de una localización (sede de un departamento o domicilio de un empleado). */
    public static final String LOCALIZACION = "localizacion";
    /** Sueldo mínimo de un cargo. */
    public static final String SUELDO_MINIMO = "sueldoMinimo";
    /** Sueldo máximo de un cargo. */
    public static final String SUELDO_MAXIMO = "sueldoMaximo";
    /** ID de un empleado. */
    public static final String ID = "id";
    /** Primer nombre del empleado. */
    public static final String PRIMER_NOMBRE = "primerNombre";
    /** Segundo nombre del empleado (opcional). */
    public static final String SEGUNDO_NOMBRE = "segundoNombre";
    /** Correo electrónico del empleado. */
    public static final String EMAIL = "email";
    /** Fecha de nacimiento del empleado (AAAA-MM-DD). */
    public static final String FECHA_NACIMIENTO = "fechaNacimiento";
    /** Sueldo mensual del empleado. */
    public static final String SUELDO = "sueldo";
    /** Comisión del empleado, en porcentaje (0 a 100). */
    public static final String COMISION = "comision";
    /** ID del cargo del empleado. */
    public static final String CARGO = "cargo";
    /** ID del departamento del empleado. */
    public static final String DEPARTAMENTO = "departamento";
    /** ID del jefe del empleado (otro empleado). */
    public static final String GERENTE = "gerente";
    /** ID de la localización del domicilio del empleado. */
    public static final String DOMICILIO = "domicilio";
    /** Fecha del retiro del empleado (AAAA-MM-DD). */
    public static final String FECHA_RETIRO = "fechaRetiro";
    /** Nombre de la tabla que se quiere listar. */
    public static final String TABLA = "tabla";

    private Campo() {
    }
}
