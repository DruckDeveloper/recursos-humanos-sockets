package co.edu.poligran.rrhh.datos;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Abre conexiones JDBC con la base de datos de Recursos Humanos (PostgreSQL).
 * <p>
 * Los datos de conexión se leen, en este orden (cada fuente reemplaza a la anterior):
 * </p>
 * <ol>
 *     <li>El archivo {@code basedatos.properties} incluido en el proyecto.</li>
 *     <li>Un archivo {@code basedatos.properties} en la carpeta desde la que se ejecuta el servidor, si existe.</li>
 *     <li>Las propiedades del sistema {@code -Ddb.url}, {@code -Ddb.usuario} y {@code -Ddb.clave}.</li>
 * </ol>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public class ConexionBD {

    public static final String ARCHIVO_CONFIGURACION = "basedatos.properties";
    private final String url;
    private final String usuario;
    private final String clave;

    /**
     * Crea la fábrica de conexiones con datos explícitos.
     *
     * @param url     URL JDBC, por ejemplo {@code jdbc:postgresql://localhost:5432/recursos_humanos?currentSchema=rrhh}
     * @param usuario usuario de la base de datos
     * @param clave   clave del usuario
     */
    public ConexionBD(String url, String usuario, String clave) {
        this.url = url;
        this.usuario = usuario;
        this.clave = clave;
    }

    /**
     * Crea la fábrica de conexiones a partir de la configuración (archivo y propiedades del sistema).
     *
     * @return la fábrica de conexiones configurada
     * @throws IllegalStateException si falta la URL o el usuario
     */
    public static ConexionBD desdeConfiguracion() {
        Properties propiedades = new Properties();
        try (InputStream interno = ConexionBD.class.getResourceAsStream("/" + ARCHIVO_CONFIGURACION)) {
            if (interno != null) {
                cargar(propiedades, interno);
            }
            Path externo = Path.of(ARCHIVO_CONFIGURACION);
            if (Files.isRegularFile(externo)) {
                try (InputStream archivo = Files.newInputStream(externo)) {
                    cargar(propiedades, archivo);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No fue posible leer " + ARCHIVO_CONFIGURACION, e);
        }
        String url = System.getProperty("db.url", propiedades.getProperty("db.url"));
        String usuario = System.getProperty("db.usuario", propiedades.getProperty("db.usuario"));
        String clave = System.getProperty("db.clave", propiedades.getProperty("db.clave", ""));
        if (url == null || usuario == null) {
            throw new IllegalStateException("Faltan db.url o db.usuario en " + ARCHIVO_CONFIGURACION);
        }
        return new ConexionBD(url, usuario, clave);
    }

    /**
     * Carga un archivo de propiedades en UTF-8.
     *
     * @param propiedades destino
     * @param flujo       contenido del archivo
     * @throws IOException si falla la lectura
     */
    private static void cargar(Properties propiedades, InputStream flujo) throws IOException {
        try (Reader lector = new InputStreamReader(flujo, StandardCharsets.UTF_8)) {
            propiedades.load(lector);
        }
    }

    /**
     * Abre una conexión nueva con la base de datos. Quien la pide debe cerrarla
     * (por ejemplo con <i>try-with-resources</i>).
     *
     * @return conexión abierta, en modo <i>autocommit</i>
     * @throws SQLException si la base de datos no está disponible o los datos de acceso son incorrectos
     */
    public Connection abrir() throws SQLException {
        return DriverManager.getConnection(url, usuario, clave);
    }

    /**
     * Comprueba la conexión y describe el motor, la base, el usuario y el esquema de trabajo.
     * El servidor lo usa al iniciar para mostrarlo en su log.
     *
     * @return descripción de la conexión
     * @throws SQLException si no es posible conectarse
     */
    public String describir() throws SQLException {
        try (Connection conexion = abrir();
             Statement sentencia = conexion.createStatement();
             ResultSet resultado = sentencia.executeQuery(
                     "SELECT current_setting('server_version'), current_database(), current_user, current_schema()")) {
            resultado.next();
            return "PostgreSQL " + resultado.getString(1)
                    + ", base " + resultado.getString(2)
                    + ", usuario " + resultado.getString(3)
                    + ", esquema " + resultado.getString(4);
        }
    }
}
