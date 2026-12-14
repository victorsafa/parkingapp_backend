# Pruebas de ParkingApp y pendientes de ParkControl

La colección reproduce los contratos del código actual: 16 rutas de negocio y 2 de autenticación, con 92 peticiones positivas, negativas y opcionales. Que una ruta exista no significa que satisfaga todos los requisitos del profesor. Las diferencias se detallan abajo y no se presentan como funcionalidades terminadas.

Referencia: `Proyecto_Backend_SafaReyes (2).pdf`, facilitado en `/home/daw/Escritorio`, secciones 3, 8 y 9, especialmente páginas 23–29. El texto extraído coincide con el ejemplar encontrado en Descargas. No se ha copiado el PDF al repositorio.

## Importación y ejecución

1. Importar `ParkControl.postman_collection.json` y, opcionalmente, `ParkControl.local.postman_environment.json` en Postman.
2. Configurar `baseUrl`, `email_admin`, `password_admin`, `email_operador` y `password_operador`. No se incluyen credenciales reales. El registro público solo crea ABONADO; ADMIN y OPERADOR deben existir en la BD con contraseña BCrypt y `activo=true`.
3. Arrancar la aplicación con PostgreSQL y `PARKINGAPP_JWT_SECRETO` (Base64 de al menos 32 bytes). El esquema debe existir: `ddl-auto=validate` no crea tablas. El puerto configurado actualmente es **8080**, mientras el PDF asigna **8084** a ParkControl.
4. Utilizar una BD de pruebas con al menos una tarifa vigente. La colección crea una plaza NORMAL en -1, dos usuarios y un abono. La tarifa adicional tiene fecha futura 2099-01-01 para no sustituir la vigente. Esa fecha y el fin de abono deberán ajustarse si se usa después de 2099.
5. Ejecutar las carpetas 01–05 en orden, una iteración y sin otras operaciones concurrentes. La carpeta 01 genera emails, matrículas y número de plaza, guarda los JWT y reinicia los identificadores principales. Las colisiones aleatorias son muy poco probables, pero un 409 inesperado requiere revisar datos antes de repetir.
6. Las carpetas 06–07 se omiten mediante `pm.execution.skipRequest()` salvo activación explícita de sus variables. Usar una versión de Postman compatible con esta función. Un caso omitido no equivale a una prueba superada.

Los identificadores y tokens se guardan en variables de colección. No crear variables de entorno homónimas para `token_*`, `id_*`, `matricula*`, `hoy`, `desde`, `hasta` o los emails generados: prevalecerían sobre los valores capturados. Los JWT duran 60 minutos; si caducan durante una ejecución larga, repetir los logins. No exportar tokens o contraseñas completados a Git.

Las peticiones individuales requieren haber ejecutado sus dependencias. La suite crea datos persistentes; no hay rutas DELETE que permitan limpiarlos. Restaurar la BD de pruebas o limpiar mediante el procedimiento habitual del proyecto. No ejecutar la suite completa contra una BD de producción. No se modifica automáticamente el esquema ni se promueven roles.

Las fechas de entrada y salida son `LocalDateTime`: usar `YYYY-MM-DDTHH:mm:ss`, sin sufijo UTC. Las fechas de tarifa y abono son `YYYY-MM-DD`. El script obtiene la fecha del día en Europe/Madrid; configurar también la JVM en esa zona. Evitar ejecutar el flujo cruzando medianoche. `page` empieza en 0 y `size` admite 1–100.

## Cobertura de endpoints

Todas las rutas tienen prefijo `/api/v1`. P = público, A = ADMIN, O = OPERADOR, B = ABONADO.

