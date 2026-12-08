# RecursosHumanosSockets: operaciones transaccionales con sockets

Entrega 3 (Escenario 7) del proyecto grupal de **Persistencia y Datos Transaccionales**.
Politécnico Grancolombiano, Grupo B02, SubGrupo 3.

Une las dos entregas anteriores: los **sockets** de la entrega 1 y la **base de datos de Recursos Humanos** de la entrega 2 (PostgreSQL 17, base `recursos_humanos`, esquema `rrhh`, usuario `poli01`).

- **Socket Servidor**: recibe las peticiones del cliente y las ejecuta contra la base de datos con JDBC, cada una en su propia transacción (`COMMIT` o `ROLLBACK`).
- **Socket Cliente**: se conecta con la IP y el puerto del servidor, captura los datos del usuario con un menú de consola, envía las transacciones y **muestra los resultados**. El cliente nunca se conecta a la base de datos.

| Operación de la guía | Opción del menú | Qué hace en la base de datos |
|---|---|---|
| **Insert** | 1 a 6 | `INSERT` de país, ciudad, localización, departamento, cargo y empleado |
| **Select** | 7 | `SELECT` con `JOIN` de las 7 tablas: ficha completa del empleado e histórico |
| **Update** | 8 y 9 | `UPDATE` de los datos del empleado; cambio de dirección y ciudad del domicilio |
| **Delete** | 10 | `INSERT` en `historico` y después `UPDATE empl_borrado = TRUE` (borrado lógico) |

---

## 1. Requisitos

| Herramienta | Versión | Para qué |
|---|---|---|
| JDK | **11 o superior** (probado con 21) | Compilar y ejecutar |
| Maven | 3.6 o superior | Compilar, probar y empaquetar (descarga el driver JDBC) |
| PostgreSQL | 17 | Base de datos de la entrega 2, ya creada con los scripts `00`, `01` y `02` |

El único componente externo es el **driver JDBC de PostgreSQL** (`org.postgresql:postgresql`), que Maven descarga solo y que queda dentro del `.jar`.

---

## 2. Estructura del proyecto

```
RecursosHumanosSockets/
├── pom.xml                         Maven: Java 11, driver PostgreSQL, JUnit 5, .jar con dependencias
├── README.md                       Este documento
└── src/
    ├── main/resources/basedatos.properties    URL, usuario y clave de la base de datos
    ├── main/java/co/edu/poligran/rrhh/
    │   ├── protocolo/   Lo que comparten cliente y servidor
    │   │   ├── Comando.java           Operaciones (CREAR_PAIS, INSERTAR_EMPLEADO, RETIRAR_EMPLEADO...)
    │   │   ├── Campo.java             Nombres de los datos que viajan (nombre, sueldo, ciudad...)
    │   │   ├── Peticion.java          Petición cliente -> servidor (una línea de texto)
    │   │   ├── Respuesta.java         Respuesta servidor -> cliente (estado, mensaje y tabla)
    │   │   └── Protocolo.java         Puerto por defecto y nombres de tablas
    │   ├── servidor/    Socket Servidor
    │   │   ├── Servidor.java          ServerSocket, un hilo por cliente y log
    │   │   └── ManejadorCliente.java  Atiende a un cliente: lee peticiones y responde
    │   ├── datos/       Acceso a PostgreSQL con JDBC (solo lo usa el servidor)
    │   │   ├── ConexionBD.java        Abre conexiones (lee basedatos.properties)
    │   │   ├── RepositorioRrhh.java   Sentencias SQL y transacciones
    │   │   ├── CampoEmpleado.java     Columnas de EMPLEADOS que se pueden insertar o cambiar
    │   │   ├── ReglaNegocioException.java   Regla de negocio incumplida
    │   │   └── TraductorErrores.java  Errores de PostgreSQL -> mensajes en español
    │   └── cliente/     Socket Cliente
    │       ├── Cliente.java           Menú de consola y captura de datos
    │       ├── ConexionServidor.java  Socket hacia el servidor (envía y recibe)
    │       └── PresentadorTabla.java  Muestra los resultados como tabla
    └── test/java/co/edu/poligran/rrhh/
        ├── protocolo/PeticionTest.java, RespuestaTest.java   Pruebas del protocolo
        └── FlujoTransaccionalTest.java                       Prueba de punta a punta de los casos a-d
```

