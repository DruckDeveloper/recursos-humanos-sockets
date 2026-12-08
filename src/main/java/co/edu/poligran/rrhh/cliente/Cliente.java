package co.edu.poligran.rrhh.cliente;

import co.edu.poligran.rrhh.protocolo.Campo;
import co.edu.poligran.rrhh.protocolo.Comando;
import co.edu.poligran.rrhh.protocolo.Peticion;
import co.edu.poligran.rrhh.protocolo.Protocolo;
import co.edu.poligran.rrhh.protocolo.Respuesta;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;

/**
 * Socket cliente de Recursos Humanos, con menú de consola.
 * <p>
 * Pide la IP y el puerto del socket servidor y el nombre del usuario, se conecta y muestra
 * un menú con las operaciones. Por cada opción captura los datos del usuario, arma una
 * {@link Peticion}, la envía al servidor y muestra la {@link Respuesta} con el
 * {@link PresentadorTabla}. El cliente no se conecta a la base de datos: todas las
 * operaciones las ejecuta el servidor.
 * </p>
 * <p>
 * En los campos que piden un ID se puede escribir {@code ?} para ver la lista de
 * registros de la tabla correspondiente.
 * </p>
 * <p>
 * Uso: {@code java -cp <classpath> co.edu.poligran.rrhh.cliente.Cliente}
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public class Cliente {

    private final BufferedReader consola;
    private final PrintStream pantalla;

    /** Conexión con el servidor; es {@code null} hasta que el usuario se conecta. */
    private ConexionServidor conexion;

    /**
     * Crea el cliente.
     *
     * @param consola  lector del teclado
     * @param pantalla salida de la consola
     */
    public Cliente(BufferedReader consola, PrintStream pantalla) {
        this.consola = consola;
        this.pantalla = pantalla;
    }

    /**
     * Pide los datos de conexión, se conecta con el servidor y atiende el menú hasta que
     * el usuario elige salir.
     *
     * @throws IOException si no es posible conectarse o se pierde la conexión
     */
    public void iniciar() throws IOException {
        pantalla.println("=== Socket cliente - Recursos Humanos ===");
        String ip = conValorPorDefecto("IP del servidor", Protocolo.IP_POR_DEFECTO);
        int puerto = leerPuerto();
        String usuario = obligatorio("Escriba su nombre de usuario");
        try (ConexionServidor nuevaConexion = new ConexionServidor(ip, puerto)) {
            conexion = nuevaConexion;
            pantalla.println("Conectado a " + ip + ":" + puerto);
            Respuesta bienvenida = enviar(new Peticion(Comando.CONECTAR).con(Campo.USUARIO, usuario));
            if (bienvenida.esExitosa()) {
                atenderMenu();
            }
        }
        pantalla.println("Conexión con el servidor finalizada.");
    }

    /**
     * Muestra el menú y ejecuta la opción elegida, hasta que el usuario elige salir.
     *
     * @throws IOException si se pierde la conexión o se cierra el teclado
     */
    private void atenderMenu() throws IOException {
        while (true) {
            pantalla.println();
            pantalla.println("================ Recursos Humanos ================");
            pantalla.println(" Caso a: creación de datos");
            pantalla.println("   1. Crear país");
            pantalla.println("   2. Crear ciudad");
            pantalla.println("   3. Crear localización");
            pantalla.println("   4. Crear departamento");
            pantalla.println("   5. Crear cargo");
            pantalla.println("   6. Insertar empleado                  (Insert)");
            pantalla.println(" Operaciones sobre un empleado");
            pantalla.println("   7. Consultar empleado                 (Select)");
            pantalla.println("   8. Actualizar datos de un empleado    (Update)");
            pantalla.println("   9. Cambiar dirección y ciudad         (Update)");
            pantalla.println("  10. Retirar empleado                   (Delete lógico + histórico)");
            pantalla.println(" Otras");
            pantalla.println("  11. Listar una tabla");
            pantalla.println("   0. Salir");
            pantalla.println("==================================================");
            switch (leer("Opción")) {
                case "1":
                    crearPais();
                    break;
                case "2":
                    crearCiudad();
                    break;
                case "3":
                    crearLocalizacion();
                    break;
                case "4":
                    crearDepartamento();
                    break;
                case "5":
                    crearCargo();
                    break;
                case "6":
                    insertarEmpleado();
                    break;
                case "7":
                    consultarEmpleado();
                    break;
                case "8":
                    actualizarEmpleado();
                    break;
                case "9":
                    cambiarDomicilio();
                    break;
                case "10":
                    retirarEmpleado();
                    break;
                case "11":
                    listarTabla();
                    break;
                case "0":
                    enviar(new Peticion(Comando.CHAO));
                    return;
                default:
                    pantalla.println("Opción inválida.");
            }
        }
    }

    /**
     * Opción 1: crea un país.
     *
     * @throws IOException si se pierde la conexión
     */
    private void crearPais() throws IOException {
        enviar(new Peticion(Comando.CREAR_PAIS)
                .con(Campo.NOMBRE, obligatorio("Nombre del país")));
    }

    /**
     * Opción 2: crea una ciudad de un país.
     *
     * @throws IOException si se pierde la conexión
     */
    private void crearCiudad() throws IOException {
        enviar(new Peticion(Comando.CREAR_CIUDAD)
                .con(Campo.NOMBRE, obligatorio("Nombre de la ciudad"))
                .con(Campo.PAIS, id("País", Protocolo.TABLA_PAISES)));
    }

    /**
     * Opción 3: crea una localización (dirección) en una ciudad.
     *
     * @throws IOException si se pierde la conexión
     */
    private void crearLocalizacion() throws IOException {
        enviar(new Peticion(Comando.CREAR_LOCALIZACION)
                .con(Campo.DIRECCION, obligatorio("Dirección"))
                .con(Campo.CIUDAD, id("Ciudad", Protocolo.TABLA_CIUDADES)));
    }

    /**
     * Opción 4: crea un departamento con sede en una localización.
     *
     * @throws IOException si se pierde la conexión
     */
    private void crearDepartamento() throws IOException {
        enviar(new Peticion(Comando.CREAR_DEPARTAMENTO)
                .con(Campo.NOMBRE, obligatorio("Nombre del departamento"))
                .con(Campo.LOCALIZACION, id("Localización de la sede", Protocolo.TABLA_LOCALIZACIONES)));
    }

    /**
     * Opción 5: crea un cargo con su rango salarial.
     *
     * @throws IOException si se pierde la conexión
     */
    private void crearCargo() throws IOException {
        enviar(new Peticion(Comando.CREAR_CARGO)
                .con(Campo.NOMBRE, obligatorio("Nombre del cargo"))
                .con(Campo.SUELDO_MINIMO, obligatorio("Sueldo mínimo (sin puntos de miles)"))
                .con(Campo.SUELDO_MAXIMO, obligatorio("Sueldo máximo (sin puntos de miles)")));
    }

    /**
     * Opción 6 (Insert): inserta un empleado.
     *
     * @throws IOException si se pierde la conexión
     */
    private void insertarEmpleado() throws IOException {
        enviar(new Peticion(Comando.INSERTAR_EMPLEADO)
                .con(Campo.PRIMER_NOMBRE, obligatorio("Primer nombre"))
                .con(Campo.SEGUNDO_NOMBRE, opcional("Segundo nombre"))
                .con(Campo.EMAIL, obligatorio("Correo"))
                .con(Campo.FECHA_NACIMIENTO, obligatorio("Fecha de nacimiento (AAAA-MM-DD)"))
                .con(Campo.SUELDO, obligatorio("Sueldo (sin puntos de miles)"))
                .con(Campo.COMISION, conValorPorDefecto("Comisión en %", "0"))
                .con(Campo.CARGO, id("Cargo", Protocolo.TABLA_CARGOS))
                .con(Campo.DEPARTAMENTO, id("Departamento", Protocolo.TABLA_DEPARTAMENTOS))
                .con(Campo.GERENTE, idOpcional("Jefe (empleado)", Protocolo.TABLA_EMPLEADOS))
                .con(Campo.DOMICILIO, idOpcional("Localización del domicilio", Protocolo.TABLA_LOCALIZACIONES)));
    }

    /**
     * Opción 7 (Select): consulta la ficha de un empleado.
     *
     * @throws IOException si se pierde la conexión
     */
    private void consultarEmpleado() throws IOException {
        enviar(new Peticion(Comando.CONSULTAR_EMPLEADO)
                .con(Campo.ID, id("Empleado", Protocolo.TABLA_EMPLEADOS)));
    }

    /**
     * Opción 8 (Update): actualiza los datos de un empleado. Solo se envían los campos que
     * el usuario cambia.
     *
     * @throws IOException si se pierde la conexión
     */
    private void actualizarEmpleado() throws IOException {
        String id = id("Empleado a actualizar", Protocolo.TABLA_EMPLEADOS);
        pantalla.println("Escriba solo los datos que quiere cambiar (Enter deja el dato como está).");
        Peticion peticion = new Peticion(Comando.ACTUALIZAR_EMPLEADO).con(Campo.ID, id)
                .con(Campo.PRIMER_NOMBRE, cambio("Primer nombre", false))
                .con(Campo.SEGUNDO_NOMBRE, cambio("Segundo nombre", true))
                .con(Campo.EMAIL, cambio("Correo", false))
                .con(Campo.FECHA_NACIMIENTO, cambio("Fecha de nacimiento (AAAA-MM-DD)", false))
                .con(Campo.SUELDO, cambio("Sueldo", false))
                .con(Campo.COMISION, cambio("Comisión en %", false))
                .con(Campo.CARGO, cambioId("Cargo", Protocolo.TABLA_CARGOS, false))
                .con(Campo.DEPARTAMENTO, cambioId("Departamento", Protocolo.TABLA_DEPARTAMENTOS, false))
                .con(Campo.GERENTE, cambioId("Jefe (empleado)", Protocolo.TABLA_EMPLEADOS, true));
        if (peticion.getDatos().size() == 1) {
            pantalla.println("No indicó ningún cambio; no se envió nada al servidor.");
            return;
        }
        enviar(peticion);
    }

    /**
     * Opción 9 (Update, caso d): cambia la dirección y la ciudad del domicilio de un empleado.
     *
     * @throws IOException si se pierde la conexión
     */
    private void cambiarDomicilio() throws IOException {
        enviar(new Peticion(Comando.CAMBIAR_DOMICILIO)
                .con(Campo.ID, id("Empleado", Protocolo.TABLA_EMPLEADOS))
                .con(Campo.DIRECCION, obligatorio("Nueva dirección"))
                .con(Campo.CIUDAD, id("Nueva ciudad", Protocolo.TABLA_CIUDADES)));
    }

    /**
     * Opción 10 (Delete lógico, caso c): retira a un empleado, previa confirmación.
     *
     * @throws IOException si se pierde la conexión
     */
    private void retirarEmpleado() throws IOException {
        String id = id("Empleado a retirar", Protocolo.TABLA_EMPLEADOS);
        String fecha = leer("Fecha del retiro AAAA-MM-DD (Enter = hoy)");
        if (!leer("¿Confirma el retiro del empleado " + id + "? (s/n)").equalsIgnoreCase("s")) {
            pantalla.println("Retiro cancelado; no se envió nada al servidor.");
            return;
        }
        enviar(new Peticion(Comando.RETIRAR_EMPLEADO).con(Campo.ID, id).con(Campo.FECHA_RETIRO, fecha));
    }

    /**
     * Opción 11: lista los registros de una tabla.
     *
     * @throws IOException si se pierde la conexión
     */
    private void listarTabla() throws IOException {
        String[] tablas = {Protocolo.TABLA_PAISES, Protocolo.TABLA_CIUDADES, Protocolo.TABLA_LOCALIZACIONES,
                Protocolo.TABLA_DEPARTAMENTOS, Protocolo.TABLA_CARGOS, Protocolo.TABLA_EMPLEADOS};
        for (int i = 0; i < tablas.length; i++) {
            pantalla.println("   " + (i + 1) + ". " + tablas[i]);
        }
        String opcion = leer("Tabla");
        try {
            listar(tablas[Integer.parseInt(opcion) - 1]);
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            pantalla.println("Opción inválida.");
        }
    }

    /**
     * Envía una petición al servidor y muestra la respuesta.
     *
     * @param peticion petición a enviar
     * @return la respuesta del servidor
     * @throws IOException si se pierde la conexión
     */
    private Respuesta enviar(Peticion peticion) throws IOException {
        Respuesta respuesta = conexion.enviar(peticion);
        PresentadorTabla.mostrar(respuesta, pantalla);
        return respuesta;
    }

    /**
     * Pide al servidor y muestra los registros de una tabla.
     *
     * @param tabla nombre de la tabla
     * @throws IOException si se pierde la conexión
     */
    private void listar(String tabla) throws IOException {
        enviar(new Peticion(Comando.LISTAR).con(Campo.TABLA, tabla));
    }

    /**
     * Muestra una etiqueta y lee una línea del teclado.
     *
     * @param etiqueta texto que se muestra al usuario
     * @return lo que escribió el usuario, sin espacios al inicio ni al final
     * @throws IOException si se cierra la entrada del teclado
     */
    private String leer(String etiqueta) throws IOException {
        pantalla.print(etiqueta + ": ");
        pantalla.flush();
        String linea = consola.readLine();
        if (linea == null) {
            throw new EOFException("Se cerró la entrada del teclado.");
        }
        return linea.trim();
    }

    /**
     * Lee un dato obligatorio; insiste hasta que el usuario escriba algo.
     *
     * @param etiqueta texto que se muestra al usuario
     * @return el dato escrito
     * @throws IOException si se cierra la entrada del teclado
     */
    private String obligatorio(String etiqueta) throws IOException {
        while (true) {
            String valor = leer(etiqueta);
            if (!valor.isEmpty()) {
                return valor;
            }
            pantalla.println("Este dato es obligatorio.");
        }
    }

    /**
     * Lee un dato opcional.
     *
     * @param etiqueta texto que se muestra al usuario
     * @return el dato escrito, o {@code null} si el usuario solo presionó Enter
     * @throws IOException si se cierra la entrada del teclado
     */
    private String opcional(String etiqueta) throws IOException {
        String valor = leer(etiqueta + " (Enter para omitir)");
        return valor.isEmpty() ? null : valor;
    }

    /**
     * Lee un dato con un valor por defecto.
     *
     * @param etiqueta   texto que se muestra al usuario
     * @param porDefecto valor si el usuario solo presiona Enter
     * @return el dato escrito o el valor por defecto
     * @throws IOException si se cierra la entrada del teclado
     */
    private String conValorPorDefecto(String etiqueta, String porDefecto) throws IOException {
        String valor = leer(etiqueta + " [" + porDefecto + "]");
        return valor.isEmpty() ? porDefecto : valor;
    }

    /**
     * Lee el puerto del servidor; insiste hasta que sea un número válido.
     *
     * @return el puerto
     * @throws IOException si se cierra la entrada del teclado
     */
    private int leerPuerto() throws IOException {
        while (true) {
            String valor = conValorPorDefecto("Puerto de la conexión", String.valueOf(Protocolo.PUERTO_POR_DEFECTO));
            try {
                int puerto = Integer.parseInt(valor);
                if (puerto > 0 && puerto <= 65535) {
                    return puerto;
                }
            } catch (NumberFormatException e) {
                // Se vuelve a preguntar.
            }
            pantalla.println("El puerto debe ser un número entre 1 y 65535.");
        }
    }

    /**
     * Lee un ID obligatorio. Si el usuario escribe {@code ?}, muestra la lista de la tabla y vuelve a preguntar.
     *
     * @param etiqueta texto que se muestra al usuario
     * @param tabla    tabla de la que se muestra la lista
     * @return el ID escrito
     * @throws IOException si se pierde la conexión o se cierra el teclado
     */
    private String id(String etiqueta, String tabla) throws IOException {
        return leerId(etiqueta + " (ID; ? = ver lista)", tabla, false, false);
    }

    /**
     * Lee un ID opcional. Si el usuario escribe {@code ?}, muestra la lista de la tabla y vuelve a preguntar.
     *
     * @param etiqueta texto que se muestra al usuario
     * @param tabla    tabla de la que se muestra la lista
     * @return el ID escrito, o {@code null} si el usuario solo presionó Enter
     * @throws IOException si se pierde la conexión o se cierra el teclado
     */
    private String idOpcional(String etiqueta, String tabla) throws IOException {
        return leerId(etiqueta + " (ID; ? = ver lista; Enter para omitir)", tabla, true, false);
    }

    /**
     * Lee un dato que se quiere cambiar en una actualización.
     *
     * @param etiqueta    texto que se muestra al usuario
     * @param puedeVaciar si el dato se puede dejar vacío escribiendo {@code -}
     * @return {@code null} si no cambia, cadena vacía si se vacía, o el valor nuevo
     * @throws IOException si se cierra la entrada del teclado
     */
    private String cambio(String etiqueta, boolean puedeVaciar) throws IOException {
        String valor = leer(etiqueta + (puedeVaciar ? " [Enter = sin cambio; - = dejar vacío]" : " [Enter = sin cambio]"));
        if (valor.isEmpty()) {
            return null;
        }
        return puedeVaciar && valor.equals("-") ? "" : valor;
    }

    /**
     * Lee un ID que se quiere cambiar en una actualización.
     *
     * @param etiqueta    texto que se muestra al usuario
     * @param tabla       tabla de la que se muestra la lista con {@code ?}
     * @param puedeVaciar si el dato se puede dejar vacío escribiendo {@code -}
     * @return {@code null} si no cambia, cadena vacía si se vacía, o el ID nuevo
     * @throws IOException si se pierde la conexión o se cierra el teclado
     */
    private String cambioId(String etiqueta, String tabla, boolean puedeVaciar) throws IOException {
        String ayuda = puedeVaciar ? " (ID; ? = ver lista; Enter = sin cambio; - = quitar)" : " (ID; ? = ver lista; Enter = sin cambio)";
        return leerId(etiqueta + ayuda, tabla, true, puedeVaciar);
    }

    /**
     * Lee un ID del teclado y valida que sea un número entero.
     *
     * @param etiqueta    texto que se muestra al usuario
     * @param tabla       tabla de la que se muestra la lista con {@code ?}
     * @param puedeOmitir si Enter sin escribir nada es válido (devuelve {@code null})
     * @param puedeVaciar si {@code -} es válido (devuelve cadena vacía)
     * @return el ID, {@code null} o cadena vacía
     * @throws IOException si se pierde la conexión o se cierra el teclado
     */
    private String leerId(String etiqueta, String tabla, boolean puedeOmitir, boolean puedeVaciar) throws IOException {
        while (true) {
            String valor = leer(etiqueta);
            if (valor.equals("?")) {
                listar(tabla);
            } else if (valor.isEmpty() && puedeOmitir) {
                return null;
            } else if (valor.equals("-") && puedeVaciar) {
                return "";
            } else if (valor.matches("\\d+")) {
                return valor;
            } else {
                pantalla.println("Escriba un ID numérico.");
            }
        }
    }

    /**
     * Determina la codificación con la que la consola entrega el texto del teclado.
     * En Windows la consola suele usar una página de códigos como la 850, no UTF-8; si se
     * leyera con otra codificación, las tildes y la ñ llegarían dañadas a la base de datos.
     *
     * @return codificación de la consola, o la codificación por defecto de la JVM si no se conoce
     */
    private static Charset codificacionConsola() {
        String nombre = System.getProperty("stdin.encoding",
                System.getProperty("stdout.encoding", System.getProperty("sun.stdout.encoding")));
        try {
            return nombre == null ? Charset.defaultCharset() : Charset.forName(nombre);
        } catch (IllegalArgumentException e) {
            return Charset.defaultCharset();
        }
    }

    /**
     * Punto de entrada del socket cliente.
     *
     * @param args no se usan
     */
    public static void main(String[] args) {
        BufferedReader consola = new BufferedReader(new InputStreamReader(System.in, codificacionConsola()));
        try {
            new Cliente(consola, System.out).iniciar();
        } catch (EOFException e) {
            System.out.println();
            System.out.println("Fin de la sesión: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("Error de comunicación con el servidor: " + e.getMessage());
        }
    }
}