| PDF | Método y ruta | Acceso | Cuerpo o parámetros reales |
| --- | --- | --- | --- |
| 1 | GET /plazas | A, O | planta, tipo, estado, page, size |
| 2 | GET /plazas/disponibilidad | P | planta, tipo; devuelve lista de PlazaDTO |
| 3 | POST /plazas | A | numero, planta, tipo, estado; tipo y estado opcionales |
| 4 | PATCH /plazas/{id}/estado | A, O | estado |
| 5 | GET /tarifas/vigente | P | fecha opcional |
| 6 | POST /tarifas | A | precioPorMinuto, minCortesia, topeMaximo, fechaAplica |
| 7 | POST /tickets/entrada | A, O | matricula, tipo; ambos obligatorios actualmente |
| 8 | GET /tickets/{matricula}/importe | A, O | matrícula en ruta; devuelve idTicket, matricula, importe |
| 9 | POST /tickets/{id}/descuentos | A, O | idPromocion |
| 10 | POST /tickets/pagar | A, O | matricula; codigoCine todavía no existe en el DTO |
| 11 | GET /tickets | A, O, B | estado, matricula, desde, hasta, planta, page, size; B solo propios |
| 12 | GET /tickets/{id} | A, O, B propietario | TicketDTO con plaza, tarifa, idAbonado y promociones |
| 13 | GET /promociones | A, O | Sin cuerpo; solo activas |
| 14 | POST /abonados | A | nombre, email, matricula, fechaIni, fechaFin, idUsuario opcional |
| 15 | GET /informes/recaudacion | A | desde y hasta obligatorios; lista con fecha, total |
| 16 | GET /informes/ocupacion | A | Lista con planta, ocupadas, estanciaMedia |
| Común | POST /auth/registro | P | nombre, email, contrasena; devuelve idUsuario, nombre, email, rol |
| Común | POST /auth/login | P | email, contrasena; devuelve token |

Enums reales: tipo de plaza `NORMAL`, `MOVILIDAD_REDUCIDA`, `ELECTRICA`; estado de plaza `LIBRE`, `OCUPADA`, `BLOQUEADA`; estado de ticket `ACTIVO`, `PAGADO`; tipo de promoción `GIMNASIO`, `CINE`, `MANUAL`.

Los tests exigen el código HTTP concreto y el formato de error real (`status`, `title`, `detail`, `instance`, `timestamp`). No exigen `type`, porque la API local lo omite. El pago repetido por matrícula devuelve **404** al no encontrar ticket ACTIVO; el 409 del método interno por identificador no corresponde a esta ruta HTTP.

## Reglas de negocio y alcance de las pruebas

| Regla | Prueba incluida y límite |
| --- | --- |
| RN-01 | Matrícula inválida 400, entrada duplicada 409. La prueba secuencial no demuestra exclusión de duplicados bajo concurrencia. |
| RN-02 | Compara la plaza asignada con la primera disponible ordenada; sin plazas 422 opcional. Omitir tipo devuelve 400: diferencia documentada respecto al NORMAL por defecto del PDF. |
| RN-03 | La ocupación usa UPDATE condicional. La prueba de concurrencia requiere ejecución paralela controlada; ver abajo. |
| RN-04 | El ticket devuelve tarifa y conserva su identificador al pagar. La sustitución efectiva de tarifa vigente durante la estancia necesita fixture adicional. |
| RN-05 | Comprueba minutos redondeados, cálculo usando tarifa de respuesta, descuento, topes y no negatividad al pagar. Las estancias cortas no ejercitan por sí solas los límites de 24 h. |
| RN-06 | Carpeta opcional: 60 + 120 = 180, duplicado 409, exceso 422, inactiva 422 y ticket pagado 422. Modelo N:M pendiente. |
| RN-07 | Compara detalle antes/después de consultar importe y verifica PAGADO, horaSalida y plaza LIBRE al pagar. La atomicidad se apoya en @Transactional; no se demuestra con una única petición exitosa. |
| RN-08 | Abono vigente vinculado a usuario: importe cero, pago registrado, propiedad y plaza liberada. Para distinguir exención de cortesía, preparar estancia superior a cortesía. |
| RN-09 | Ocupada no bloqueable 409; bloqueada excluida de disponibilidad y desbloqueo correcto. |
| RN-10 | Contrato del informe y consulta SQL restringida a PAGADO. Para acreditar el total exacto se necesita la matriz de datos controlados de abajo. |

## Datos y escenarios adicionales

### Promociones

No hay endpoint para crearlas. Preparar en la BD de pruebas cuatro filas de `promociones`, todas con `id_ticket` NULL: activa de 60 minutos (`id_promocion`), activa de 120 (`id_promocion_120`), activa de 1 (`id_promocion_exceso`) e inactiva con minutos no negativos (`id_promocion_inactiva`). Configurar los IDs y `ejecutar_promociones=true`. La suite no selecciona automáticamente una promoción del catálogo, porque el DTO no indica si ya pertenece a otro ticket.

El código acepta cualquier tipo activo por esta ruta; los 60/120 minutos de estas pruebas son datos preparados, **no** una llamada a FitZone o CineTown. Restaurar las filas antes de repetir: actualmente una promoción queda vinculada globalmente a un único ticket.

