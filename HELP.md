# Getting Started

### Reference Documentation

For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.1.1/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.1.1/maven-plugin/build-image.html)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.1.1/reference/data/sql.html#data.sql.jpa-and-spring-data)
* [Spring Boot DevTools](https://docs.spring.io/spring-boot/4.1.1/reference/using/devtools.html)
* [Validation](https://docs.spring.io/spring-boot/4.1.1/reference/io/validation.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.1.1/reference/web/servlet.html)

### Guides

The following guides illustrate how to use some features concretely:

* [Accessing Data with JPA](https://spring.io/guides/gs/accessing-data-jpa/)
* [Validation](https://spring.io/guides/gs/validating-form-input/)
* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the
parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.


## Seguridad: primera fase

Se conserva Spring Boot 4.1.1 y Java 25. La autenticación usa el correo y BCrypt.
El registro público crea exclusivamente ABONADO, aunque el JSON incluya otro rol,
y no crea un abono mensual. Los roles se guardan como texto en usuarios.rol.

En IntelliJ, Run > Edit Configurations > ParkingappApplication > Environment variables,
configura PARKINGAPP_JWT_SECRETO con una clave aleatoria de al menos 32 bytes codificada
como Base64. Puedes generar una con `openssl rand -base64 32`; guárdala de forma privada,
no en archivos compartidos ni en Git. No hay valor predeterminado. La clave debe
mantenerse entre arranques; cambiarla invalida los tokens emitidos.

Para otra base de datos configura SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME y
SPRING_DATASOURCE_PASSWORD. La URL debe incluir currentSchema=parkingapp. El esquema
se valida al arrancar; la aplicación no lo migra automáticamente.

En Postman envía POST http://localhost:8080/api/v1/auth/registro con Content-Type:
application/json y este cuerpo de ejemplo:

```json
{"nombre":"Ana","email":"ana@example.test","contrasena":"UnaClaveNueva123"}
```

Después envía POST /api/v1/auth/login con email y contrasena. Copia el campo token
a Authorization > Bearer Token. Caduca exactamente a los 60 minutos. Contiene el
identificador de usuario y el rol, sin contraseña. El filtro BearerTokenAuthenticationFilter
de Spring Security valida la firma HS256 y la caducidad. UsuariosSeguridad consulta
además que el usuario siga activo y conserve el rol del token.

Un ABONADO puede consultar únicamente los tickets vinculados a su usuario mediante
Ticket.abonado.usuario. Solicitar el detalle de un ticket ajeno devuelve 403. OPERADOR y ADMIN pueden
usar las rutas autorizadas en el apartado 8.6. Se aplican también tres @PreAuthorize
para las altas de plaza, tarifa y abonado. Sin autenticación válida se devuelve 401;
sin permisos, 403. Ambos utilizan el ProblemDetail del controlador global.

La inspección de PostgreSQL confirmó que usuarios ya contiene email, rol y activo,
y una restricción CHECK para ADMIN, OPERADOR y ABONADO. No se necesita migración
para añadir roles y no se modificó la base real. Se copió únicamente el esquema
a un PostgreSQL aislado para las pruebas.

Las 10 contraseñas existentes no tienen formato BCrypt. Estas cuentas no podrán
iniciar sesión hasta sustituir su contraseña por un hash BCrypt. Conserva sus IDs,
relaciones y roles. Haz una copia de seguridad protegida y prepara un procedimiento
administrativo de restablecimiento con verificación de identidad: introducir la nueva
contraseña sin eco, generar el hash con BCryptPasswordEncoder y actualizar únicamente
contrasena mediante parámetros y transacción. No exportes ni registres contraseñas.
No se ha implementado un endpoint de restablecimiento ni se han alterado esas cuentas.
El alta de personal debe hacerse por administración controlada con hash BCrypt,
nunca mediante el registro público.

Validación: ejecutar ./mvnw clean verify contra una instancia PostgreSQL aislada
con el esquema parkingapp y las variables anteriores. No usar la base real para tests.
RepositoriosTests se conserva sin modificaciones. Las pruebas nuevas usan MockMvc
con la cadena de filtros activa y JWT reales, además de comprobaciones de negocio.
Las integraciones X-API-KEY permanecen fuera de alcance.


## Autorización de tickets personales

El listado añade la condición abonado.usuario.idUsuario a la Specification antes de
consultar PostgreSQL y paginar. Los filtros del cliente se combinan con AND y nunca
sustituyen esa condición. Sin abono asociado devuelve una página vacía. La vigencia
no interviene en la propiedad. Un ticket sin relación con un abonado no se atribuye
por coincidencia de matrícula; las reglas económicas permanecen intactas.

PermisosTickets obtiene la identidad del contexto autenticado. Para el detalle,
@PreAuthorize comprueba en el repositorio que el ticket pertenece a ese usuario antes
de cargarlo. Los tickets ajenos o inexistentes devuelven 403 para ABONADO, sin revelar
datos. ADMIN y OPERADOR conservan acceso general y 404 para un ID inexistente.

Las anotaciones de autorización están en los servicios, incluidas las sobrecargas
públicas de las operaciones protegidas. Las tres anotaciones de alta se trasladaron
desde los controladores a PlazaService, TarifaService y AbonadoService.

Para usar las cuentas antiguas ADMIN y OPERADOR en Postman, un administrador debe
verificar la identidad y seleccionar cada cuenta por su ID y rol existentes. Con
copia de seguridad y en una operación controlada, introducir una nueva contraseña
sin eco, generar un hash mediante BCryptPasswordEncoder y actualizar contrasena
con una sentencia parametrizada limitada a ese ID y rol. Comprobar exactamente una
fila afectada antes de confirmar la transacción. No cambiar IDs, roles ni relaciones.
No poner contraseñas en SQL, argumentos del proceso, historial, logs ni repositorio.
Después iniciar sesión normalmente por email y contraseña para obtener el JWT.
Este restablecimiento no se ha ejecutado sobre las cuentas reales.

## Pruebas con PostgreSQL aislado

Ejecuta la suite completa desde la raíz del repositorio:

```bash
./scripts/test.sh
```

Requisitos: JDK 25, PostgreSQL con `initdb`, `pg_ctl`, `createdb` y `pg_config`,
Python 3 y OpenSSL. Ejecutar como usuario normal (PostgreSQL no admite `initdb`
como root). Si los binarios no están en la ruta indicada por `pg_config`, define
`PG_BIN`, por ejemplo `PG_BIN=/usr/lib/postgresql/16/bin ./scripts/test.sh`.

El script crea un clúster temporal vacío en `/tmp`, escucha únicamente en
`127.0.0.1` en un puerto dinámico y crea la base `parkingapp_test` con su propio
usuario. Genera un secreto JWT efímero si no se proporciona
`PARKINGAPP_JWT_SECRETO`. Al terminar, incluso si Maven falla, detiene esa
instancia y elimina exclusivamente su directorio temporal.

Las diez clases de integración usan `@PruebaIntegracion`, que activa el perfil
`test` y fija la conexión temporal mediante un inicializador. Una ejecución
directa de `./mvnw test` sin el entorno del script falla antes de abrir la conexión;
no recurre a la base principal. No basta con activar `-Dspring.profiles.active=test`:
el script también prepara la instancia independiente.

El esquema de pruebas se genera desde las entidades JPA (`create-drop`), con
sus restricciones de integridad; no copia datos de la base principal. Cada
prueba crea sus datos y los revierte. La prueba de serialización sin transacción
confirma su fixture para poder leerlo desde las peticiones y lo elimina en un
`finally`. Las matrículas literales son datos locales de cada prueba, y los IDs
se obtienen de las inserciones, sin depender de las secuencias de otra ejecución.

Se pueden pasar opciones a Maven, por ejemplo:

```bash
./scripts/test.sh -Dtest=AutorizacionTests,MatriculasControllerTests
./scripts/test.sh -Dsurefire.runOrder=random
```

## Restablecer las claves de ADMIN y OPERADOR

La herramienta local `scripts/restablecer-claves.sh` utiliza el mismo
`BCryptPasswordEncoder` de Spring Security que la aplicación. BCrypt es un hash
con sal, no un cifrado reversible. No es necesario conocer las claves anteriores.

Destinos exclusivos:

- `javier@parkcontrol.es`, rol `ADMIN`.
- `ana@parkcontrol.es`, rol `OPERADOR`.

Lee la conexión habitual de `src/main/resources/application.properties` y exige
el destino revisado: `localhost:5432/postgres`, esquema `parkingapp`. No utiliza
el perfil `test`, no inicia Spring, no ejecuta pruebas ni cambia endpoints.

### Desde IntelliJ

Abre **Terminal**, situado en la raíz del proyecto (no la consola **Run**):

```bash
./scripts/restablecer-claves.sh --check
./scripts/restablecer-claves.sh
```

El primer comando solo comprueba usuarios, roles, estado y formato del hash, sin
mostrarlo. El segundo solicita cada nueva contraseña dos veces con entrada
oculta. Usa al menos 8 caracteres y como máximo 72 bytes UTF-8 (algunos caracteres
ocupan varios bytes). No escribas las claves como argumentos del comando ni las
pegues en archivos, configuraciones de ejecución o chats.

La herramienta bloquea únicamente las filas de estos usuarios, comprueba sus
roles y actualiza exclusivamente `contrasena`. Confirma los dos cambios juntos;
si falla una validación o actualización, revierte la transacción. No activa
usuarios inactivos, cambia roles ni borra datos. Los hashes se generan en memoria;
las contraseñas en claro no se envían a PostgreSQL ni se imprimen. No ejecutar con
trazas HTTP/JVM adicionales que registren cuerpos de peticiones.

### Comprobar desde DBeaver

Conecta a la base habitual `postgres` en `localhost:5432`. Ejecuta esta consulta,
antes y después del restablecimiento; no muestra contraseñas ni hashes:

```sql
SELECT email, rol, activo,
       contrasena ~ '^\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}$' AS formato_bcrypt
FROM parkingapp.usuarios
WHERE email IN ('javier@parkcontrol.es', 'ana@parkcontrol.es')
ORDER BY email;
```

Para introducir las contraseñas, utiliza el script en la Terminal de IntelliJ o
en una terminal del sistema. No pegues claves en el editor SQL de DBeaver: puede
conservar el historial. Este procedimiento no necesita `pgcrypto` ni cambios en
la configuración de PostgreSQL.

### Comprobar el inicio de sesión real

Arranca ParkingApp normalmente desde IntelliJ con su base habitual y su secreto
JWT, en el puerto 8080. Después, desde Terminal:

```bash
./scripts/restablecer-claves.sh --verify-login
```

Introduce de nuevo las claves (entrada oculta). La herramienta llama al endpoint
existente `POST http://localhost:8080/api/v1/auth/login` para cada usuario. Debes
ver `login HTTP 200` para ambos. No muestra los JWT ni guarda las respuestas.
Un `401` indica que el inicio de sesión ha sido rechazado; si hay un error de
conexión, comprueba que la aplicación esté arrancada en ese puerto. Puedes
repetir la consulta de DBeaver para verificar que los roles siguen siendo ADMIN
y OPERADOR.
