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
