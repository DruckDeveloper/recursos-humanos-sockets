package co.edu.poligran.rrhh.datos;

import co.edu.poligran.rrhh.protocolo.Protocolo;
import co.edu.poligran.rrhh.protocolo.Respuesta;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Acceso a la base de datos de Recursos Humanos (esquema {@code rrhh}) mediante JDBC.
 * <p>
 * Es la capa que usa el socket servidor para resolver las peticiones del cliente.
 * Todas las operaciones que escriben en la base se ejecutan dentro de una transacción
 * ({@link #enTransaccion(Trabajo)}): se desactiva el <i>autocommit</i>, se ejecutan las
 * sentencias y se confirma con {@code COMMIT}; si una sentencia falla o se incumple una
 * regla de negocio, se deshace todo con {@code ROLLBACK}. Así la base nunca queda con
 * operaciones a medias (atomicidad de ACID).
 * </p>
 * <p>
 * Cuando una operación depende del estado actual de un empleado (actualizar, cambiar el
 * domicilio o retirarlo), primero se bloquea su fila con {@code SELECT ... FOR UPDATE}.
 * Si dos clientes intentan modificar al mismo empleado al tiempo, el segundo espera a que
 * termine la transacción del primero (aislamiento de ACID).
 * </p>
 * <p>
 * Todas las sentencias usan {@link PreparedStatement} con parámetros {@code ?}; los datos
 * del usuario nunca se concatenan al SQL, lo que evita la inyección de SQL.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public class RepositorioRrhh {

    private static final String[] COLUMNAS_FICHA = {"Campo", "Valor"};

    /**
     * Trabajo que se ejecuta con una conexión abierta.
     *
     * @param <T> tipo del resultado
     */
    @FunctionalInterface
    private interface Trabajo<T> {
        /**
         * Ejecuta el trabajo.
         *
         * @param conexion conexión abierta
         * @return resultado del trabajo
         * @throws SQLException          si falla una sentencia
         * @throws ReglaNegocioException si se incumple una regla de negocio
         */
        T ejecutar(Connection conexion) throws SQLException, ReglaNegocioException;
    }

    /** Estado de un empleado leído (y bloqueado) antes de modificarlo. */
    private static final class EstadoEmpleado {
        private final int cargo;
        private final int departamento;
        private final BigDecimal sueldo;
        /** Localización del domicilio actual; puede ser {@code null}. */
        private final Integer domicilio;

        private EstadoEmpleado(int cargo, int departamento, BigDecimal sueldo, Integer domicilio) {
            this.cargo = cargo;
            this.departamento = departamento;
            this.sueldo = sueldo;
            this.domicilio = domicilio;
        }
    }

    private final ConexionBD conexionBD;

    /**
     * Crea el repositorio.
     *
     * @param conexionBD fábrica de conexiones con la base de datos
     */
    public RepositorioRrhh(ConexionBD conexionBD) {
        this.conexionBD = conexionBD;
    }

    /**
     * Inserta un país.
     *
     * @param nombre nombre del país (único)
     * @return el país creado, con su ID
     * @throws SQLException          si la base de datos rechaza la operación (por ejemplo, nombre repetido)
     * @throws ReglaNegocioException no se lanza en esta operación; se declara por uniformidad
     */
    public Respuesta crearPais(String nombre) throws SQLException, ReglaNegocioException {
        return enTransaccion(conexion -> {
            int id = insertar(conexion, "INSERT INTO paises (pais_nombre) VALUES (?) RETURNING pais_id", nombre);
            return Respuesta.tabla("País creado con ID " + id + ".", "ID", "País")
                    .agregarFila(id, nombre);
        });
    }

    /**
     * Inserta una ciudad de un país.
     *
     * @param nombre nombre de la ciudad (único dentro del país)
     * @param pais   ID del país
     * @return la ciudad creada, con su ID
     * @throws SQLException          si el país no existe o la ciudad está repetida
     * @throws ReglaNegocioException no se lanza en esta operación; se declara por uniformidad
     */
    public Respuesta crearCiudad(String nombre, int pais) throws SQLException, ReglaNegocioException {
        return enTransaccion(conexion -> {
            int id = insertar(conexion,
                    "INSERT INTO ciudades (ciud_nombre, ciud_pais_id) VALUES (?, ?) RETURNING ciud_id", nombre, pais);
            String nombrePais = texto(conexion, "SELECT pais_nombre FROM paises WHERE pais_id = ?", pais);
            return Respuesta.tabla("Ciudad creada con ID " + id + ".", "ID", "Ciudad", "País")
                    .agregarFila(id, nombre, nombrePais);
        });
    }

    /**
     * Inserta una localización (dirección física) en una ciudad.
     *
     * @param direccion dirección
     * @param ciudad    ID de la ciudad
     * @return la localización creada, con su ID
     * @throws SQLException          si la ciudad no existe
     * @throws ReglaNegocioException no se lanza en esta operación; se declara por uniformidad
     */
    public Respuesta crearLocalizacion(String direccion, int ciudad) throws SQLException, ReglaNegocioException {
        return enTransaccion(conexion -> {
            int id = insertar(conexion, "INSERT INTO localizaciones (localiz_direccion, localiz_ciudad_id) "
                    + "VALUES (?, ?) RETURNING localiz_id", direccion, ciudad);
            String nombreCiudad = texto(conexion, "SELECT ciud_nombre FROM ciudades WHERE ciud_id = ?", ciudad);
            return Respuesta.tabla("Localización creada con ID " + id + ".", "ID", "Dirección", "Ciudad")
                    .agregarFila(id, direccion, nombreCiudad);
        });
    }

    /**
     * Inserta un departamento con sede en una localización.
     *
     * @param nombre       nombre del departamento (único)
     * @param localizacion ID de la localización de la sede
     * @return el departamento creado, con su ID
     * @throws SQLException          si la localización no existe o el nombre está repetido
     * @throws ReglaNegocioException no se lanza en esta operación; se declara por uniformidad
     */
    public Respuesta crearDepartamento(String nombre, int localizacion) throws SQLException, ReglaNegocioException {
        return enTransaccion(conexion -> {
            int id = insertar(conexion, "INSERT INTO departamentos (dpto_nombre, dpto_localiz_id) "
                    + "VALUES (?, ?) RETURNING dpto_id", nombre, localizacion);
            String sede = texto(conexion,
                    "SELECT localiz_direccion FROM localizaciones WHERE localiz_id = ?", localizacion);
            return Respuesta.tabla("Departamento creado con ID " + id + ".", "ID", "Departamento", "Sede")
                    .agregarFila(id, nombre, sede);
        });
    }

    /**
     * Inserta un cargo con su rango salarial.
     *
     * @param nombre       nombre del cargo (único)
     * @param sueldoMinimo sueldo mínimo (mayor que cero)
     * @param sueldoMaximo sueldo máximo (no menor que el mínimo)
     * @return el cargo creado, con su ID
     * @throws SQLException          si el nombre está repetido o el rango es inválido
     * @throws ReglaNegocioException no se lanza en esta operación; se declara por uniformidad
     */
    public Respuesta crearCargo(String nombre, BigDecimal sueldoMinimo, BigDecimal sueldoMaximo)
            throws SQLException, ReglaNegocioException {
        return enTransaccion(conexion -> {
            int id = insertar(conexion, "INSERT INTO cargos (cargo_nombre, cargo_sueldo_minimo, cargo_sueldo_maximo) "
                    + "VALUES (?, ?, ?) RETURNING cargo_id", nombre, sueldoMinimo, sueldoMaximo);
            return Respuesta.tabla("Cargo creado con ID " + id + ".", "ID", "Cargo", "Sueldo mínimo", "Sueldo máximo")
                    .agregarFila(id, nombre, sueldoMinimo, sueldoMaximo);
        });
    }

    /**
     * Insert: inserta un empleado. Antes de insertar, valida que el sueldo esté dentro del
     * rango del cargo y que el jefe, si se indica, exista y no esté retirado.
     *
     * @param datos valores de las columnas; los obligatorios se indican en {@link CampoEmpleado}
     * @return la ficha del empleado insertado
     * @throws SQLException          si la base de datos rechaza la operación (correo repetido, ID inexistente...)
     * @throws ReglaNegocioException si falta un dato o se incumple una regla de negocio
     */
    public Respuesta insertarEmpleado(Map<CampoEmpleado, Object> datos) throws SQLException, ReglaNegocioException {
        for (CampoEmpleado campo : CampoEmpleado.values()) {
            if (campo.esObligatorio() && datos.get(campo) == null) {
                throw new ReglaNegocioException("Falta el dato obligatorio: " + campo.getEtiqueta() + ".");
            }
        }
        Map<CampoEmpleado, Object> valores = new EnumMap<>(CampoEmpleado.class);
        datos.forEach((campo, valor) -> {
            if (valor != null) {
                valores.put(campo, valor);
            }
        });
        return enTransaccion(conexion -> {
            validarSueldoDelCargo(conexion, (Integer) valores.get(CampoEmpleado.CARGO),
                    (BigDecimal) valores.get(CampoEmpleado.SUELDO));
            Integer jefe = (Integer) valores.get(CampoEmpleado.GERENTE);
            if (jefe != null) {
                validarJefeActivo(conexion, jefe);
            }
            String columnas = valores.keySet().stream().map(CampoEmpleado::getColumna).collect(Collectors.joining(", "));
            String marcas = valores.keySet().stream().map(campo -> "?").collect(Collectors.joining(", "));
            String sql = "INSERT INTO empleados (" + columnas + ") VALUES (" + marcas + ") RETURNING empl_id";
            int id;
            try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
                int posicion = 1;
                for (Map.Entry<CampoEmpleado, Object> dato : valores.entrySet()) {
                    asignar(sentencia, posicion++, dato.getKey(), dato.getValue());
                }
                try (ResultSet resultado = sentencia.executeQuery()) {
                    resultado.next();
                    id = resultado.getInt(1);
                }
            }
            return ficha(conexion, id, "Empleado insertado con ID " + id + ".");
        });
    }

    /**
     * Select: consulta la ficha completa de un empleado, con su cargo, departamento, jefe,
     * domicilio (dirección, ciudad y país), estado e histórico.
     *
     * @param id ID del empleado
     * @return la ficha del empleado
     * @throws SQLException          si falla la consulta
     * @throws ReglaNegocioException si el empleado no existe
     */
    public Respuesta consultarEmpleado(int id) throws SQLException, ReglaNegocioException {
        return sinTransaccion(conexion -> ficha(conexion, id, "Empleado " + id + "."));
    }

    /**
     * Update: actualiza los datos de un empleado activo. Solo cambia las columnas indicadas.
     * <p>
     * Si cambia el cargo o el departamento, en la misma transacción se guarda en HISTORICO
     * el cargo y el departamento que el empleado deja, con la fecha de hoy. Si cambia el
     * cargo o el sueldo, se valida que el sueldo quede dentro del rango del cargo.
     * </p>
     *
     * @param id      ID del empleado
     * @param cambios columnas a cambiar y sus nuevos valores ({@code null} deja la columna en NULL)
     * @return la ficha del empleado actualizada
     * @throws SQLException          si la base de datos rechaza la operación
     * @throws ReglaNegocioException si el empleado no existe, está retirado o se incumple una regla
     */
    public Respuesta actualizarEmpleado(int id, Map<CampoEmpleado, Object> cambios)
            throws SQLException, ReglaNegocioException {
        if (cambios.isEmpty()) {
            throw new ReglaNegocioException("No indicó ningún dato para cambiar.");
        }
        for (Map.Entry<CampoEmpleado, Object> cambio : cambios.entrySet()) {
            if (cambio.getValue() == null && !cambio.getKey().admiteNulo()) {
                throw new ReglaNegocioException("El dato \"" + cambio.getKey().getEtiqueta() + "\" no puede quedar vacío.");
            }
        }
        return enTransaccion(conexion -> {
            EstadoEmpleado actual = bloquearEmpleadoActivo(conexion, id);

            int nuevoCargo = cambios.containsKey(CampoEmpleado.CARGO)
                    ? (Integer) cambios.get(CampoEmpleado.CARGO) : actual.cargo;
            int nuevoDepartamento = cambios.containsKey(CampoEmpleado.DEPARTAMENTO)
                    ? (Integer) cambios.get(CampoEmpleado.DEPARTAMENTO) : actual.departamento;
            BigDecimal nuevoSueldo = cambios.containsKey(CampoEmpleado.SUELDO)
                    ? (BigDecimal) cambios.get(CampoEmpleado.SUELDO) : actual.sueldo;

            if (cambios.containsKey(CampoEmpleado.CARGO) || cambios.containsKey(CampoEmpleado.SUELDO)) {
                validarSueldoDelCargo(conexion, nuevoCargo, nuevoSueldo);
            }
            Integer jefe = (Integer) cambios.get(CampoEmpleado.GERENTE);
            if (jefe != null) {
                if (jefe == id) {
                    throw new ReglaNegocioException("Un empleado no puede ser su propio jefe.");
                }
                validarJefeActivo(conexion, jefe);
            }

            Integer historico = null;
            if (nuevoCargo != actual.cargo || nuevoDepartamento != actual.departamento) {
                historico = registrarHistorico(conexion, id, null, actual.cargo, actual.departamento);
            }

            String asignaciones = cambios.keySet().stream()
                    .map(campo -> campo.getColumna() + " = ?")
                    .collect(Collectors.joining(", "));
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "UPDATE empleados SET " + asignaciones + " WHERE empl_id = ?")) {
                int posicion = 1;
                for (Map.Entry<CampoEmpleado, Object> cambio : cambios.entrySet()) {
                    asignar(sentencia, posicion++, cambio.getKey(), cambio.getValue());
                }
                sentencia.setInt(posicion, id);
                sentencia.executeUpdate();
            }

            String campos = cambios.keySet().stream().map(CampoEmpleado::getEtiqueta).collect(Collectors.joining(", "));
            String mensaje = "Empleado " + id + " actualizado (" + campos + ").";
            if (historico != null) {
                mensaje += " El cargo y el departamento anteriores quedaron en el histórico (registro " + historico + ").";
            }
            return ficha(conexion, id, mensaje);
        });
    }

    /**
     * Update (caso d): cambia la dirección y la ciudad del domicilio de un empleado activo.
     * <p>
     * En una transacción se inserta una localización nueva con la dirección y la ciudad
     * nuevas, y se apunta el domicilio del empleado ({@code empl_localiz_id}) a ella. La
     * localización anterior no se modifica, porque otros registros podrían usarla.
     * </p>
     *
     * @param id        ID del empleado
     * @param direccion nueva dirección
     * @param ciudad    ID de la nueva ciudad
     * @return la ficha del empleado con el domicilio nuevo
     * @throws SQLException          si la ciudad no existe o falla la operación
     * @throws ReglaNegocioException si el empleado no existe o está retirado
     */
    public Respuesta cambiarDomicilio(int id, String direccion, int ciudad) throws SQLException, ReglaNegocioException {
        return enTransaccion(conexion -> {
            EstadoEmpleado actual = bloquearEmpleadoActivo(conexion, id);
            String anterior = actual.domicilio == null ? "(sin registrar)" : describirLocalizacion(conexion, actual.domicilio);

            int localizacion = insertar(conexion, "INSERT INTO localizaciones (localiz_direccion, localiz_ciudad_id) "
                    + "VALUES (?, ?) RETURNING localiz_id", direccion, ciudad);
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "UPDATE empleados SET empl_localiz_id = ? WHERE empl_id = ?")) {
                sentencia.setInt(1, localizacion);
                sentencia.setInt(2, id);
                sentencia.executeUpdate();
            }
            return ficha(conexion, id, "Domicilio del empleado " + id + " actualizado. Antes: " + anterior
                    + ". Ahora: " + describirLocalizacion(conexion, localizacion) + " (localización " + localizacion + ").");
        });
    }

    /**
     * Delete (caso c): retira a un empleado activo.
     * <p>
     * En una transacción se inserta en HISTORICO el cargo y el departamento que deja, con
     * la fecha del retiro, y luego se marca como borrado ({@code empl_borrado = TRUE}).
     * El borrado es lógico: la fila no se elimina, porque la llave foránea del histórico
     * ({@code ON DELETE RESTRICT}) protege la trayectoria del empleado.
     * </p>
     *
     * @param id    ID del empleado
     * @param fecha fecha del retiro; si es {@code null}, se usa la fecha de hoy
     * @return la ficha del empleado retirado
     * @throws SQLException          si falla la operación
     * @throws ReglaNegocioException si el empleado no existe o ya está retirado
     */
    public Respuesta retirarEmpleado(int id, LocalDate fecha) throws SQLException, ReglaNegocioException {
        return enTransaccion(conexion -> {
            EstadoEmpleado actual = bloquearEmpleadoActivo(conexion, id);
            int historico = registrarHistorico(conexion, id, fecha, actual.cargo, actual.departamento);
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "UPDATE empleados SET empl_borrado = TRUE WHERE empl_id = ?")) {
                sentencia.setInt(1, id);
                sentencia.executeUpdate();
            }
            int aCargo = contar(conexion,
                    "SELECT COUNT(*) FROM empleados WHERE empl_gerente_id = ? AND NOT empl_borrado", id);
            String mensaje = "Empleado " + id + " retirado (marcado como borrado). Su cargo y departamento "
                    + "quedaron en el histórico (registro " + historico + ").";
            if (aCargo > 0) {
                mensaje += " Atención: tiene " + aCargo + " empleado(s) a cargo; asígneles otro jefe con la opción Actualizar.";
            }
            return ficha(conexion, id, mensaje);
        });
    }

    /**
     * Lista los registros de una tabla para que el usuario pueda ver los ID disponibles.
     *
     * @param tabla nombre de la tabla (ver las constantes {@code TABLA_*} de {@link Protocolo})
     * @return la tabla con sus registros
     * @throws SQLException          si falla la consulta
     * @throws ReglaNegocioException si la tabla no existe
     */
    public Respuesta listar(String tabla) throws SQLException, ReglaNegocioException {
        String nombre = tabla.trim().toLowerCase(Locale.ROOT);
        String sql;
        String[] columnas;
        switch (nombre) {
            case Protocolo.TABLA_PAISES:
                sql = "SELECT pais_id, pais_nombre FROM paises ORDER BY pais_id";
                columnas = new String[]{"ID", "País"};
                break;
            case Protocolo.TABLA_CIUDADES:
                sql = "SELECT ci.ciud_id, ci.ciud_nombre, p.pais_nombre FROM ciudades ci "
                        + "JOIN paises p ON p.pais_id = ci.ciud_pais_id ORDER BY ci.ciud_id";
                columnas = new String[]{"ID", "Ciudad", "País"};
                break;
            case Protocolo.TABLA_LOCALIZACIONES:
                sql = "SELECT l.localiz_id, l.localiz_direccion, ci.ciud_nombre, p.pais_nombre FROM localizaciones l "
                        + "JOIN ciudades ci ON ci.ciud_id = l.localiz_ciudad_id "
                        + "JOIN paises p ON p.pais_id = ci.ciud_pais_id ORDER BY l.localiz_id";
                columnas = new String[]{"ID", "Dirección", "Ciudad", "País"};
                break;
            case Protocolo.TABLA_DEPARTAMENTOS:
                sql = "SELECT d.dpto_id, d.dpto_nombre, l.localiz_direccion, ci.ciud_nombre FROM departamentos d "
                        + "JOIN localizaciones l ON l.localiz_id = d.dpto_localiz_id "
                        + "JOIN ciudades ci ON ci.ciud_id = l.localiz_ciudad_id ORDER BY d.dpto_id";
                columnas = new String[]{"ID", "Departamento", "Sede", "Ciudad"};
                break;
            case Protocolo.TABLA_CARGOS:
                sql = "SELECT cargo_id, cargo_nombre, cargo_sueldo_minimo, cargo_sueldo_maximo FROM cargos ORDER BY cargo_id";
                columnas = new String[]{"ID", "Cargo", "Sueldo mínimo", "Sueldo máximo"};
                break;
            case Protocolo.TABLA_EMPLEADOS:
                sql = "SELECT e.empl_id, e.empl_primer_nombre || COALESCE(' ' || e.empl_segundo_nombre, ''), "
                        + "c.cargo_nombre, d.dpto_nombre, "
                        + "CASE WHEN e.empl_borrado THEN 'Retirado' ELSE 'Activo' END FROM empleados e "
                        + "JOIN cargos c ON c.cargo_id = e.empl_cargo_id "
                        + "JOIN departamentos d ON d.dpto_id = e.empl_dpto_id ORDER BY e.empl_id";
                columnas = new String[]{"ID", "Nombre", "Cargo", "Departamento", "Estado"};
                break;
            default:
                throw new ReglaNegocioException("Tabla desconocida: \"" + tabla + "\". Use paises, ciudades, "
                        + "localizaciones, departamentos, cargos o empleados.");
        }
        return sinTransaccion(conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(sql);
                 ResultSet resultado = sentencia.executeQuery()) {
                List<Object[]> filas = new ArrayList<>();
                while (resultado.next()) {
                    Object[] fila = new Object[columnas.length];
                    for (int i = 0; i < columnas.length; i++) {
                        fila[i] = resultado.getObject(i + 1);
                    }
                    filas.add(fila);
                }
                Respuesta respuesta = Respuesta.tabla(
                        filas.size() + " registro(s) en " + nombre.toUpperCase(Locale.ROOT) + ".", columnas);
                filas.forEach(respuesta::agregarFila);
                return respuesta;
            }
        });
    }

    /**
     * Ejecuta un trabajo dentro de una transacción.
     * <p>
     * {@code setAutoCommit(false)} equivale a {@code BEGIN}: desde ahí, ninguna sentencia
     * queda guardada hasta el {@code commit()}. Si el trabajo lanza cualquier excepción,
     * {@code rollback()} deshace todas las sentencias ejecutadas en la transacción.
     * </p>
     *
     * @param trabajo sentencias que forman la transacción
     * @param <T>     tipo del resultado
     * @return el resultado del trabajo
     * @throws SQLException          si falla una sentencia (después del ROLLBACK)
     * @throws ReglaNegocioException si se incumple una regla de negocio (después del ROLLBACK)
     */
    private <T> T enTransaccion(Trabajo<T> trabajo) throws SQLException, ReglaNegocioException {
        try (Connection conexion = conexionBD.abrir()) {
            conexion.setAutoCommit(false);
            try {
                T resultado = trabajo.ejecutar(conexion);
                conexion.commit();
                return resultado;
            } catch (SQLException | ReglaNegocioException | RuntimeException e) {
                try {
                    conexion.rollback();
                } catch (SQLException errorRollback) {
                    e.addSuppressed(errorRollback);
                }
                throw e;
            }
        }
    }

    /**
     * Ejecuta un trabajo de solo lectura (consultas), sin transacción explícita.
     *
     * @param trabajo consultas a ejecutar
     * @param <T>     tipo del resultado
     * @return el resultado del trabajo
     * @throws SQLException          si falla una consulta
     * @throws ReglaNegocioException si el registro buscado no existe
     */
    private <T> T sinTransaccion(Trabajo<T> trabajo) throws SQLException, ReglaNegocioException {
        try (Connection conexion = conexionBD.abrir()) {
            conexion.setReadOnly(true);
            return trabajo.ejecutar(conexion);
        }
    }

    /**
     * Lee y bloquea la fila de un empleado ({@code SELECT ... FOR UPDATE}) y verifica que esté activo.
     * El bloqueo dura hasta el COMMIT o el ROLLBACK de la transacción.
     *
     * @param conexion conexión con una transacción abierta
     * @param id       ID del empleado
     * @return estado actual del empleado
     * @throws SQLException          si falla la consulta
     * @throws ReglaNegocioException si el empleado no existe o está retirado
     */
    private EstadoEmpleado bloquearEmpleadoActivo(Connection conexion, int id) throws SQLException, ReglaNegocioException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT empl_cargo_id, empl_dpto_id, empl_sueldo, empl_localiz_id, empl_borrado "
                        + "FROM empleados WHERE empl_id = ? FOR UPDATE")) {
            sentencia.setInt(1, id);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (!resultado.next()) {
                    throw new ReglaNegocioException("No existe un empleado con ID " + id + ".");
                }
                if (resultado.getBoolean("empl_borrado")) {
                    throw new ReglaNegocioException("El empleado " + id + " ya está retirado; no se puede modificar ni volver a retirar.");
                }
                return new EstadoEmpleado(resultado.getInt("empl_cargo_id"), resultado.getInt("empl_dpto_id"),
                        resultado.getBigDecimal("empl_sueldo"), (Integer) resultado.getObject("empl_localiz_id"));
            }
        }
    }

    /**
     * Verifica que el cargo exista y que el sueldo esté dentro de su rango salarial.
     *
     * @param conexion conexión abierta
     * @param cargo    ID del cargo
     * @param sueldo   sueldo propuesto
     * @throws SQLException          si falla la consulta
     * @throws ReglaNegocioException si el cargo no existe o el sueldo está fuera del rango
     */
    private void validarSueldoDelCargo(Connection conexion, int cargo, BigDecimal sueldo)
            throws SQLException, ReglaNegocioException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT cargo_nombre, cargo_sueldo_minimo, cargo_sueldo_maximo FROM cargos WHERE cargo_id = ?")) {
            sentencia.setInt(1, cargo);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (!resultado.next()) {
                    throw new ReglaNegocioException("El cargo " + cargo + " no existe.");
                }
                BigDecimal minimo = resultado.getBigDecimal(2);
                BigDecimal maximo = resultado.getBigDecimal(3);
                if (sueldo.compareTo(minimo) < 0 || sueldo.compareTo(maximo) > 0) {
                    throw new ReglaNegocioException("El sueldo " + sueldo.toPlainString() + " está fuera del rango del cargo \""
                            + resultado.getString(1) + "\" (entre " + minimo.toPlainString()
                            + " y " + maximo.toPlainString() + ").");
                }
            }
        }
    }

    /**
     * Verifica que el jefe indicado exista y no esté retirado.
     *
     * @param conexion conexión abierta
     * @param jefe     ID del empleado que será el jefe
     * @throws SQLException          si falla la consulta
     * @throws ReglaNegocioException si el jefe no existe o está retirado
     */
    private void validarJefeActivo(Connection conexion, int jefe) throws SQLException, ReglaNegocioException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT empl_borrado FROM empleados WHERE empl_id = ?")) {
            sentencia.setInt(1, jefe);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (!resultado.next()) {
                    throw new ReglaNegocioException("El jefe indicado (empleado " + jefe + ") no existe.");
                }
                if (resultado.getBoolean(1)) {
                    throw new ReglaNegocioException("El jefe indicado (empleado " + jefe + ") está retirado.");
                }
            }
        }
    }

    /**
     * Inserta en HISTORICO el cargo y el departamento que deja un empleado.
     *
     * @param conexion     conexión con una transacción abierta
     * @param empleado     ID del empleado
     * @param fecha        fecha del retiro del cargo; si es {@code null}, la fecha de hoy
     * @param cargo        cargo que deja
     * @param departamento departamento que deja
     * @return ID del registro de histórico creado
     * @throws SQLException si falla la inserción
     */
    private int registrarHistorico(Connection conexion, int empleado, LocalDate fecha, int cargo, int departamento)
            throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "INSERT INTO historico (emphist_empl_id, emphist_fecha_retiro, emphist_cargo_id, emphist_dpto_id) "
                        + "VALUES (?, COALESCE(?, CURRENT_DATE), ?, ?) RETURNING emphist_id")) {
            sentencia.setInt(1, empleado);
            if (fecha == null) {
                sentencia.setNull(2, Types.DATE);
            } else {
                sentencia.setDate(2, Date.valueOf(fecha));
            }
            sentencia.setInt(3, cargo);
            sentencia.setInt(4, departamento);
            try (ResultSet resultado = sentencia.executeQuery()) {
                resultado.next();
                return resultado.getInt(1);
            }
        }
    }

    /**
     * Arma la ficha de un empleado: sus datos, los nombres de su cargo, departamento y jefe,
     * su domicilio con ciudad y país, su estado y su histórico.
     *
     * @param conexion conexión abierta
     * @param id       ID del empleado
     * @param mensaje  mensaje de la respuesta
     * @return la ficha como tabla de dos columnas (Campo, Valor)
     * @throws SQLException          si falla la consulta
     * @throws ReglaNegocioException si el empleado no existe
     */
    private Respuesta ficha(Connection conexion, int id, String mensaje) throws SQLException, ReglaNegocioException {
        Respuesta ficha = Respuesta.tabla(mensaje, COLUMNAS_FICHA);
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT e.empl_id, e.empl_primer_nombre, e.empl_segundo_nombre, e.empl_email, e.empl_fecha_nac, "
                        + "       e.empl_sueldo, e.empl_comision, e.empl_borrado, "
                        + "       c.cargo_id, c.cargo_nombre, d.dpto_id, d.dpto_nombre, "
                        + "       g.empl_id AS jefe_id, "
                        + "       g.empl_primer_nombre || COALESCE(' ' || g.empl_segundo_nombre, '') AS jefe_nombre, "
                        + "       l.localiz_id, l.localiz_direccion, ci.ciud_nombre, p.pais_nombre "
                        + "FROM empleados e "
                        + "JOIN cargos c ON c.cargo_id = e.empl_cargo_id "
                        + "JOIN departamentos d ON d.dpto_id = e.empl_dpto_id "
                        + "LEFT JOIN empleados g ON g.empl_id = e.empl_gerente_id "
                        + "LEFT JOIN localizaciones l ON l.localiz_id = e.empl_localiz_id "
                        + "LEFT JOIN ciudades ci ON ci.ciud_id = l.localiz_ciudad_id "
                        + "LEFT JOIN paises p ON p.pais_id = ci.ciud_pais_id "
                        + "WHERE e.empl_id = ?")) {
            sentencia.setInt(1, id);
            try (ResultSet r = sentencia.executeQuery()) {
                if (!r.next()) {
                    throw new ReglaNegocioException("No existe un empleado con ID " + id + ".");
                }
                Object jefe = r.getObject("jefe_id");
                Object domicilio = r.getObject("localiz_id");
                ficha.agregarFila("ID", r.getInt("empl_id"))
                        .agregarFila("Primer nombre", r.getString("empl_primer_nombre"))
                        .agregarFila("Segundo nombre", r.getString("empl_segundo_nombre"))
                        .agregarFila("Correo", r.getString("empl_email"))
                        .agregarFila("Fecha de nacimiento", r.getObject("empl_fecha_nac", LocalDate.class))
                        .agregarFila("Sueldo", r.getBigDecimal("empl_sueldo"))
                        .agregarFila("Comisión (%)", r.getBigDecimal("empl_comision"))
                        .agregarFila("Cargo", r.getInt("cargo_id") + " - " + r.getString("cargo_nombre"))
                        .agregarFila("Departamento", r.getInt("dpto_id") + " - " + r.getString("dpto_nombre"))
                        .agregarFila("Jefe", jefe == null ? "(sin jefe)" : jefe + " - " + r.getString("jefe_nombre"))
                        .agregarFila("Domicilio", domicilio == null ? "(sin registrar)"
                                : r.getString("localiz_direccion") + " (localización " + domicilio + ")")
                        .agregarFila("Ciudad", r.getString("ciud_nombre"))
                        .agregarFila("País", r.getString("pais_nombre"))
                        .agregarFila("Estado", r.getBoolean("empl_borrado") ? "Retirado" : "Activo");
            }
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT h.emphist_id, h.emphist_fecha_retiro, c.cargo_nombre, d.dpto_nombre FROM historico h "
                        + "JOIN cargos c ON c.cargo_id = h.emphist_cargo_id "
                        + "JOIN departamentos d ON d.dpto_id = h.emphist_dpto_id "
                        + "WHERE h.emphist_empl_id = ? ORDER BY h.emphist_fecha_retiro, h.emphist_id")) {
            sentencia.setInt(1, id);
            try (ResultSet r = sentencia.executeQuery()) {
                int numero = 0;
                while (r.next()) {
                    numero++;
                    ficha.agregarFila("Histórico " + numero, r.getObject(2, LocalDate.class) + ": "
                            + r.getString(3) + " en " + r.getString(4) + " (registro " + r.getInt(1) + ")");
                }
                if (numero == 0) {
                    ficha.agregarFila("Histórico", "(sin registros)");
                }
            }
        }
        return ficha;
    }

    /**
     * Describe una localización como "dirección, ciudad, país".
     *
     * @param conexion     conexión abierta
     * @param localizacion ID de la localización
     * @return la descripción
     * @throws SQLException si falla la consulta
     */
    private String describirLocalizacion(Connection conexion, int localizacion) throws SQLException {
        return texto(conexion, "SELECT l.localiz_direccion || ', ' || ci.ciud_nombre || ', ' || p.pais_nombre "
                + "FROM localizaciones l JOIN ciudades ci ON ci.ciud_id = l.localiz_ciudad_id "
                + "JOIN paises p ON p.pais_id = ci.ciud_pais_id WHERE l.localiz_id = ?", localizacion);
    }

    /**
     * Ejecuta un INSERT con {@code RETURNING} y devuelve el ID generado.
     *
     * @param conexion   conexión abierta
     * @param sql        sentencia con parámetros {@code ?}
     * @param parametros valores de los parámetros, en orden
     * @return ID generado por la base de datos
     * @throws SQLException si falla la inserción
     */
    private static int insertar(Connection conexion, String sql, Object... parametros) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                sentencia.setObject(i + 1, parametros[i]);
            }
            try (ResultSet resultado = sentencia.executeQuery()) {
                resultado.next();
                return resultado.getInt(1);
            }
        }
    }

    /**
     * Ejecuta una consulta que devuelve un solo texto.
     *
     * @param conexion conexión abierta
     * @param sql      consulta con un parámetro {@code ?}
     * @param id       valor del parámetro
     * @return el texto, o {@code null} si no hay resultado
     * @throws SQLException si falla la consulta
     */
    private static String texto(Connection conexion, String sql, int id) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setInt(1, id);
            try (ResultSet resultado = sentencia.executeQuery()) {
                return resultado.next() ? resultado.getString(1) : null;
            }
        }
    }

    /**
     * Ejecuta una consulta {@code COUNT(*)} con un parámetro.
     *
     * @param conexion conexión abierta
     * @param sql      consulta con un parámetro {@code ?}
     * @param id       valor del parámetro
     * @return el conteo
     * @throws SQLException si falla la consulta
     */
    private static int contar(Connection conexion, String sql, int id) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setInt(1, id);
            try (ResultSet resultado = sentencia.executeQuery()) {
                resultado.next();
                return resultado.getInt(1);
            }
        }
    }

    /**
     * Asigna el valor de una columna de EMPLEADOS a un parámetro de la sentencia.
     *
     * @param sentencia sentencia preparada
     * @param posicion  número del parámetro
     * @param campo     columna
     * @param valor     valor; {@code null} se envía como NULL del tipo de la columna
     * @throws SQLException si falla la asignación
     */
    private static void asignar(PreparedStatement sentencia, int posicion, CampoEmpleado campo, Object valor)
            throws SQLException {
        if (valor == null) {
            sentencia.setNull(posicion, campo.getTipo().getTipoSql());
        } else if (valor instanceof LocalDate) {
            sentencia.setDate(posicion, Date.valueOf((LocalDate) valor));
        } else {
            sentencia.setObject(posicion, valor);
        }
    }
}