### Límites de importe

Preparar tickets ACTIVO sin abono, con plaza OCUPADA y una tarifa de ejemplo controlada: 0,05 €/minuto, 5 minutos de cortesía, tope 25 €. No es un requisito de precio del PDF; son datos de prueba. Ajustar `hora_entrada` directamente en la BD de pruebas, ya que el API no permite enviarla. No modificar tickets de usuarios reales.

| Minutos facturables de estancia preparados | Promoción | Resultado esperado |
| --- | --- | --- |
| 4 min 30 s, redondeados a 5 | 0 | 0,00 € |
| 5 min 30 s, redondeados a 6 | 0 | 0,30 € |
| 30 min | 60 | 0,00 € |
| 600 min | 0 | 25,00 € |
| 1440 min | 0 | 25,00 € |
| 1441 min | 0 | 25,05 € |
| 2880 min | 0 | 50,00 € |
| Más de 5 min con abono vigente | 0 | 0,00 € |

Para evitar cruzar un límite mientras se lanza la petición, preparar duraciones con margen dentro del minuto redondeado deseado, por ejemplo 1439 min 30 s para obtener 1440. Configurar `matricula_temporal`, `importe_temporal_esperado` y `ejecutar_temporal=true`. Esta consulta usa tiempo real: no es una prueba determinista con reloj simulado. Los tests de servicio son más adecuados para los límites exactos y el redondeo monetario de medio céntimo.

Comprobar además abono aún no iniciado, caducado y vigente en ambos extremos inclusivos, siempre con estancia superior a la cortesía. Para RN-04, crear una nueva tarifa vigente después de abrir el ticket y comprobar que el ticket antiguo conserva tarifa e importe según su tarifa original, mientras una nueva entrada recibe la nueva. Usar fechas distintas: no hay desempate explícito para dos tarifas con la misma fecha.

### Concurrencia, ausencia de plazas e informes

- RN-03: preparar dos plazas libres del mismo tipo y enviar dos entradas de matrículas distintas simultáneamente desde dos clientes. Nunca deben compartir plaza. El código no reintenta la siguiente plaza tras perder el UPDATE: puede responder 409 aunque quede otra disponible. Repetir con una sola plaza y comprobar que no se crean dos tickets para ella. El Runner secuencial no acredita esta propiedad.
- RN-01 concurrente: enviar dos entradas simultáneas de la misma matrícula y comprobar que hay como máximo un ACTIVO. La comprobación previa `exists` no sustituye una restricción única parcial en PostgreSQL; no hay DDL versionado que permita verificarla.
- Sin plazas: preparar cero LIBRE del tipo configurado en `tipo_sin_plazas`; `matricula_sin_plazas` debe carecer de ACTIVO. Activar `ejecutar_sin_plazas=true`. No bloquear automáticamente todas las plazas de una BD compartida.
- RN-10: en un intervalo aislado preparar dos PAGADO con importes 10 y 5 y un ACTIVO. El informe debe devolver 15 para ese día, independientemente del importe que tenga el ACTIVO. Fuera del intervalo, preparar otro PAGADO y comprobar su exclusión. La consulta usa `hora_salida`, no `hora_entrada`, y límites inclusivos.
- Ocupación: preparar dos ACTIVO en -1 y ninguno en -2, con plazas existentes en ambas plantas. Esperar ocupadas 2 y 0, y media coherente con las duraciones de los ACTIVO. No exigir una media fija mientras avanza el reloj.
- JWT: para caducidad usar un token auténtico emitido hace más de 60 minutos en `token_caducado` y activar `ejecutar_caducado=true`. Para cuenta desactivada o rol cambiado, modificar el usuario de pruebas después de emitir el JWT y esperar 401: `UsuariosSeguridad` consulta la cuenta y compara el rol en cada autenticación.

## Pendientes respecto al PDF

### Negocio e integraciones