---

## 3. Configurar la conexión con la base de datos

El servidor usa los datos de `src/main/resources/basedatos.properties`:

```properties
db.url=jdbc:postgresql://localhost:5432/recursos_humanos?currentSchema=rrhh
db.usuario=poli01
db.clave=poli01@258
```

Si en su equipo la clave o el puerto de PostgreSQL son otros, no hace falta recompilar. Puede:

- copiar `basedatos.properties` a la carpeta desde la que ejecuta el servidor y editarlo, o
- pasar los valores al ejecutar: `java -Ddb.clave=otraClave -cp ... Servidor`.

---

## 4. Compilar

Abra una terminal en la carpeta `RecursosHumanosSockets`:

```bash
mvn clean package
```

Se genera `target/recursos-humanos-sockets-1.0.0.jar`, que trae el driver de PostgreSQL incluido.

---

## 5. Ejecutar

> En Windows, antes de ejecutar, ponga la consola en UTF-8 para ver bien las tildes: `chcp 65001` (o use Windows Terminal).

### 5.1 Socket Servidor (una terminal)

```bash
java -cp target/recursos-humanos-sockets-1.0.0.jar co.edu.poligran.rrhh.servidor.Servidor
```

Escucha en el puerto **59420** (para otro puerto, páselo como argumento). Al iniciar verifica la conexión con la base de datos:

```
[13:44:04] Base de datos: PostgreSQL 17.6, base recursos_humanos, usuario poli01, esquema rrhh
[13:44:04] Servidor iniciado y contestando OK en el puerto 59420
```

### 5.2 Socket Cliente (otra terminal; puede abrir varios)

```bash
java -cp target/recursos-humanos-sockets-1.0.0.jar co.edu.poligran.rrhh.cliente.Cliente
```

```
IP del servidor [127.0.0.1]:
Puerto de la conexión [59420]:
Escriba su nombre de usuario: poli01
```

En cualquier campo que pida un ID puede escribir **`?`** para ver la lista de esa tabla.

### 5.3 Desde Eclipse o NetBeans

1. **Eclipse:** `File > Import > Maven > Existing Maven Projects`. **NetBeans:** `File > Open Project`.
2. Ejecute `servidor/Servidor.java` y luego `cliente/Cliente.java` con *Run As > Java Application*.

---

## 6. Guion de la prueba para el documento y el video (casos a, b, c y d)

Con el servidor y un cliente abiertos:

**a. Crear un país, una ciudad, una localización, un departamento, un cargo y un empleado**

| Opción | Datos de ejemplo |
|---|---|
| 1. Crear país | `Ecuador` |
| 2. Crear ciudad | `Quito`, país: el ID de Ecuador |
| 3. Crear localización | `Av. Amazonas N24-03`, ciudad: Quito (sede del departamento) |
| 4. Crear departamento | `Logística`, localización: la de Av. Amazonas |
| 5. Crear cargo | `Coordinador de logística`, mínimo `3000000`, máximo `5000000` |
| 3. Crear localización | `Calle Guayaquil 1520`, ciudad: Quito (domicilio del empleado) |
| 6. Insertar empleado | `Sofía`, `Andrea`, `sofia.andrea@rrhh-demo.example`, `1996-04-12`, sueldo `4000000`, comisión `0`, el cargo y el departamento nuevos, jefe `1`, domicilio: la de Calle Guayaquil |

**b. Consultar el empleado:** opción 7 con el ID del empleado creado.

**c. Retirar el empleado:** opción 10. En la respuesta y en la consulta (opción 7) se ve `Estado: Retirado` y una línea nueva en el histórico con el cargo y el departamento que dejó.

