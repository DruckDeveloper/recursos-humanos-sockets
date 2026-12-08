package co.edu.poligran.rrhh;

import co.edu.poligran.rrhh.cliente.ConexionServidor;
import co.edu.poligran.rrhh.datos.ConexionBD;
import co.edu.poligran.rrhh.datos.RepositorioRrhh;
import co.edu.poligran.rrhh.protocolo.Campo;
import co.edu.poligran.rrhh.protocolo.Comando;
import co.edu.poligran.rrhh.protocolo.Peticion;
import co.edu.poligran.rrhh.protocolo.Respuesta;
import co.edu.poligran.rrhh.servidor.Servidor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prueba de integración de punta a punta: socket cliente, socket servidor y PostgreSQL.
 * <p>
 * Recorre los casos a, b, c y d de la guía y verifica que las transacciones fallidas
 * no dejan cambios (ROLLBACK). Escribe en la base de datos, así que solo se ejecuta si se
 * indica a qué base conectarse; se recomienda un esquema de pruebas, no el esquema real:
 * </p>
 * <pre>
 * mvn test "-Ddb.url=jdbc:postgresql://localhost:5432/recursos_humanos?currentSchema=rrhh_pruebas"
 * </pre>
 */
@EnabledIfSystemProperty(named = "db.url", matches = ".+")
class FlujoTransaccionalTest {

    private static Servidor servidor;
    private static ConexionServidor cliente;

    /** Sufijo para que los nombres únicos no choquen si la prueba se ejecuta varias veces. */
    private static final String SUFIJO = Long.toString(System.currentTimeMillis() % 1_000_000_000L, 36);