1. **RN-02:** `CrearEntradaDTO.tipo` tiene `@NotNull`; falta el valor NORMAL por defecto.
2. **Q4 y concurrencia:** `TicketService.crearEntrada` selecciona una plaza una vez; si el UPDATE condicional afecta cero filas, `PlazaService` devuelve conflicto sin probar la siguiente, como pide la sección 8.7. El UPDATE sí evita ocupar dos veces la misma plaza.
3. **Modelo de descuentos:** falta la entidad `Descuento` y la relación N:M exigida en 8.5, con minutos aplicados y momento. `Promocion.ticket` es ManyToOne y restringe una promoción a un solo ticket globalmente. No conserva una instantánea por aplicación ni su fecha; RN-06 queda parcialmente cubierta.
4. **FitZone:** falta `POST /api/v1/integracion/bonificaciones`, filtro `X-API-KEY` y su configuración. Contrato C: petición `{matricula, origen: "FITZONE", referencia}`; respuesta `{matricula, ticketId, promocion: "GIMNASIO", minutosAplicados: 60, importeActual}`. Errores exigidos: 400, 401, 404 sin ACTIVO, 409 ya aplicada y 422 al superar 180 minutos. No es una ruta operativa de esta colección.
5. **CineTown:** falta `codigoCine` opcional en `PagarTicketDTO`, cliente RestClient y canje `POST /api/v1/integracion/compras/{codigo}/canje-parking` del servicio remoto, enviando solo `{matricula}` y API key. Aplicar CINE de 120 minutos únicamente si el canje es válido. Probar éxito, 401/404/409/422 remotos, 5xx, conexión rechazada y retraso de 5 s. Con fallo, el pago debe continuar sin descuento de cine.
6. **Reglas comunes de integración:** tiempos de conexión y lectura de 3 s, variables `SAFAREYES_<SERVICIO>_URL` y `SAFAREYES_<SERVICIO>_API_KEY`, bloque de respuesta `integracion` con servicio, estado y detalle; estados OK, NO_APLICA, RECHAZADO, NO_DISPONIBLE. Falta documentación `docs/integracion.md` con prueba conjunta y compañero apagado. No se han inventado DTOs locales para funciones ausentes.

### Consultas y requisitos técnicos

| Formato | Evidencia actual | Pendiente o alcance |
| --- | --- | --- |
| Q1 | Métodos derivados de tickets, plazas, tarifas, abonados y usuarios | Documentar consultas efectivamente usadas; no contar métodos sin llamadas. |
| Q2 | JPQL con parámetros y bloqueos; findTicketsEntreFechas, findTicketsPorPlantaYEstado y obtenerRecaudacionPorEstado | Los tres últimos no se llaman desde servicios. JOIN y agregado con GROUP BY deben utilizarse, no solo declararse. |
| Q3 | Recaudación con DATE_TRUNC y ocupación con EXTRACT/COALESCE | Las dos se exponen desde InformeService. Verificar valores con fixtures. |
| Q4 | UPDATE condicional con clearAutomatically y transacción | Falta reintento de la siguiente plaza al competir. |
| Q5 | RecaudacionDiariaView, OcupacionActualView y SELECT new RecaudacionPorEstadoDto | La proyección por record existe pero no se usa desde un servicio. Disponibilidad devuelve PlazaDTO; la proyección por planta de 8.7 es una sugerencia, no un contrato implementado. |
| Q6 | PageRequest y Page en plazas y tickets | No hay parámetro sort: tickets fija horaEntrada DESC e idTicket DESC; plazas no fija orden. La sección 3.3 exige page, size y sort. |
| Q7 | JpaSpecificationExecutor y filtros combinables de tickets | Presente; filtros y propiedad incluidos en la colección. |
| Q8 | EntityGraph para detalle de ticket con promociones | Presente. Postman no cuenta SQL ni acredita ausencia de N+1. |

Otros desajustes observados: `pom.xml` usa Java 25 y Spring Boot 4.1.1 frente a Java 21 y Boot 3.x del PDF; no aparece dependencia springdoc; los POST 201 no construyen cabecera Location; la contraseña de BD está en `application.properties`; no hay Compose, DDL, data.sql ni README general versionados en este checkout. El número y uso de consultas, índices, restricciones y datos mínimos deben completarse y documentarse. No se conoce el DDL de la BD local, por lo que no se afirma que carezca de restricciones.

`PlazaService.cambiarEstado` admite estados más amplios que bloquear/desbloquear: fuera del caso OCUPADA → BLOQUEADA no limita las transiciones. Revisar si se debe impedir la liberación manual de una plaza con ticket activo. Es un riesgo de consistencia deducido del código, no una nueva regla numerada del PDF.

## Verificación de la entrega

El JSON y los scripts se validan por separado de la ejecución del backend. La ejecución integral requiere completar las credenciales de personal y preparar los fixtures opcionales. No se considera superada por haber generado una colección válida. Las comprobaciones locales sin escritura y su resultado se recogen en `validacion.json`.