**d. Cambiar dirección y ciudad** *(hágalo antes del caso c, porque a un empleado retirado no se le puede cambiar nada)*: cree otra ciudad (opción 2, por ejemplo `Cuenca`), use la opción 9 con la nueva dirección y la nueva ciudad, y consulte el empleado (opción 7) para comprobar el cambio.

Orden sugerido para el video: **a → b → d → c**. Luego, en pgAdmin, consulte las tablas `empleados`, `localizaciones` e `historico` del esquema `rrhh` para mostrar que los cambios quedaron en la base de datos.

**Para mostrar el ROLLBACK:** use la opción 8 para poner un sueldo fuera del rango del cargo (por ejemplo `12000000` a un analista). El servidor responde `ERROR`, el log dice `ROLLBACK` y, al consultar, el sueldo sigue igual.

---

## 7. Diseño

### 7.1 Modelo de comunicaciones

```
 ┌──────────────────┐   petición (1 línea)   ┌──────────────────────────────┐   JDBC    ┌──────────────────┐
 │  Socket Cliente  │ ─────────────────────▶ │  Socket Servidor :59420      │ ────────▶ │  PostgreSQL 17   │
 │  menú de consola │ ◀───────────────────── │  ManejadorCliente (1 hilo    │ ◀──────── │  recursos_humanos│
 │  muestra la tabla│   respuesta (tabla)    │  por cliente) + Repositorio  │           │  esquema rrhh    │
 └──────────────────┘                        └──────────────────────────────┘           └──────────────────┘
```

- Los resultados **se ejecutan en el servidor** y **solo se visualizan en el cliente**. El log del servidor registra quién pidió qué y si terminó en `COMMIT` o `ROLLBACK`, pero no muestra los datos.
- IP en pruebas locales: `127.0.0.1`. En una red local, los clientes usan la IP del equipo servidor (`ipconfig`), y el firewall debe permitir el puerto 59420.

### 7.2 Protocolo

Es un protocolo de texto en UTF-8. **Petición** (una línea; los valores van codificados como en una URL, así que pueden tener espacios, tildes o `;`):

```
CAMBIAR_DOMICILIO;id=6;direccion=Calle+Larga+7-45;ciudad=8
```

**Respuesta**: un encabezado `ESTADO|líneas|mensaje` y, si hay datos, una línea de columnas y una por fila (separadas por tabulador):

```
OK|3|Empleado 6.
Campo	Valor
ID	6
Estado	Retirado
```

| Comando | Datos |
|---|---|
| `CONECTAR` | `usuario` |
| `CREAR_PAIS` | `nombre` |
| `CREAR_CIUDAD` | `nombre`, `pais` |
| `CREAR_LOCALIZACION` | `direccion`, `ciudad` |
| `CREAR_DEPARTAMENTO` | `nombre`, `localizacion` |
| `CREAR_CARGO` | `nombre`, `sueldoMinimo`, `sueldoMaximo` |
| `INSERTAR_EMPLEADO` | `primerNombre`, `segundoNombre`, `email`, `fechaNacimiento`, `sueldo`, `comision`, `cargo`, `departamento`, `gerente`, `domicilio` |
| `CONSULTAR_EMPLEADO` | `id` |
| `ACTUALIZAR_EMPLEADO` | `id` y solo los campos que cambian (vacío = dejar en NULL) |
| `CAMBIAR_DOMICILIO` | `id`, `direccion`, `ciudad` |
| `RETIRAR_EMPLEADO` | `id`, `fechaRetiro` (opcional; por defecto hoy) |
| `LISTAR` | `tabla` (`paises`, `ciudades`, `localizaciones`, `departamentos`, `cargos`, `empleados`) |
| `CHAO` | — |

### 7.3 Transacciones (ACID)

Cada operación que escribe en la base se ejecuta en `RepositorioRrhh.enTransaccion(...)`:

```java
conexion.setAutoCommit(false);     // BEGIN
... sentencias ...
conexion.commit();                 // COMMIT si todo salió bien
// si algo falla:  conexion.rollback();   ROLLBACK: no queda nada a medias
```

| Operación | Sentencias dentro de la misma transacción |
|---|---|
| Insertar empleado | valida el rango salarial del cargo y que el jefe esté activo → `INSERT ... RETURNING empl_id` |
| Actualizar empleado | `SELECT ... FOR UPDATE` → validaciones → `INSERT` en histórico si cambia el cargo o el departamento → `UPDATE` |
| Cambiar domicilio (caso d) | `SELECT ... FOR UPDATE` → `INSERT` de la nueva localización → `UPDATE empl_localiz_id` |
| Retirar (caso c) | `SELECT ... FOR UPDATE` → `INSERT` en `historico` → `UPDATE empl_borrado = TRUE` |

- **Atomicidad:** en el retiro, el `INSERT` en el histórico y la marca de borrado se guardan juntos o no se guarda ninguno.
- **Consistencia:** las reglas se validan en Java (rango salarial, jefe activo, empleado no retirado) y en la base (PK, FK, UNIQUE y CHECK de la entrega 2). `TraductorErrores` convierte cada restricción incumplida en un mensaje claro.
- **Aislamiento:** `SELECT ... FOR UPDATE` bloquea la fila del empleado; si dos clientes lo modifican al tiempo, el segundo espera a que termine el primero.
- **Durabilidad:** después del `COMMIT`, PostgreSQL garantiza que los cambios quedan guardados aunque el servidor se caiga.
- El **borrado es lógico** porque la llave foránea `fk_historico_empleados` (`ON DELETE RESTRICT`) impide borrar físicamente a un empleado con histórico, y así se conserva su trayectoria.
- Todas las sentencias usan `PreparedStatement` con parámetros `?`: los datos del usuario nunca se pegan al SQL, lo que evita la **inyección de SQL**.

### 7.4 Concurrencia

El servidor atiende varios clientes a la vez (un hilo por cliente, `Executors.newCachedThreadPool()`). Cada operación abre su propia conexión JDBC y la cierra al terminar (*try-with-resources*).

---

## 8. Pruebas

```bash
mvn test
```

Ejecuta las pruebas del protocolo. La prueba de punta a punta (`FlujoTransaccionalTest`) levanta un servidor, se conecta como cliente y recorre los casos a-d, incluidos los `ROLLBACK`. Como escribe en la base, solo corre si se le indica la base; use un **esquema de pruebas**, no el esquema real:

```bash
mvn test "-Ddb.url=jdbc:postgresql://localhost:5432/recursos_humanos?currentSchema=rrhh_pruebas"
```

El esquema `rrhh_pruebas` se crea ejecutando los scripts `01` y `02` de la entrega 2 con `rrhh` cambiado por `rrhh_pruebas`.

---

## 9. Javadoc

```bash
mvn javadoc:javadoc
```

Se genera en `target/reports/apidocs/index.html`.

---

## 10. Solución de problemas

| Problema | Causa / solución |
|---|---|
| `No fue posible conectarse a la base de datos: Connection refused` | PostgreSQL no está encendido. Inicie el servicio `postgresql-x64-17`. |
| `la autentificación password falló para el usuario «poli01»` | La clave no coincide. Corríjala en `basedatos.properties` o con `-Ddb.clave=...`. |
| `no existe la relación «empleados»` | El esquema `rrhh` no existe en esa base. Ejecute los scripts `01` y `02` de la entrega 2. |
| `Address already in use` | El puerto 59420 está ocupado. Cierre el otro servidor o use otro puerto: `... Servidor 6000`. |
| El cliente no conecta desde otro equipo | Use la IP del servidor y permita Java en el firewall de Windows. |
| Las tildes se ven mal | `chcp 65001` antes de ejecutar, o use Windows Terminal. |