    @BeforeAll
    static void iniciar() throws IOException {
        servidor = new Servidor(0, new RepositorioRrhh(ConexionBD.desdeConfiguracion()));
        int puerto = servidor.abrir();
        Thread hilo = new Thread(() -> {
            try {
                servidor.atender();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }, "servidor-pruebas");
        hilo.setDaemon(true);
        hilo.start();
        cliente = new ConexionServidor("127.0.0.1", puerto);
        assertTrue(cliente.enviar(new Peticion(Comando.CONECTAR).con(Campo.USUARIO, "pruebas")).esExitosa());
    }

    @AfterAll
    static void detener() throws IOException {
        if (cliente != null) {
            cliente.enviar(new Peticion(Comando.CHAO));
            cliente.close();
        }
        if (servidor != null) {
            servidor.detener();
        }
    }

    /** Envía una petición y exige que sea exitosa. */
    private static Respuesta ok(Peticion peticion) throws IOException {
        Respuesta respuesta = cliente.enviar(peticion);
        assertTrue(respuesta.esExitosa(), () -> peticion + " falló: " + respuesta.getMensaje());
        return respuesta;
    }

    /** Envía una petición y exige que falle. */
    private static Respuesta error(Peticion peticion) throws IOException {
        Respuesta respuesta = cliente.enviar(peticion);
        assertFalse(respuesta.esExitosa(), () -> peticion + " debía fallar");
        return respuesta;
    }

    /** ID de la primera fila de una respuesta de creación. */
    private static String id(Respuesta respuesta) {
        return respuesta.getFilas().get(0).get(0);
    }

    private static Respuesta consultar(String empleado) throws IOException {
        return ok(new Peticion(Comando.CONSULTAR_EMPLEADO).con(Campo.ID, empleado));
    }

    @Test
    void casosDeLaGuia() throws IOException {
        // Caso a: crear país, ciudad, localización, departamento, cargo y empleado.
        String pais = id(ok(new Peticion(Comando.CREAR_PAIS).con(Campo.NOMBRE, "Ecuador " + SUFIJO)));
        String quito = id(ok(new Peticion(Comando.CREAR_CIUDAD).con(Campo.NOMBRE, "Quito").con(Campo.PAIS, pais)));
        String sede = id(ok(new Peticion(Comando.CREAR_LOCALIZACION)
                .con(Campo.DIRECCION, "Av. Amazonas N24-03").con(Campo.CIUDAD, quito)));
        String departamento = id(ok(new Peticion(Comando.CREAR_DEPARTAMENTO)
                .con(Campo.NOMBRE, "Logística " + SUFIJO).con(Campo.LOCALIZACION, sede)));
        String cargo = id(ok(new Peticion(Comando.CREAR_CARGO).con(Campo.NOMBRE, "Coordinador " + SUFIJO)
                .con(Campo.SUELDO_MINIMO, "3000000").con(Campo.SUELDO_MAXIMO, "5000000")));
        String domicilio = id(ok(new Peticion(Comando.CREAR_LOCALIZACION)
                .con(Campo.DIRECCION, "Calle Guayaquil 1520").con(Campo.CIUDAD, quito)));
        Respuesta insertado = ok(new Peticion(Comando.INSERTAR_EMPLEADO)
                .con(Campo.PRIMER_NOMBRE, "Sofía").con(Campo.SEGUNDO_NOMBRE, "Andrea")
                .con(Campo.EMAIL, "sofia." + SUFIJO + "@rrhh-demo.example")
                .con(Campo.FECHA_NACIMIENTO, "1996-04-12").con(Campo.SUELDO, "4000000")
                .con(Campo.CARGO, cargo).con(Campo.DEPARTAMENTO, departamento)
                .con(Campo.GERENTE, "1").con(Campo.DOMICILIO, domicilio));
        String empleado = insertado.valorDe("ID");
        assertNotNull(empleado);

        // Caso b: consultar el empleado.
        Respuesta ficha = consultar(empleado);
        assertEquals("Sofía", ficha.valorDe("Primer nombre"));
        assertEquals("Quito", ficha.valorDe("Ciudad"));
        assertEquals("Activo", ficha.valorDe("Estado"));

        // Caso d: cambiar dirección y ciudad, y consultar para verificar.
        String cuenca = id(ok(new Peticion(Comando.CREAR_CIUDAD).con(Campo.NOMBRE, "Cuenca").con(Campo.PAIS, pais)));
        ok(new Peticion(Comando.CAMBIAR_DOMICILIO).con(Campo.ID, empleado)
                .con(Campo.DIRECCION, "Calle Larga 7-45").con(Campo.CIUDAD, cuenca));
        ficha = consultar(empleado);
        assertTrue(ficha.valorDe("Domicilio").startsWith("Calle Larga 7-45"));
        assertEquals("Cuenca", ficha.valorDe("Ciudad"));
        assertEquals("Ecuador " + SUFIJO, ficha.valorDe("País"));

        // Update con un sueldo fuera del rango del cargo: ROLLBACK, el sueldo no cambia.
        Respuesta rechazo = error(new Peticion(Comando.ACTUALIZAR_EMPLEADO).con(Campo.ID, empleado).con(Campo.SUELDO, "9000000"));
        assertTrue(rechazo.getMensaje().contains("fuera del rango"));
        assertEquals("4000000.00", consultar(empleado).valorDe("Sueldo"));

        // Update de sueldo y de departamento: el departamento anterior queda en el histórico.
        ficha = ok(new Peticion(Comando.ACTUALIZAR_EMPLEADO).con(Campo.ID, empleado)
                .con(Campo.SUELDO, "4500000").con(Campo.DEPARTAMENTO, "2"));
        assertEquals("4500000.00", ficha.valorDe("Sueldo"));
        assertTrue(ficha.valorDe("Histórico 1").contains("Logística " + SUFIJO));

        // Caso c: retiro lógico con inserción previa en el histórico.
        ficha = ok(new Peticion(Comando.RETIRAR_EMPLEADO).con(Campo.ID, empleado).con(Campo.FECHA_RETIRO, "2026-12-07"));
        assertEquals("Retirado", ficha.valorDe("Estado"));
        assertTrue(ficha.valorDe("Histórico 2").startsWith("2026-12-07"));

        // Un empleado retirado no se puede volver a retirar ni modificar.
        assertTrue(error(new Peticion(Comando.RETIRAR_EMPLEADO).con(Campo.ID, empleado)).getMensaje().contains("ya está retirado"));
        error(new Peticion(Comando.CAMBIAR_DOMICILIO).con(Campo.ID, empleado)
                .con(Campo.DIRECCION, "Otra").con(Campo.CIUDAD, quito));
        assertEquals("Cuenca", consultar(empleado).valorDe("Ciudad"));
    }

    @Test
    void lasRestriccionesDeLaBaseSeTraducenParaElUsuario() throws IOException {
        assertEquals("Ya existe un país con ese nombre.",
                error(new Peticion(Comando.CREAR_PAIS).con(Campo.NOMBRE, "Colombia")).getMensaje());
        assertEquals("El país indicado no existe.",
                error(new Peticion(Comando.CREAR_CIUDAD).con(Campo.NOMBRE, "X").con(Campo.PAIS, "999999")).getMensaje());
        assertEquals("El sueldo máximo del cargo no puede ser menor que el mínimo.",
                error(new Peticion(Comando.CREAR_CARGO).con(Campo.NOMBRE, "Inválido " + SUFIJO)
                        .con(Campo.SUELDO_MINIMO, "5000000").con(Campo.SUELDO_MAXIMO, "1000000")).getMensaje());
        assertEquals("No existe un empleado con ID 999999.",
                error(new Peticion(Comando.CONSULTAR_EMPLEADO).con(Campo.ID, "999999")).getMensaje());
    }

    @Test
    void listaLasTablas() throws IOException {
        Respuesta empleados = ok(new Peticion(Comando.LISTAR).con(Campo.TABLA, "empleados"));
        assertEquals("Estado", empleados.getColumnas().get(4));
        assertFalse(empleados.getFilas().isEmpty());
        error(new Peticion(Comando.LISTAR).con(Campo.TABLA, "usuarios; DROP TABLE paises"));
    }
}
