package co.edu.poligran.rrhh.servidor;

import co.edu.poligran.rrhh.datos.CampoEmpleado;
import co.edu.poligran.rrhh.datos.ReglaNegocioException;
import co.edu.poligran.rrhh.datos.RepositorioRrhh;
import co.edu.poligran.rrhh.datos.TraductorErrores;
import co.edu.poligran.rrhh.protocolo.Campo;
import co.edu.poligran.rrhh.protocolo.Comando;
import co.edu.poligran.rrhh.protocolo.Peticion;
import co.edu.poligran.rrhh.protocolo.Respuesta;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Atiende en el servidor la conexión de un socket cliente, en un hilo propio.
 * <p>
 * Lee las peticiones línea por línea, las traduce a operaciones del
 * {@link RepositorioRrhh} y devuelve la {@link Respuesta} al cliente. Ningún error se le
 * escapa al cliente sin explicación: los datos inválidos, las reglas de negocio incumplidas
 * y los errores de la base de datos se convierten en respuestas {@code ERROR} con un
 * mensaje en español.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public class ManejadorCliente implements Runnable {

    private final Socket socket;

    /** Servidor, para escribir en su log. */
    private final Servidor servidor;
    private final RepositorioRrhh repositorio;

    /** Nombre con el que se identificó el usuario; mientras no lo haga, su dirección IP y puerto. */
    private String usuario;

    /**
     * Crea el manejador de una conexión recién aceptada.
     *
     * @param socket      socket conectado con el cliente
     * @param servidor    servidor que lleva el log
     * @param repositorio acceso a la base de datos
     */
    public ManejadorCliente(Socket socket, Servidor servidor, RepositorioRrhh repositorio) {
        this.socket = socket;
        this.servidor = servidor;
        this.repositorio = repositorio;
        this.usuario = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }

    /**
     * Ciclo de vida de la conexión: recibe peticiones, las resuelve y responde,
     * hasta que el cliente envía {@code CHAO} o se desconecta.
     */
    @Override
    public void run() {
        servidor.registrar("Cliente conectado desde " + usuario);
        try (Socket conexion = socket;
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(conexion.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter salida = new PrintWriter(
                     new OutputStreamWriter(conexion.getOutputStream(), StandardCharsets.UTF_8), true)) {
            String linea;
            while ((linea = entrada.readLine()) != null) {
                if (linea.isBlank()) {
                    continue;
                }
                Peticion peticion;
                try {
                    peticion = Peticion.decodificar(linea);
                } catch (IllegalArgumentException e) {
                    enviar(salida, Respuesta.error(e.getMessage()));
                    servidor.registrar(usuario + " envió una petición inválida: " + e.getMessage());
                    continue;
                }
                Respuesta respuesta = atender(peticion);
                enviar(salida, respuesta);
                registrar(peticion, respuesta);
                if (peticion.getComando() == Comando.CHAO) {
                    break;
                }
            }
        } catch (IOException e) {
            servidor.registrar("Conexión interrumpida con " + usuario + ": " + e.getMessage());
        }
        servidor.registrar("El usuario \"" + usuario + "\" se desconectó");
    }

    /**
     * Resuelve una petición contra la base de datos.
     *
     * @param peticion petición recibida
     * @return la respuesta para el cliente; nunca lanza excepciones
     */
    Respuesta atender(Peticion peticion) {
        try {
            switch (peticion.getComando()) {
                case CONECTAR:
                    usuario = peticion.texto(Campo.USUARIO);
                    return Respuesta.ok("Bienvenido(a), " + usuario + ". Está conectado al servidor de Recursos Humanos.");
                case CREAR_PAIS:
                    return repositorio.crearPais(peticion.texto(Campo.NOMBRE));
                case CREAR_CIUDAD:
                    return repositorio.crearCiudad(peticion.texto(Campo.NOMBRE), peticion.entero(Campo.PAIS));
                case CREAR_LOCALIZACION:
                    return repositorio.crearLocalizacion(peticion.texto(Campo.DIRECCION), peticion.entero(Campo.CIUDAD));
                case CREAR_DEPARTAMENTO:
                    return repositorio.crearDepartamento(peticion.texto(Campo.NOMBRE), peticion.entero(Campo.LOCALIZACION));
                case CREAR_CARGO:
                    return repositorio.crearCargo(peticion.texto(Campo.NOMBRE),
                            peticion.decimal(Campo.SUELDO_MINIMO), peticion.decimal(Campo.SUELDO_MAXIMO));
                case INSERTAR_EMPLEADO:
                    return repositorio.insertarEmpleado(leerCamposEmpleado(peticion));
                case CONSULTAR_EMPLEADO:
                    return repositorio.consultarEmpleado(peticion.entero(Campo.ID));
                case ACTUALIZAR_EMPLEADO:
                    return repositorio.actualizarEmpleado(peticion.entero(Campo.ID), leerCamposEmpleado(peticion));
                case CAMBIAR_DOMICILIO:
                    return repositorio.cambiarDomicilio(peticion.entero(Campo.ID),
                            peticion.texto(Campo.DIRECCION), peticion.entero(Campo.CIUDAD));
                case RETIRAR_EMPLEADO:
                    return repositorio.retirarEmpleado(peticion.entero(Campo.ID), peticion.fechaOpcional(Campo.FECHA_RETIRO));
                case LISTAR:
                    return repositorio.listar(peticion.texto(Campo.TABLA));
                case CHAO:
                    return Respuesta.ok("Hasta pronto, " + usuario + ".");
                default:
                    return Respuesta.error("Comando no soportado: " + peticion.getComando());
            }
        } catch (IllegalArgumentException | ReglaNegocioException e) {
            return Respuesta.error(e.getMessage());
        } catch (SQLException e) {
            return Respuesta.error(TraductorErrores.traducir(e));
        } catch (RuntimeException e) {
            servidor.registrar("Error inesperado atendiendo a " + usuario + ": " + e);
            return Respuesta.error("Error interno del servidor: " + e.getMessage());
        }
    }

    /**
     * Toma de la petición los datos del empleado que vienen en ella, convertidos a su tipo.
     * Un campo que viene vacío queda con valor {@code null} (en una actualización, NULL).
     *
     * @param peticion petición recibida
     * @return columnas y valores
     */
    private static Map<CampoEmpleado, Object> leerCamposEmpleado(Peticion peticion) {
        Map<CampoEmpleado, Object> campos = new EnumMap<>(CampoEmpleado.class);
        for (CampoEmpleado campo : CampoEmpleado.values()) {
            String clave = campo.getClave();
            if (!peticion.tiene(clave)) {
                continue;
            }
            switch (campo.getTipo()) {
                case ENTERO:
                    campos.put(campo, peticion.enteroOpcional(clave));
                    break;
                case DECIMAL:
                    campos.put(campo, peticion.decimalOpcional(clave));
                    break;
                case FECHA:
                    campos.put(campo, peticion.fechaOpcional(clave));
                    break;
                default:
                    campos.put(campo, peticion.textoOpcional(clave));
            }
        }
        return campos;
    }

    /**
     * Escribe el resultado de una petición en el log del servidor. Para las operaciones que
     * modifican la base indica si la transacción terminó en COMMIT o en ROLLBACK. No muestra
     * los datos devueltos: esos solo se visualizan en el cliente.
     *
     * @param peticion  petición atendida
     * @param respuesta respuesta enviada
     */
    private void registrar(Peticion peticion, Respuesta respuesta) {
        String resultado;
        if (peticion.getComando().esTransaccional()) {
            resultado = respuesta.esExitosa() ? "COMMIT" : "ROLLBACK (" + respuesta.getMensaje() + ")";
        } else {
            resultado = respuesta.esExitosa() ? "OK" : "ERROR (" + respuesta.getMensaje() + ")";
        }
        servidor.registrar(usuario + " -> " + peticion + " : " + resultado);
    }

    /**
     * Envía una respuesta al cliente.
     *
     * @param salida    canal de escritura hacia el cliente
     * @param respuesta respuesta a enviar
     */
    private static void enviar(PrintWriter salida, Respuesta respuesta) {
        respuesta.codificar().forEach(salida::println);
    }
}
