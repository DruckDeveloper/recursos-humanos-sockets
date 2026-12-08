package co.edu.poligran.rrhh.servidor;

import co.edu.poligran.rrhh.datos.ConexionBD;
import co.edu.poligran.rrhh.datos.RepositorioRrhh;
import co.edu.poligran.rrhh.protocolo.Protocolo;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Socket servidor de Recursos Humanos.
 * <p>
 * Abre un {@link ServerSocket} en el puerto indicado y espera a los socket clientes.
 * Atiende cada conexión en un hilo propio con un {@link ManejadorCliente}, que recibe las
 * peticiones y las resuelve contra la base de datos mediante el {@link RepositorioRrhh}.
 * </p>
 * <p>
 * Las operaciones se ejecutan en la base de datos desde aquí, pero sus resultados solo se
 * muestran en el cliente: el log del servidor registra quién pidió qué y si la transacción
 * terminó en COMMIT o en ROLLBACK, sin mostrar los datos consultados.
 * </p>
 * <p>
 * Uso: {@code java -cp <classpath> co.edu.poligran.rrhh.servidor.Servidor [puerto]}
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public class Servidor {

    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** Puerto TCP en el que escucha el servidor (0 = cualquier puerto libre). */
    private final int puerto;

    /** Acceso a la base de datos, compartido por todos los clientes. */
    private final RepositorioRrhh repositorio;

    /** Grupo de hilos que atiende a los clientes de forma concurrente. */
    private final ExecutorService hilos = Executors.newCachedThreadPool();

    /** Socket servidor; es {@code null} hasta que se llama a {@link #abrir()}. */
    private volatile ServerSocket socketServidor;

    /**
     * Crea el servidor.
     *
     * @param puerto      puerto TCP entre 1 y 65535, o 0 para que el sistema elija uno libre
     * @param repositorio acceso a la base de datos
     */
    public Servidor(int puerto, RepositorioRrhh repositorio) {
        this.puerto = puerto;
        this.repositorio = repositorio;
    }

    /**
     * Abre el socket servidor en el puerto configurado.
     *
     * @return el puerto en el que quedó escuchando
     * @throws IOException si el puerto está ocupado
     */
    public int abrir() throws IOException {
        socketServidor = new ServerSocket(puerto);
        registrar("Servidor iniciado y contestando OK en el puerto " + socketServidor.getLocalPort());
        return socketServidor.getLocalPort();
    }

    /**
     * Acepta clientes hasta que se llame a {@link #detener()}. Entrega cada conexión
     * aceptada a un {@link ManejadorCliente} que corre en su propio hilo.
     *
     * @throws IOException si falla la red
     */
    public void atender() throws IOException {
        try {
            while (!socketServidor.isClosed()) {
                try {
                    Socket socketCliente = socketServidor.accept();
                    hilos.execute(new ManejadorCliente(socketCliente, this, repositorio));
                } catch (SocketException e) {
                    if (!socketServidor.isClosed()) {
                        throw e;
                    }
                }
            }
        } finally {
            hilos.shutdownNow();
        }
    }

    /**
     * Cierra el socket servidor; {@link #atender()} termina y deja de aceptar clientes.
     */
    public void detener() {
        try {
            if (socketServidor != null) {
                socketServidor.close();
            }
        } catch (IOException e) {
            registrar("Error al cerrar el servidor: " + e.getMessage());
        }
    }

    /**
     * Escribe un evento en el log del servidor (consola) con la hora actual.
     *
     * @param evento descripción del evento
     */
    synchronized void registrar(String evento) {
        System.out.println("[" + LocalTime.now().format(FORMATO_HORA) + "] " + evento);
    }

    /**
     * Punto de entrada del servidor: verifica la conexión con la base de datos y atiende clientes.
     *
     * @param args opcionalmente, el puerto en la primera posición
     */
    public static void main(String[] args) {
        int puerto = Protocolo.PUERTO_POR_DEFECTO;
        if (args.length > 0) {
            try {
                puerto = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Puerto inválido: " + args[0]);
                return;
            }
        }
        ConexionBD conexionBD = ConexionBD.desdeConfiguracion();
        Servidor servidor = new Servidor(puerto, new RepositorioRrhh(conexionBD));
        try {
            servidor.registrar("Base de datos: " + conexionBD.describir());
        } catch (SQLException e) {
            System.err.println("No fue posible conectarse a la base de datos: " + e.getMessage());
            System.err.println("Revise que PostgreSQL esté encendido y los datos de " + ConexionBD.ARCHIVO_CONFIGURACION + ".");
            return;
        }
        try {
            servidor.abrir();
            servidor.atender();
        } catch (IOException e) {
            System.err.println("No fue posible iniciar el servidor: " + e.getMessage());
        }
    }
}
