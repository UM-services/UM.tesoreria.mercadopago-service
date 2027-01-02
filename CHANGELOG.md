# Changelog

Todos los cambios notables en este proyecto serán documentados en este archivo.

## [0.15.0] - 2027-01-01

### Added
- feat(security): Autenticación JWT en `configuration/security`: `JwtAuthenticationFilter` valida el bearer con `NimbusJwtDecoder` contra el JWKS de core (`app.security.jwk-set-uri`, emisor `app.security.issuer`, audiencias `app.security.audiences`) y responde `401` JSON ante token faltante o inválido; `SecurityConfiguration` registra el filtro en orden `10`, habilita el interceptor de permisos y sólo deja públicos `/actuator/health`, `/actuator/health/**`, `/error` y `/api/tesoreria/mercadopago/payment/listener`. Se puede desactivar con `app.security.enabled=false` (fuente: `JwtAuthenticationFilter.java`, `SecurityConfiguration.java`, `src/test/resources/application.yml`).
- feat(security): Autorización por permisos con `@RequierePermiso` + `PermisoInterceptor` + `PermisoEvaluator`: consulta `GET /permisoEfectivo/usuario/{userId}` en core con el token del usuario y cachea el resultado 60 s; los tokens con `ROLE_SERVICE` se aceptan por defecto (`permitirServicio=true`). Los controladores exigen `pagos.mercadopago.consultar` (`CheckingController`) o `pagos.mercadopago.administrar` (`ChequeraController`, `PreferenceCuotaController`, `PreferenceVacanteController`, `RenovacionController` y `GET /payment/update/{dataId}`) (fuente: `PermisoInterceptor.java`, `PermisoEvaluator.java`, controladores).
- feat(security): `FeignAuthorizationConfig` propaga el header `Authorization` del request actual a las llamadas Feign; sin contexto HTTP (jobs/schedulers/Kafka) obtiene un JWT de servicio con `ServiceTokenClient` (`POST /auth/service-token`, client credentials `APP_SERVICE_CLIENT_ID`/`APP_SERVICE_CLIENT_SECRET`, cacheado por audiencia y limitado a servicios internos conocidos) (fuente: `FeignAuthorizationConfig.java`, `ServiceTokenClient.java`).
- feat(audit): `AuditSender` agrega el header `X-Audit-Service: tesoreria-mercadopago` a los lotes enviados a `tesoreria-auditoria` (fuente: `AuditSender.java`).
- feat(deps): Nueva dependencia `org.springframework.security:spring-security-oauth2-jose` (fuente: `pom.xml`).

### Changed
- refactor(security): Se elimina `SwaggerSecurityConfig` (Basic Auth de Swagger) y se reemplaza por `PermissiveSecurityConfig` (sin usuarios en memoria, CSRF/Basic/form/logout deshabilitados, `permitAll`; la autenticación real la resuelven JWT/servicio) (fuente: `SwaggerSecurityConfig.java`, `PermissiveSecurityConfig.java`).
- chore(config): `bootstrap.yml` quita credenciales y defaults inseguros: `app.access-token`, `app.notification-url` y `app.secret-key` quedan vacíos por defecto y se cablean a `APP_ACCESS_TOKEN`, `APP_NOTIFICATION_URL` y `APP_SECRET_KEY`; `app.logging` pasa de `DEBUG` fijo a `${APP_LOGGING:info}`; Swagger/OpenAPI queda deshabilitado por defecto (`APP_SWAGGER_ENABLED=false`); actuator expone sólo `health,info`, con probes habilitados y `show-details: never` (fuente: `src/main/resources/bootstrap.yml`).

### Documentation
- docs(readme): Actualizada la versión a `0.15.0`, badges y secciones de configuración/seguridad, Swagger, actuator, auditoría y diagramas (fuente: `README.md`, `pom.xml`).
- docs(audit): `docs/auditoria-mercadopago.md` y `docs/diagrams/flujo-auditoria.mmd` documentan el header `X-Audit-Service`; `docs/diagrams/despliegue.mmd` muestra las llamadas de autenticación contra core (JWKS y service token) y el header de auditoría (fuente: `docs/**`).

### Notes
- Con `app.security.enabled=true` (default) los endpoints de negocio requieren JWT válido y permiso en core; sin las variables de cliente de servicio, las llamadas Feign sin usuario (schedulers/Kafka) no obtienen token. El listener de pagos sigue público porque Mercado Pago no envía JWT (fuente: `SecurityConfiguration.java`, `ServiceTokenClient.java`, `FeignAuthorizationConfig.java`).

## [0.14.1] - 2026-12-28

### Changed
- build(docker): `Dockerfile` pasa a ser una imagen runtime-only sobre `eclipse-temurin:25-jre-alpine`; ya no compila con Maven dentro de Docker y copia el JAR preconstruido desde `target/um.tesoreria.mercadopago-service.jar` con `--chown=appuser:appgroup`. Se agrega `curl` con `--no-cache` y se crean `appgroup`/`appuser` en una sola capa. En local requiere ejecutar `mvn -DskipTests package` antes de `docker build` (fuente: `Dockerfile`, `.dockerignore`).
- build(docker): Nuevo `.dockerignore` que excluye `.git`, `.github`, `.idea`, `docs`, `graphify-out`, `src`, `pom.xml`, `sql`, archivos Markdown/logs y entornos, dejando pasar únicamente `target/um.tesoreria.mercadopago-service.jar` del directorio `target` (fuente: `.dockerignore`).
- ci(maven): Nueva propiedad `surefire.forkCount` con valor por defecto `1` en local y configuración de `maven-surefire-plugin` con `forkCount=${surefire.forkCount}` y `reuseForks=true`; los workflows `maven.yml`, `deploy-develop.yml` y `deploy-staging.yml` ejecutan Maven con `-Dsurefire.forkCount=2` para paralelizar las suites en CI (fuente: `pom.xml`, `.github/workflows/**`).
- ci(build): Los jobs de verificación de `maven.yml`, `deploy-develop.yml` y `deploy-staging.yml` suben el JAR `tesoreria-mercadopago-jar` como artefacto (`actions/upload-artifact@v7`, retención de 1 día) y los jobs `build-image` lo descargan (`actions/download-artifact@v8`) en `target/` antes de construir la imagen; `build-image` de `maven.yml` ahora depende de `build-and-analyze` (fuente: `.github/workflows/maven.yml`, `.github/workflows/deploy-develop.yml`, `.github/workflows/deploy-staging.yml`).
- ci(docs): `actions/upload-pages-artifact` se actualiza de `v4` a `v5` en `generate-docs.yml` (fuente: `.github/workflows/generate-docs.yml`).

### Documentation
- docs(readme): Actualizada la versión del proyecto a `0.14.1` en badge y sección de versión, y el badge de Docker pasa de `multi--stage` a `runtime--only` para reflejar el `Dockerfile` actual (fuente: `README.md`, `pom.xml`, `Dockerfile`).

### Notes
- No se modifican endpoints, DTOs, configuración de la aplicación ni contrato de eventos; el cambio es de empaquetado, CI y ejecución de tests (fuente: `git diff HEAD`).

## [0.14.0] - 2026-12-14

### Changed
- chore(deps): Spring Boot `4.1.2` → `4.2.0` (`spring-boot-starter-parent`), Spring Cloud `2025.1.4` → `2026.0.0` (`spring-cloud.version`), `springdoc-openapi-starter-webmvc-ui` `3.1.1` → `3.3.0` y `jacoco-maven-plugin` `0.8.15` → `0.8.16` (fuente: `pom.xml`, `git diff HEAD`).
- chore(deps): Se eliminan de `dependencyManagement` los pins explícitos de `commons-fileupload` `1.6.0`, `commons-lang3` `3.21.0`, `gson` `2.14.0`, `snappy` `0.5`, `commons-lang` `2.6` y `plexus-utils` `4.1.0`; se mantiene `commons-beanutils` `1.11.0` (fuente: `pom.xml`, `git diff HEAD`).
- refactor(json): `PagoMapper` y `Jsonifier` migran de Jackson 2 a Jackson 3 (`tools.jackson.*`), usando `JsonMapper`, `ObjectMapper`, `ObjectWriter`, `DeserializationFeature` y `JacksonException`; se deshabilita `DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES` para conservar el comportamiento ante nulos en primitivos (fuente: `PagoMapper.java`, `Jsonifier.java`, `git diff HEAD`).
- test(contract): `FeignClientsContractTest`, `KafkaContractTest` y `WireFormatContractTest` se adaptan a Jackson 3 (`propertyNames()`, `asString()`, `JsonMapper.builder()`) y deshabilitan `FAIL_ON_NULL_FOR_PRIMITIVES` (fuente: `src/test/java/um/tesoreria/mercadopago/contract/**`, `git diff HEAD`).

### Documentation
- docs(readme): Actualizadas la versión del proyecto y las referencias de Spring Boot, Spring Cloud y Springdoc OpenAPI en requisitos, badges y tecnologías (fuente: `README.md`, `pom.xml`).
- docs(diagramas): `despliegue.mmd` actualiza la etiqueta del servicio a Spring Boot 4.2 (fuente: `docs/diagrams/despliegue.mmd`, `pom.xml`).

### Notes
- La actualización es interna: no se modifican endpoints, DTOs ni el contrato del evento `payment-processed`; los tests de contrato se ajustan por la migración de Jackson (fuente: `git diff HEAD`, `src/test/java/um/tesoreria/mercadopago/contract/**`).

## [0.13.2] - 2026-11-28

### Fixed
- fix(persistencia): Los flujos de cuota (`ChequearCuotaUseCaseImpl`), chequera individual (`CrearContextosChequeraUseCaseImpl`), chequera bulk (`CrearContextosChequeraBulkUseCaseImpl`) y vacante (`CrearPreferenciaVacanteUseCaseImpl`) persisten el contexto con `ContextoService.actualizarPreferencia` (`PATCH /updateContext/{id}/preferencia`) en lugar de `actualizar`/`actualizarTodos` (`PUT /updateContext`, `PUT /updateContexts`). El patch sólo envía los campos de la preferencia (`fechaVencimiento`, `importe`, `initPoint`, `preferenceId`, `preference`, `changed`, `lastVencimientoUpdated`), por lo que una escritura de estos flujos ya no puede pisar datos de pago del contexto (fuente: `ChequearCuotaUseCaseImpl.java`, `CrearContextosChequeraUseCaseImpl.java`, `CrearContextosChequeraBulkUseCaseImpl.java`, `CrearPreferenciaVacanteUseCaseImpl.java`, `ContextoClientAdapter.java`, `git diff HEAD`).
- fix(preferenciaCuota): `PreferenciaCuotaService.crearYGuardar` sólo persiste cuando la preferencia se creó (no había `preferenceId` previo o cambió) o cuando la actualización en Mercado Pago terminó con `changed=0`; antes del patch deja `changed=0` y `lastVencimientoUpdated` en UTC. Si la actualización falla y el contexto vuelve con `changed=1`, no se persiste, de modo que el contexto queda pendiente para el próximo barrido (fuente: `PreferenciaCuotaService.java`, `PreferenciaCuotaServiceTest.java`, `git diff HEAD`).
- test(persistencia): Nuevo `PreferenciaCuotaServiceTest.crearYGuardarNoPersisteSiLaActualizacionFallo`; `ChequearCuotaUseCaseImplTest`, `ChequeraUseCasesTest`, `PreferenciaCuotaServiceTest` y `CrearPreferenciaVacanteUseCaseImplTest` verifican `actualizarPreferencia` en lugar de `actualizar`/`actualizarTodos` (fuente: `src/test/java/um/tesoreria/mercadopago/**`, `git diff HEAD`).

### Changed
- refactor(chequera): El flujo bulk deja de usar `actualizarTodos` (un `PUT /updateContexts`) y pasa a un `actualizarPreferencia` por contexto, cada uno con su propio `try/catch` para que el fallo de un contexto no aborte el resto (fuente: `CrearContextosChequeraBulkUseCaseImpl.java`, `ChequeraUseCasesTest.java`).
- docs: `docs/persistencia-contexto-mercadopago.md` y los diagramas `flujo-creacion-preferencia.mmd`, `flujo-creacion-vacante.mmd` y `flujo-creacion-chequera-bulk.mmd` se actualizan a la persistencia vía `PATCH /updateContext/{id}/preferencia` (fuente: `docs/**`, `.github/workflows/generate-docs.yml`).

### Notes
- El flujo bulk pasa de 1 `PUT /updateContexts` a N `PATCH /updateContext/{id}/preferencia` (uno por contexto). Se prioriza no sobrescribir datos de pago; si el volumen lo exige, conviene evaluar un patch batch en `tesoreria-core-service` en lugar de volver al update completo (fuente: `CrearContextosChequeraBulkUseCaseImpl.java`, `ContextoCoreClient.java`).

## [0.13.1] - 2026-10-28

### Fixed
- fix(kafka): La dependencia `spring-kafka` se reemplaza por `spring-boot-starter-kafka`. En Spring Boot 4 la auto-configuración de Kafka vive en el módulo `spring-boot-kafka` (paquete `org.springframework.boot.kafka.autoconfigure`); sin ese módulo no hay bean `KafkaAdmin` y los `NewTopic` de `KafkaTopicsConfiguration` no se aplicaban, por lo que `tesoreria-audit-evento` no quedaba con las 3 particiones declaradas. Nuevo `KafkaAutoconfiguracionTest` verifica que `KafkaAutoConfiguration` y `KafkaProperties` estén en el classpath (fuente: `pom.xml`, `KafkaAutoconfiguracionTest.java`, `spring-boot-kafka` de Boot 4.1.2).
- fix(config): `spring.kafka.bootstrap-servers` pasa a `${SPRING_KAFKA_BOOTSTRAP_SERVERS:kafka:9092}`; la variable ya estaba documentada en el README pero no estaba cableada, así que sólo se usaba el valor fijo `kafka:9092` (fuente: `src/main/resources/bootstrap.yml`, `README.md`).
- fix(kafka): `paymentProducerFactory` deja de declarar `key.serializer` y `value.serializer` en el mapa de propiedades porque las instancias (`StringSerializer` y `JacksonJsonSerializer` con `addTypeInfo=false`) ya se pasan al constructor de `DefaultKafkaProducerFactory`; `KafkaContractTest` ahora verifica que `VALUE_SERIALIZER_CLASS_CONFIG` no esté en las props y que el serializer no agregue `__TypeId__` (fuente: `KafkaConfiguration.java`, `KafkaContractTest.java`).

### Changed
- chore(config): `spring.kafka.admin.fail-fast: true` y `spring.kafka.admin.modify-topic-configs: true` en `bootstrap.yml`. La declaración de topics falla el arranque si el broker no responde, y `modify-topic-configs` aplica las configuraciones declaradas sobre topics existentes (retención, `cleanup.policy`, `min.insync.replicas`); las particiones se incrementan sólo si el topic existente tiene menos de las declaradas y el replication factor nunca se reasigna (fuente: `bootstrap.yml`, `KafkaTopicsConfiguration.java`, `docs/auditoria-mercadopago.md`).
- test(config): `src/test/resources/bootstrap.yml` fija `spring.kafka.admin.fail-fast: false` y `MercadoPagoApplicationTests` excluye `KafkaAutoConfiguration`, para que la suite corra sin broker (fuente: `src/test/resources/bootstrap.yml`, `MercadoPagoApplicationTests.java`).

### Notes
- Con `spring.kafka.admin.fail-fast: true` el servicio requiere un broker Kafka accesible al arrancar; en local hay que levantar Kafka o desactivar esa propiedad (fuente: `bootstrap.yml`, `KafkaProperties.Admin`).

## [0.13.0] - 2026-10-28

### Added
- feat(audit): Nuevo paquete `um.tesoreria.mercadopago.audit` con `AuditRequestFilter` (`OncePerRequestFilter` en `Ordered.HIGHEST_PRECEDENCE + 10`), `AuditContext` (`ThreadLocal` con `correlationId`, actor, IP, método y endpoint), `AuditEventPublisher`, `AuditEventPayload`, `AuditProperties`, `AuditQueue` (`ArrayBlockingQueue` acotada con contador `dropped`), `AuditSender` (lotes por `RestClient`) y `PreferenceSnapshot` (fuente: `src/main/java/um/tesoreria/mercadopago/audit/**`).
- feat(audit): Eventos `CHANGE` sobre la entidad `MercadoPagoPreference`: `INSERT` al crear la preferencia, `UPDATE` con `changedFields`, `beforeData` y `afterData` sólo si el diff de `PreferenceSnapshot` no está vacío, y `ERROR` ante fallo o preferencia inexistente. Instrumentado en `CrearPreferenciaCuotaUseCaseImpl`, `ActualizarPreferenciaCuotaUseCaseImpl` y `CrearPreferenciaVacanteUseCaseImpl` (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/procesos/preferencia*/**`, `PreferenceSnapshot.java`).
- feat(audit): Eventos `REQUEST/ACCESS` sobre `MercadoPagoNotification` para **todas** las notificaciones de pago, incluidas las rechazadas: webhook v1 (`WEBHOOK_V1`), IPN legacy (`IPN_LEGACY`) y replay manual (`MANUAL`), con estado, `paymentId`, presencia de `x-signature`/`x-request-id` y mensaje. Las excepciones del replay manual se auditan como `ERROR` y se propagan (fuente: `PagoService.java`, `PagoServiceTest.java`).
- feat(audit): Eventos `REQUEST/ACCESS` de los jobs programados `checking-all-active` y `renovacion-vencimientos` con `durationMs` y `outcome` `OK`/`ERROR`; en `checking-all-active` la excepción se audita y se vuelve a lanzar (fuente: `CheckingScheduled.java`, `RenovacionScheduled.java`).
- feat(kafka): Nueva `KafkaTopicsConfiguration` que declara los topics propios: `payment-processed` (`app.kafka.topics.partitions|replicas`) y `tesoreria-audit-evento` (3 particiones por defecto, `retention.ms` 7 días, `retention.bytes` 1 GiB por partición, `cleanup.policy=delete`, `min.insync.replicas` acotado a 2 según el RF) (fuente: `KafkaTopicsConfiguration.java`, `KafkaTopicsConfigurationTest.java`, `bootstrap.yml`).
- feat(config): Nuevas propiedades `tesoreria.audit.*` (modo `OFF|LOG|SEND`, eventos de request/change/access, URL y API key del servicio, tamaño de cola y de lote, intentos, delays del sender, prefijos incluidos y topic/particiones de auditoría) y `app.kafka.topics.*`, todas con override por entorno `TESORERIA_AUDIT_*` / `APP_KAFKA_TOPIC_*` (fuente: `bootstrap.yml`, `AuditProperties.java`).
- test(audit): Nuevos `AuditQueueTest`, `AuditRequestFilterTest`, `KafkaTopicsConfigurationTest` y `PagoServiceTest`; `PreferenciaCuotaUseCasesTest` y `CrearPreferenciaVacanteUseCaseImplTest` verifican los eventos de creación, actualización y fallo (fuente: `src/test/java/um/tesoreria/mercadopago/**`).
- docs: Nueva guía `docs/auditoria-mercadopago.md` y diagrama `docs/diagrams/flujo-auditoria.mmd`, registrado en `generate-docs.yml` con el mismo escapado previo a `innerHTML` que el resto de los diagramas; `despliegue.mmd` suma el servicio `tesoreria-auditoria` como destino de los lotes (fuente: `docs/auditoria-mercadopago.md`, `docs/diagrams/flujo-auditoria.mmd`, `docs/diagrams/despliegue.mmd`, `.github/workflows/generate-docs.yml`).

### Changed
- chore(config): `src/test/resources/bootstrap.yml` fija `tesoreria.audit.mode: OFF` para que los tests no encolen ni logueen intentos de envío (fuente: `src/test/resources/bootstrap.yml`).
- chore(config): `app.kafka.topics.partitions` y `app.kafka.topics.replicas` quedan en `1` por defecto (`APP_KAFKA_TOPIC_PARTITIONS`, `APP_KAFKA_TOPIC_REPLICAS`); el factor de replicación es ambiental y no se reaplica sobre un topic existente (fuente: `bootstrap.yml`, `KafkaTopicsConfiguration.java`).

### Notes
- La auditoría no garantiza entrega: no hay outbox transaccional, los eventos viven en una cola en memoria de 5.000 por defecto y, si se llena, se descartan y se incrementa el contador `dropped` (fuente: `AuditQueue.java`, `AuditProperties.java`).
- `AuditSender` envía a `POST {url}/api/tesoreria/auditoria/evento/lote` con header `X-API-Key`; descarta el lote ante `400`, `401`, `403` o `422`, reintenta otros estados y errores de red hasta `max-attempts` (10 por defecto) y, si `url` o `api-key` están vacías, deja los eventos en la cola (fuente: `AuditSender.java`).
- Por defecto no se auditan las lecturas (`access-events: false`); sólo se capturan paths que empiezan con `/api/tesoreria/mercadopago` y se excluyen los que contienen `/actuator` o `/error` (fuente: `AuditRequestFilter.java`, `AuditProperties.java`).

## [0.12.1] - 2026-10-23

### Changed
- chore(deps): Spring Boot 4.1.1 → 4.1.2 y Spring Cloud 2025.1.3 → 2025.1.4 (`spring-cloud.version`) (fuente: `pom.xml`, `git diff HEAD`).
- build(jacoco): `jacoco-maven-plugin` 0.8.13 → 0.8.15 (fuente: `pom.xml`, `git diff HEAD`).
- fix(discovery): `spring.cloud.consul.discovery.query-passing: true` para que Feign/LoadBalancer resuelvan solo instancias con los checks en `passing`. El valor por defecto de la propiedad es `false` en `spring-cloud-consul-discovery` 5.0.4 (Spring Cloud 2025.1.4), por lo que se trata de un cambio de comportamiento en el descubrimiento (fuente: `bootstrap.yml`, metadatos de configuración de `spring-cloud-consul-discovery-5.0.4.jar`).
- chore(config): se eliminan `spring.kafka.producer.key-serializer` y `value-serializer` de `bootstrap.yml` porque `KafkaConfiguration` ya define `StringSerializer` y `JacksonJsonSerializer` en su `ProducerFactory` propio (con `setAddTypeInfo(false)`), manteniendo el tópico `payment-processed`, la clave `paymentId`, `acks=all` y `retries=3`; el auto-configurado de Spring Boot no se usa al existir `ProducerFactory`/`KafkaTemplate` propios (fuente: `src/main/resources/bootstrap.yml`, `KafkaConfiguration.java`, `KafkaContractTest.java`, `git diff HEAD`).

## [0.12.0] - 2026-10-22

### Added
- feat(pago): El evento `payment-processed` incorpora `source` (`WEBHOOK_V1` | `IPN_LEGACY` | `MANUAL`) y `dateLastUpdated` (el `date_last_updated` del pago en Mercado Pago). Nuevo enum `OrigenNotificacion` y parámetro `origen` en `RecuperarYPublicarPagoUseCase`; `PagoMapper` mapea `Payment.getDateLastUpdated()` (sdk 3.7.0) (fuente: `OrigenNotificacion.java`, `PagoProcesadoEvento.java`, `PaymentProcessedEvent.java`, `PagoProcesadoMapper.java`, `RecuperarYPublicarPagoUseCaseImpl.java`, `PagoMapper.java`).
- feat(pago): Propiedad `app.webhook.legacy-ipn-enabled` (env `APP_WEBHOOK_LEGACY_IPN_ENABLED`, default `false`). Con el fallback apagado el IPN legacy responde `200` "Notificación legacy ignorada" (ack sin reintentos de MP) y no publica; con `true` procesa y publica con `source=IPN_LEGACY`. Nuevo estado `EstadoWebhookPago.LEGACY_IGNORADA` mapeado a `200` (fuente: `ProcesarWebhookPagoUseCaseImpl.java`, `EstadoWebhookPago.java`, `PaymentController.java`, `bootstrap.yml`, `README.md`).
- feat(tests): Cobertura del origen en `RecuperarYPublicarPagoUseCaseImplTest` (incluye `MANUAL`) y del flag legacy en `ProcesarWebhookPagoUseCaseImplTest`/`PaymentControllerTest`; `KafkaContractTest`/`WireFormatContractTest` actualizados con los campos nuevos.
- feat(pago): Propiedad `app.webhook.signature-validation` (env `APP_WEBHOOK_SIGNATURE_VALIDATION`, default `true`). En `false` el listener procesa la notificación aunque la firma falte o no coincida (modo permisivo para entornos de prueba) y deja una traza informativa con `ts`, prefijo de `v1` y huella SHA-256 del secret en uso (fuente: `ProcesarWebhookPagoUseCaseImpl.java`, `bootstrap.yml`, `README.md`).
- feat(pago): `MercadoPagoClientAdapter` loguea `status` y `response` (truncado a 1000 caracteres) ante errores HTTP de Mercado Pago al recuperar pagos y preferencias (fuente: `MercadoPagoClientAdapter.java`).
- feat(renovacion): Nuevo slice `procesos/renovacion` con `RenovarVencimientosUseCase`: recorre por paginas (keyset) los contextos activos cuyo vencimiento publicado cayo en las ultimas 72 h y publica el vencimiento siguiente en Mercado Pago. Devuelve un resumen con escaneados/actualizados/creados/sinCambios/fallidos y duracion (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/procesos/renovacion/**`).
- feat(renovacion): Nuevo scheduler `RenovacionScheduled` a las **00:30** `America/Argentina/Mendoza`, configurable con `app.renovacion.*` y desactivable con `app.renovacion.enabled=false` (fuente: `RenovacionScheduled.java`, `bootstrap.yml`).
- feat(renovacion): Endpoint manual `POST /api/tesoreria/mercadopago/renovacion/run` con body `{"lookbackDias":3,"dryRun":true}` (sin query params) para validar la seleccion sin tocar Mercado Pago ni el core (fuente: `RenovacionController.java`, `SolicitudRenovacion.java`).
- feat(persistencia): Nuevo puerto `actualizarPreferencia` / `marcarChanged` que persiste solo los campos de la preferencia (`fechaVencimiento`, `importe`, `initPoint`, `preferenceId`, `preference`, `changed`, `lastVencimientoUpdated`) via `PATCH /mercadopago/updateContext/{id}/preferencia`, sin pisar datos de pago (fuente: `ContextoRepository.java`, `ContextoClientAdapter.java`).
- feat(tests): `RenovarVencimientosUseCaseImplTest` cubre dryRun, actualizacion, recreacion de preferencia inexistente, fallo con reintento, sin cambios y paginacion (fuente: `src/test/java/.../procesos/renovacion/**`).
- feat(persistencia): `ContextoMercadoPago`, `MercadoPagoContextDto` y `ContextoMercadoPagoDtoMapper` incorporan `dateLastUpdated` del pago para reenviarlo al core sin borrarlo en los `PUT` completos (fuente: `ContextoMercadoPago.java`, `MercadoPagoContextDto.java`, `ContextoMercadoPagoDtoMapper.java`).
- docs: Nuevo `docs/idempotencia-payment-processed.md` con la guia operativa cross-repo (core, umhub y este productor) para habilitar la idempotencia end-to-end, enlazado desde el README.

### Changed
- refactor(webhook): El listener de pagos ahora responde `401` ante firma faltante o inválida, `400` ante `data.id` faltante/inválido y `502` cuando no se pudo recuperar el pago, para que Mercado Pago reintente; antes respondía `200` en todos los casos. Se agrega fallback de IPN legacy (`?id=<paymentId>&topic=payment`) y las notificaciones `topic=merchant_order` se acknowledgean con `200` e ignoran (fuente: `PaymentController.java`, `ProcesarWebhookPagoUseCaseImpl.java`, `HttpContractTest.java`).
- refactor(checking): `ChequearTodasUseCaseImpl` omite los contextos sin `chequeraCuotaId`, aisla cada item con `try/catch` y loguea un resumen (antes el primer contexto de reserva de vacante abortaba la corrida completa) (fuente: `ChequearTodasUseCaseImpl.java`).
- refactor(checking): `ChequearCuotaUseCaseImpl` persiste solo si la preferencia es nueva o si el core marco `changed = 1`, igual que `PreferenciaCuotaService.crearYGuardar` (fuente: `ChequearCuotaUseCaseImpl.java`).
- refactor(checking): El barrido legado de 90 dias queda marcado `@Deprecated` (scheduler, `ChequearTodasUseCase`, `/checking/all/active`, `ContextoQueryClient`, `getActivosParaCambiar`) y deshabilitado por defecto (`app.checking.legacy-scheduler.enabled=false`); lo reemplaza `RenovacionScheduled`. Se mantiene `GET /checking/cuota/{id}` como herramienta manual (fuente: `CheckingScheduled.java`, `ChequearTodasUseCase.java`, `CheckingController.java`, `bootstrap.yml`).
- chore(config): Nuevas propiedades `app.renovacion.enabled|cron|zone|lookback-dias|page-size|max-fallidos-detalle` (fuente: `bootstrap.yml`).
- chore(config): Consul usa `/actuator/health/readiness` como health check y poda la instancia si queda critica a los 5 minutos (`health-check-critical-timeout: 5m`) (fuente: `bootstrap.yml`).
- fix(seguridad): `FirmaWebhook.validar` rechaza entradas nulas y compara el HMAC con `MessageDigest.isEqual` (tiempo constante); `ReferenciaExterna.parse` devuelve `null` ante una referencia externa vacia en lugar de fallar (fuente: `FirmaWebhook.java`, `FirmaWebhookTest.java`, `ReferenciaExterna.java`).
- refactor(preferenciaCuota): `ActualizarPreferenciaCuotaUseCase` acepta la `ChequeraCuota` ya cargada para no volver a pedirla al core (fuente: `ActualizarPreferenciaCuotaUseCase.java`, `ActualizarPreferenciaCuotaUseCaseImpl.java`, `CrearPreferenciaCuotaUseCaseImpl.java`).
- chore(deps): SDK Java de Mercado Pago 3.2.1 → 3.7.0 (aporta `Payment.getDateLastUpdated()`), springdoc-openapi 3.0.3 → 3.1.1, commons-lang3 3.20.0 → 3.21.0, plexus-utils 4.0.3 → 4.1.0 y pin explicito de gson 2.14.0 (el BOM de Spring Boot lo resolvia a 2.13.2) (fuente: `pom.xml`).

## [0.11.0] - 2026-10-20

### Added
- feat(hexagonal): Migración completa al slice único `um.tesoreria.mercadopago.hexagonal.mercadopago` con los subpaquetes `datos` (`chequeraCuota`, `contexto`, `tipoChequeraTarjeta`), `gateways` (`mercadoPago`, `mensajeria`), `procesos` (`checking`, `chequera`, `pago`, `preferenciaCuota`, `preferenciaVacante`) y `shared` (modelo, servicios, DTOs y mappers). Cada slice declara `domain/model`, `domain/ports/in`, `domain/ports/out`, `application/usecases` e `infrastructure` (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/**`, `git diff HEAD`)
- feat(datos): Nuevos puertos de salida `ContextoRepository`, `ChequeraCuotaRepository` y `TipoChequeraTarjetaRepository`, implementados por `ContextoClientAdapter`, `ChequeraCuotaClientAdapter` y `TipoChequeraTarjetaClientAdapter` sobre los clientes Feign `ContextoCoreClient`, `ContextoQueryClient`, `ChequeraCuotaClient` y `TipoChequeraMercadoPagoCreditCardClient` (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/datos/**`, `git diff HEAD`)
- feat(gateways): `MercadoPagoService` expone los casos de uso `CrearPreferenciaUseCase`, `ActualizarPreferenciaUseCase`, `RecuperarPreferenciaUseCase` y `RecuperarPagoUseCase` sobre el SDK 3.2.1, con los mappers `PreferenciaMapper`, `PagoMapper` y `SolicitudPreferenciaMapper` y la excepción `MercadoPagoException` (status + respuesta de la API) (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/gateways/mercadoPago/**`, `git diff HEAD`)
- feat(mensajeria): `MensajeriaService`, `PublicarPagoProcesadoUseCaseImpl` y `PaymentEventProducerAdapter` publican `PagoProcesadoEvento` en el tópico `payment-processed` usando `paymentId` como clave (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/gateways/mensajeria/**`, `KafkaContractTest.java`, `git diff HEAD`)
- feat(shared): Nuevo modelo de dominio `ContextoMercadoPago`, `ChequeraCuota`, `PreferenciaMercadoPago`, `PagoMercadoPago`, `ReservaVacante`, `SolicitudPreferencia`, `TipoChequeraTarjeta`, `ItemPreferencia`, `PagadorPreferencia`, `MediosPagoPreferencia`, `UrlsRetornoPreferencia` y `ContextoConCuota`, junto con `PreferenciaRequestBuilder` y `FechasMercadoPago` como servicios compartidos (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/shared/**`, `git diff HEAD`)
- feat(pago): La verificación de firma del webhook se modela en dominio con `CabecerasWebhook`, `ComponentesFirma` y `FirmaWebhook`, y la referencia externa con `ReferenciaExterna.parse(...)` (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/procesos/pago/domain/model/**`, `WireFormatContractTest.java`, `git diff HEAD`)
- test(contrato): Nuevos tests `ArquitecturaHexagonalTest`, `HttpContractTest` (9 endpoints), `FeignClientsContractTest`, `KafkaContractTest`, `PreferenceRequestContractTest`, `SchedulingContractTest` y `WireFormatContractTest`, además de tests por caso de uso en `hexagonal/**` (fuente: `src/test/java/um/tesoreria/mercadopago/**`, `git diff HEAD`)

### Changed
- refactor(paquetes): Eliminados los paquetes `client`, `controller`, `service`, `domain`, `producer`, `scheduled`, `util` y `hexagonal.preference`; `MercadoPagoApplication` conserva el escaneo base `um.tesoreria.mercadopago` (fuente: `git status`, `ArquitecturaHexagonalTest.losPaquetesLegadosYaNoExisten`)
- refactor(config): `@EnableFeignClients` ahora escanea `um.tesoreria.mercadopago.hexagonal` en lugar de `um.tesoreria.mercadopago.client` (fuente: `src/main/java/um/tesoreria/mercadopago/configuration/MercadoPagoConfiguration.java`, `git diff HEAD`)
- refactor(persistencia): `CrearPreferenciaCuotaUseCaseImpl` y `ActualizarPreferenciaCuotaUseCaseImpl` dejaron de escribir en el core; la persistencia queda a cargo de `ChequearCuotaUseCaseImpl` (un `updateContext`), `CrearContextosChequeraUseCaseImpl` (un `updateContext` por cuota) y `CrearContextosChequeraBulkUseCaseImpl` (un `updateContexts` batch), mientras que el endpoint `POST /preference/create` usa `PreferenciaCuotaService.crearYGuardar`. El detalle del diseño está en `docs/persistencia-contexto-mercadopago.md` (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/procesos/**`, `docs/persistencia-contexto-mercadopago.md`, `git diff HEAD`)
- refactor(kafka): El productor usa un `JacksonJsonSerializer` explícito con `setAddTypeInfo(false)`, por lo que el evento ya no se publica con el header `__TypeId__`; se conservan el tópico `payment-processed`, la clave `paymentId` y las propiedades `acks=all` y `retries=3` (fuente: `src/main/java/um/tesoreria/mercadopago/configuration/KafkaConfiguration.java`, `KafkaContractTest.java`, `git diff HEAD`)
- refactor(controller): Los controladores reciben y devuelven DTOs, delegan en los servicios de `procesos` y usan `PreferenciaDtoMapper`/`ContextoMercadoPagoDtoMapper`, manteniendo las mismas rutas y verbos HTTP (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/procesos/*/infrastructure/web/controller/**`, `HttpContractTest.java`, `git diff HEAD`)
- refactor(config): `app.secret-key` pasa a `${app.secret-key:}` para permitir el arranque sin la propiedad; una firma inválida se sigue registrando con `log.warn` y no aborta el webhook (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/procesos/pago/application/usecases/ProcesarWebhookPagoUseCaseImpl.java`, `git diff HEAD`)

### Fixed
- fix(preferencia): `POST /api/tesoreria/mercadopago/preference/create` ahora persiste el contexto cuando llega con `changed == 1`, guardando `changed = 0` y `lastVencimientoUpdated`; antes ese camino no escribía en el core (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/procesos/preferenciaCuota/application/service/PreferenciaCuotaService.java`, `PreferenciaCuotaServiceTest.java`, `git diff HEAD`)
- fix(persistencia): Los errores del core al persistir se registran (`Error updating context in Core...`) y ya no abortan el flujo de `checking`, chequera individual ni bulk (fuente: `ChequearCuotaUseCaseImpl.java`, `CrearContextosChequeraBulkUseCaseImpl.java`, `docs/persistencia-contexto-mercadopago.md`, `git diff HEAD`)
- fix(duplicación): Eliminada la doble escritura del contexto al crear una preferencia de cuota (de 2 PUT a 1 PUT en el flujo unitario y de N + 1 escrituras a un único batch en el flujo bulk) (fuente: `docs/persistencia-contexto-mercadopago.md`, `git diff HEAD`)

### Removed
- refactor: Eliminados `PaymentService`, el `PreferenceService` monolítico, `PaymentEventProducer`, `DateToolMP`, `ChequeraPagoDto` y el test suelto `src/test/java/SignatureTest.java` (fuente: `git status`, `git diff HEAD`)
- refactor(dto): Los modelos de vacante pasan de `ReservaVacante`/`Campanha` a los DTOs `ReservaVacanteDto`/`CampanhaDto`, y todos los DTOs se reubican en `shared.infrastructure.dto` con mappers dedicados (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/mercadopago/shared/infrastructure/**`, `git diff HEAD`)

### Documentation
- docs: Nuevo `docs/persistencia-contexto-mercadopago.md` con la política de persistencia de contextos y las escrituras por flujo, enlazado desde el README (fuente: `docs/persistencia-contexto-mercadopago.md`, `README.md`, `git diff HEAD`)
- docs(diagramas): Actualizados los diagramas de secuencia de cuota, vacante y bulk a los nuevos casos de uso; `modelo-datos-core.mmd` elimina `ChequeraPagoDto` y renombra sus entidades a `ReservaVacanteDto` y `CampanhaDto`; nuevo `arquitectura-hexagonal.mmd` registrado en `generate-docs.yml` con escapado del contenido antes de inyectarlo con `innerHTML` (fuente: `docs/diagrams/**`, `.github/workflows/generate-docs.yml`, `git diff HEAD`)

### Breaking Changes
- Cambian los paquetes de todas las clases: cualquier consumidor Java que importe `um.tesoreria.mercadopago.client`, `.controller`, `.service`, `.domain`, `.producer`, `.scheduled`, `.util` o `.hexagonal.preference` debe migrar a `um.tesoreria.mercadopago.hexagonal.mercadopago.*`.
- `PaymentProcessedEvent` se mueve a `...gateways.mensajeria.infrastructure.kafka.event` y el contrato Kafka deja de enviar el header `__TypeId__`; los consumidores deben deserializar con el tipo target en lugar de depender del header.
- Los endpoints REST no cambian de ruta, verbo ni forma de payload.

## [0.10.1] - 2026-10-20

### Added
- ci(deploy): Nuevos workflows `deploy-develop.yml` y `deploy-staging.yml` que verifican la aplicación con `mvn -B verify`, construyen y publican la imagen Docker etiquetada con el SHA del commit y despliegan en runners self-hosted. El workflow de staging despliega en matriz sobre los entornos `staging` y `staging-new` (fuente: `.github/workflows/deploy-develop.yml`, `.github/workflows/deploy-staging.yml`, `git diff HEAD`)

### Changed
- chore(deps): Actualización de Spring Boot de 4.1.0 a 4.1.1 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de Spring Cloud de 2025.1.2 a 2025.1.3 (fuente: `pom.xml`, `git diff HEAD`)

### Fixed
- fix(logging): El nivel de log configurado en `bootstrap.yml` ahora aplica al paquete base `um.tesoreria.mercadopago` en lugar del paquete obsoleto `um.tesoreria.mercadopago.service`, restaurando el logging tras la migración de paquetes de la versión 0.7.0 (fuente: `src/main/resources/bootstrap.yml`, `git diff HEAD`)
- docs(diagramas): `despliegue.mmd` migrado de la sintaxis inválida `deploymentDiagram` a `flowchart TD`; `modelo-datos-core.mmd` ajustado para expresar las relaciones entre DTOs mediante relaciones ER en lugar de atributos de tipo objeto y se eliminó el atributo inexistente `mercadoPagoContextId` de `UMPreferenceMPDto` (fuente: `docs/diagrams/despliegue.mmd`, `docs/diagrams/modelo-datos-core.mmd`, `src/main/java/um/tesoreria/mercadopago/domain/dto/UMPreferenceMPDto.java`, `git diff HEAD`)
- docs(readme): Corregidas las referencias a Spring Boot (4.1.0 → 4.1.1) para que coincidan con `pom.xml` (fuente: `README.md`, `pom.xml`)
- docs(changelog): Restaurada la versión de Spring Cloud registrada para la release 0.6.0 (2025.1.2), coherente con el `pom.xml` de esa versión (fuente: `git show 8e5caa6:pom.xml`)

## [0.10.0] - 2026-07-19

### Added
- feat(chequera): Nuevo endpoint `GET /api/tesoreria/mercadopago/chequera/create/context/bulk/{facultadId}/{tipoChequeraId}/{chequeraSerieId}/{alternativaId}` para creación masiva de preferencias de pago de cuotas pendientes. El endpoint obtiene todos los contextos de una chequera del core-service en una sola llamada, crea las preferencias de MercadoPago y actualiza los contextos en batch, optimizando el rendimiento frente al endpoint existente que procesa cuota por cuota (fuente: `src/main/java/um/tesoreria/mercadopago/controller/ChequeraController.java:26-29`, `src/main/java/um/tesoreria/mercadopago/service/ChequeraService.java:51-80`, `git diff HEAD`)
- feat(client): Nuevos métodos Feign `makeContextsChequera()` (GET) y `updateContexts()` (PUT) en `MercadoPagoCoreClient` para soportar operaciones batch contra el core-service (fuente: `src/main/java/um/tesoreria/mercadopago/client/core/MercadoPagoCoreClient.java:19-31`, `git diff HEAD`)

### Changed
- refactor(chequera): `ChequeraService.createChequeraContextBulk()` acumula todos los contextos actualizados y realiza una única llamada `updateContexts()` al core-service, a diferencia del flujo existente que actualiza contexto por contexto (fuente: `src/main/java/um/tesoreria/mercadopago/service/ChequeraService.java:51-80`, `git diff HEAD`)

## [0.9.0] - 2026-07-05

### Added
- feat(payment): `reservaVacanteId` (UUID) en `PaymentProcessedEvent` para identificar pagos de reserva de vacantes en eventos publicados a Kafka (fuente: `src/main/java/um/tesoreria/mercadopago/domain/event/PaymentProcessedEvent.java:20`, `git diff HEAD`)
- feat(payment): Nuevo formato de `externalReference` de 6 partes (`UUID-mercadoPagoContextId`) en `PaymentService.parseExternalReference()` para soportar external references UUID del flujo de vacantes. El método distingue entre formato UUID (6 partes, para vacantes) y formato numérico (2-3 partes, para cuotas). Añadido `reservaVacanteId` al record `PaymentReferenceData` y propagado al evento `PaymentProcessedEvent` (fuente: `src/main/java/um/tesoreria/mercadopago/service/PaymentService.java:184-215`, `src/main/java/um/tesoreria/mercadopago/service/PaymentService.java:246`, `git diff HEAD`)

### Changed
- refactor(logging): Mejorados mensajes de log en `parseExternalReference()` para distinguir entre referencias de cuota y vacante (fuente: `src/main/java/um/tesoreria/mercadopago/service/PaymentService.java:195,205-207`, `git diff HEAD`)

## [0.8.2] - 2026-06-29

### Fixed
- fix(service): Corregido `parseExternalReference()` en `PaymentService` para aceptar external references de formato variable (2 o 3 partes). El método ahora soporta el formato corto `chequeraCuotaId-mercadoPagoContextId` (usado en flujo de cuotas) y el formato largo `prefijo-chequeraCuotaId-mercadoPagoContextId` (usado en flujo de vacantes). Eliminados casts redundantes `(Long)` en el parseo. (fuente: `src/main/java/um/tesoreria/mercadopago/service/PaymentService.java:183-203`, `git diff HEAD`)

## [0.8.1] - 2026-06-29

### Fixed
- fix(service): Simplificada llamada `client.get()` eliminando wrapper redundante `Long.valueOf()` en `PaymentService.retrieveAndPublishPayment()` (fuente: `src/main/java/um/tesoreria/mercadopago/service/PaymentService.java:100`, `git diff HEAD`)

### Changed
- refactor(service): Mejorado logging en `processPaymentContext()` y `parseExternalReference()` de `PaymentService` para depuración de externalReference, incluyendo datos crudos, número de partes esperadas y mensaje de error detallado (fuente: `src/main/java/um/tesoreria/mercadopago/service/PaymentService.java:174-199`, `git diff HEAD`)

## [0.8.0] - 2026-06-19

### Added
- feat(preference): Nuevo parámetro `sinRestricciones` en `PreferenceService.buildPreferenceRequest()` y `createPaymentMethodsRequest()`. Cuando es `true`, genera preferencias sin exclusiones de medios de pago (sin límite de cuotas, sin excluir ticket/prepaid_card) (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/service/PreferenceService.java`, `git diff HEAD`)
- feat(vacante): `PreferenceVacanteService` ahora crea preferencias sin restricciones de medios de pago (`sinRestricciones=true`) para el flujo de reserva de vacantes (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/vacante/application/service/PreferenceVacanteService.java`, `git diff HEAD`)

### Changed
- refactor(cuota): `PreferenceCuotaService` actualizado para usar `sinRestricciones=false`, preservando el comportamiento existente con exclusiones de medios de pago (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/cuota/application/service/PreferenceCuotaService.java`, `git diff HEAD`)

## [0.7.1] - 2026-06-16

### Fixed
- fix(service): Corregido `createExternalReference` en `PreferenceService` para usar `chequeraCuotaId` en el flujo de cuotas y `reservaVacanteId` en el flujo de vacantes (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/service/PreferenceService.java:124-132`, `git diff HEAD`)

## [0.7.0] - 2026-06-15

### Added
- feat(hexagonal): Nueva arquitectura hexagonal para gestión de preferencias con separación en `PreferenceCuotaService` (cuotas) y `PreferenceVacanteService` (vacantes) (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/**`, `git diff HEAD`)
- feat(vacante): Nuevo endpoint `POST /api/tesoreria/mercadopago/vacante/preference/create` para creación de preferencias de reserva de vacantes (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/vacante/**`, `git diff HEAD`)
- feat(vacante): Nuevos modelos de dominio `ReservaVacante` y `Campanha` para el flujo de reserva de vacantes (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/vacante/domain/model/**`, `git diff HEAD`)
- feat(dto): Nuevo campo `reservaVacanteId` (UUID) en `MercadoPagoContextDto` para vincular contexto de pago con reserva de vacante (fuente: `src/main/java/um/tesoreria/mercadopago/domain/dto/MercadoPagoContextDto.java`, `git diff HEAD`)
- feat(dto): Nuevos campos `chequeraCuota` y `reservaVacante` en `MercadoPagoContextDto` (fuente: `src/main/java/um/tesoreria/mercadopago/domain/dto/MercadoPagoContextDto.java`, `git diff HEAD`)
- feat(dto): Nuevo campo `reservaVacante` en `UMPreferenceMPDto` (fuente: `src/main/java/um/tesoreria/mercadopago/domain/dto/UMPreferenceMPDto.java`, `git diff HEAD`)
- feat(kafka): Cambio de serializador Kafka de `JsonSerializer` a `JacksonJsonSerializer` (fuente: `src/main/java/um/tesoreria/mercadopago/configuration/KafkaConfiguration.java`, `git diff HEAD`)
- feat(dto): Añadidas anotaciones `@Builder.Default` en múltiples DTOs para valores por defecto en constructores builder (ArancelTipoDto, ChequeraCuotaDto, ChequeraSerieDto, ClaseChequeraDto, DomicilioDto, FacultadDto, GeograficaDto, LectivoDto, PersonaDto, ProductoDto) (fuente: `src/main/java/um/tesoreria/mercadopago/domain/dto/*.java`, `git diff HEAD`)
- feat(service): Actualización de `externalReference` para incluir `reservaVacanteId` en el nuevo flujo de preferencias (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/service/PreferenceService.java`, `git diff HEAD`)

### Changed
- refactor(package): Migración masiva del paquete base de `um.tesoreria.mercadopago.service` a `um.tesoreria.mercadopago` — todos los controladores, servicios, clientes, configuraciones, DTOs, eventos y utilidades reubicados (fuente: `git diff HEAD`, todos los archivos `.java`)
- refactor(service): `PreferenceService` monolítico original dividido en tres clases especializadas:
  - `PreferenceCuotaService` — lógica de preferencias para cuotas
  - `PreferenceVacanteService` — lógica de preferencias para vacantes
  - `PreferenceService` (hexagonal) — servicios comunes compartidos (buildPreferenceRequest, createAndLogPreference, etc.)
  (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/**`, `git diff HEAD`)
- refactor(controller): `PreferenceController` reemplazado por `PreferenceCuotaController` con `@RequiredArgsConstructor` (fuente: `src/main/java/um/tesoreria/mercadopago/hexagonal/preference/cuota/infrastructure/web/controller/PreferenceCuotaController.java`, `git diff HEAD`)
- refactor(service): `CheckingService` y `ChequeraService` ahora inyectan `PreferenceCuotaService` en lugar del antiguo `PreferenceService` (fuente: `src/main/java/um/tesoreria/mercadopago/service/*.java`, `git diff HEAD`)
- refactor(config): `@EnableFeignClients` actualizado de `um.tesoreria.mercadopago.service.client` a `um.tesoreria.mercadopago.client` (fuente: `src/main/java/um/tesoreria/mercadopago/configuration/MercadoPagoConfiguration.java`, `git diff HEAD`)

### Removed
- refactor(controller): Eliminado `PreferenceController` antiguo (fuente: `src/main/java/um/tesoreria/mercadopago/service/controller/PreferenceController.java`, `git diff HEAD`)
- refactor(service): Eliminado `PreferenceService` monolítico antiguo (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PreferenceService.java`, `git diff HEAD`)

### Breaking Changes
- Todos los imports de `um.tesoreria.mercadopago.service.*` deben actualizarse a `um.tesoreria.mercadopago.*`. Cualquier código externo que importe clases del paquete `service` se verá afectado.
- `PreferenceService` ha sido reemplazado por `PreferenceCuotaService` (para cuotas) y `PreferenceVacanteService` (para vacantes).
- El endpoint `POST /api/tesoreria/mercadopago/preference/create` ahora es manejado por `PreferenceCuotaController` en lugar del antiguo `PreferenceController`.

## [0.6.1] - 2026-06-15

### Changed
- chore(deps): Actualización de MercadoPago SDK de 2.8.0 a 3.2.1 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de SpringDoc OpenAPI de 3.0.2 a 3.0.3 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de plexus-utils de 4.0.2 a 4.0.3 (fuente: `pom.xml`, `git diff HEAD`)

## [0.6.0] - 2026-06-14

### Changed
- chore(deps): Actualización de Spring Boot de 4.0.5 a 4.1.0 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de Spring Cloud de 2025.1.0 a 2025.1.2 (fuente: `pom.xml`, `git diff HEAD`)
- refactor(dto): Migración de `@Data` a `@Getter` + `@Setter` + `@Builder` en todos los DTOs para usar patrón builder explícito (fuente: `src/main/java/um/tesoreria/mercadopago/service/domain/dto/*.java`, `git diff HEAD`)
- fix(dto): Corrección de formato ISO 8601 en campos `OffsetDateTime` — cambio de patrón `Z` (RFC 822, ej: `+0000`) a `XX` (ISO 8601, ej: `+00:00`) (fuente: `src/main/java/um/tesoreria/mercadopago/service/domain/dto/*.java`, `git diff HEAD`)
- chore(actions): Actualización de `actions/upload-pages-artifact@v3` a `v4` (fuente: `.github/workflows/generate-docs.yml`, `git diff HEAD`)
- chore(banner): Limpieza del banner de la aplicación (fuente: `src/main/resources/banner.txt`, `git diff HEAD`)

### Breaking Changes
- Los DTOs ya no incluyen `toString()`, `equals()` y `hashCode()` generados por `@Data`. Ahora usan `@Getter` + `@Setter` + `@Builder`.
- El formato de fecha en JSON cambió de `yyyy-MM-dd'T'HH:mm:ssZ` (ej: `2026-06-14T12:00:00+0000`) a `yyyy-MM-dd'T'HH:mm:ssXX` (ej: `2026-06-14T12:00:00+00:00`). Los consumidores deben actualizar sus parsers.

## [0.5.1] - 2026-04-04

### Changed
- chore(deps): Actualización de Spring Boot de 4.0.2 a 4.0.5 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de SpringDoc OpenAPI de 3.0.1 a 3.0.2 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Añadida dependencia plexus-utils 4.0.2 para resolución de vulnerabilidades (fuente: `pom.xml`, `git diff HEAD`)
- chore(actions): Actualización de GitHub Actions a versiones recientes:
  - actions/checkout@v4 → v6
  - actions/setup-java@v4 → v5
  - actions/cache@v4 → v5
  - actions/deploy-pages@v4 → v5
  - docker/login-action@v3 → v4
  - docker/metadata-action@v5 → v6
  - docker/setup-buildx-action@v3 → v4
  - docker/build-push-action@v6 → v7

### Fixed
- fix(service): Corrección de tipado en PaymentService - cambio de `Long.parseLong` a `Long.valueOf(Long.parseLong(...))` para compatibilidad (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PaymentService.java:100`, `git diff HEAD`)
- fix(service): Corrección de cast en PaymentReferenceData para parseo de externalReference (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PaymentService.java:187-192`, `git diff HEAD`)

## [0.5.0] - 2026-03-14

### Added
- feat(dto): Nuevos campos de gestión de becas en `ChequeraSerieDto` (fuente: `src/main/java/um/tesoreria/mercadopago/service/domain/dto/ChequeraSerieDto.java`, `git diff HEAD`)
  - `hpum` (Byte): Indicador de Hilfe Programm UM
  - `becaPorcentaje` (BigDecimal): Porcentaje de beca
  - `becaResolucion` (String): Resolución de la beca
  - `becaFecha` (OffsetDateTime): Fecha de otorgamiento de beca
  - `becaUserId` (Long): ID del usuario que otorga la beca

### Changed
- refactor(service): Comented verification of signature in PaymentService for testing purposes (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PaymentService.java`, `git diff HEAD`)

### Removed
- refactor(controller): Eliminado endpoint `/faltantes` de `PaymentController` (fuente: `src/main/java/um/tesoreria/mercadopago/service/controller/PaymentController.java`, `git diff HEAD`)
- refactor(service): Eliminado método `fillFaltantes()` de `PaymentService` (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PaymentService.java`, `git diff HEAD`)

### Breaking Changes
- El endpoint `GET /faltantes` ha sido eliminado. Los métodos asociados `getIdsPart1()` a `getIdsPart8()` también han sido eliminados.

## [0.4.1] - 2026-02-05

### Fixed
- fix(service): Restablecida validación de firma en PaymentService (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PaymentService.java`, `git diff HEAD`)

### Changed
- refactor(service): Añadido logging de debug para UMPreferenceMPDto en PreferenceService (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PreferenceService.java`, `git diff HEAD`)

## [0.4.0] - 2026-02-03

### Fixed
- fix(service): Eliminada lógica de envío de cuota para `personaId` específico en `PreferenceService` (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PreferenceService.java`, `git diff HEAD`)

### Changed
- refactor(dto): Añadidas anotaciones `@Builder.Default` a campos en `MercadoPagoContextDto` y `TipoChequeraDto` para inicialización por defecto (fuente: `src/main/java/um/tesoreria/mercadopago/service/domain/dto/MercadoPagoContextDto.java`, `src/main/java/um/tesoreria/mercadopago/service/domain/dto/TipoChequeraDto.java`, `git diff HEAD`)
- refactor(logging): Ajustes en mensajes de logging en `ChequeraService` y `PreferenceService` (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/ChequeraService.java`, `src/main/java/um/tesoreria/mercadopago/service/service/PreferenceService.java`, `git diff HEAD`)
- chore(deps): Actualización de Spring Boot de 3.5.8 a 4.0.2 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de Spring Cloud de 2025.0.0 a 2025.1.0 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de MercadoPago SDK de 2.5.0 a 2.8.0 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de SpringDoc OpenAPI de 2.8.10 a 3.0.1 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de commons-fileupload de 1.5 a 1.6.0 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de commons-beanutils de 1.9.4 a 1.11.0 (fuente: `pom.xml`, `git diff HEAD`)
- chore(deps): Actualización de commons-lang3 de 3.18.0 a 3.20.0 (fuente: `pom.xml`, `git diff HEAD`)

## [0.3.0] - 2025-11-14

### Added
- feat(client): nuevo cliente `ChequeraClient` para envío de notificaciones de cuota (fuente: `src/main/java/um/tesoreria/mercadopago/service/client/sender/ChequeraClient.java`, `git diff HEAD`)
- feat(scheduled): nueva tarea programada `CheckingScheduled` para verificación diaria automática (fuente: `src/main/java/um/tesoreria/mercadopago/service/scheduled/CheckingScheduled.java`, `git diff HEAD`)
- feat(service): lógica adicional en `PreferenceService` para envío automático de cuota basado en personaId específico (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PreferenceService.java`, `git diff HEAD`)

### Changed
- refactor(client): actualización de configuración Feign en clientes core para usar `contextId` y `path` separados (fuente: `src/main/java/um/tesoreria/mercadopago/service/client/core/*`, `git diff HEAD`)
- refactor(controller): migración a `@RequiredArgsConstructor` en `CheckingController` (fuente: `src/main/java/um/tesoreria/mercadopago/service/controller/CheckingController.java`, `git diff HEAD`)
- refactor(service): migración a `@RequiredArgsConstructor` en `CheckingService` y mejoras en logging (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/CheckingService.java`, `git diff HEAD`)

## [0.2.0] - 2025-10-28

### Added
- feat(util): nueva clase `Jsonifier` para centralización de serialización JSON con configuración pretty-print (fuente: `src/main/java/um/tesoreria/mercadopago/service/util/Jsonifier.java`, `git diff HEAD`)
- feat(logging): mejoras en logging con prefijos de clase y uso de `Jsonifier` en servicios (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/*`, `git diff HEAD`)

### Changed
- refactor(service): eliminación de constructor manual en `ChequeraService` usando `@RequiredArgsConstructor` (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/ChequeraService.java`, `git diff HEAD`)
- refactor(diagrams): simplificación de etiquetas en diagramas de despliegue y modelo de datos (fuente: `docs/diagrams/despliegue.mmd`, `docs/diagrams/modelo-datos-core.mmd`, `git diff HEAD`)
- chore(deps): actualización de JDK de 24 a 25 en workflows y Dockerfile (fuente: `.github/workflows/maven.yml`, `Dockerfile`, `git diff HEAD`)

### Removed
- refactor(logging): eliminación de métodos de logging redundantes en `PaymentService` (logPayment, logMercadoPagoContext, logChequeraPago) (fuente: `src/main/java/um/tesoreria/mercadopago/service/service/PaymentService.java`, `git diff HEAD`)

## [0.1.2] - 2025-08-16

### Added
- feat(domain): añade campo `lastVencimientoUpdated` en `MercadoPagoContextDto` para rastrear última actualización de vencimiento (fuente: `src/.../domain/dto/MercadoPagoContextDto.java`, `git diff HEAD`)
- feat(service): actualiza `lastVencimientoUpdated` al modificar preferencias en `PreferenceService` (fuente: `src/.../service/PreferenceService.java`, `git diff HEAD`)

### Fixed
- fix(workflow): corrige typo en nombre del workflow de GitHub Actions (fuente: `.github/workflows/maven.yml`, `git diff HEAD`)

## [0.1.1] - 2025-08-14

### Changed
- chore(deps): Spring Boot `3.5.3` -> `3.5.4` (fuente: `pom.xml`, `git diff HEAD`)
- chore(schedule): cambia cron de verificación a las 04:00 (fuente: `src/.../controller/CheckingController.java`, `git diff HEAD`)

### Added
- feat(core-client): nuevo endpoint interno `GET /all/active/to/change` y uso en verificación (fuente: `src/.../client/core/MercadoPagoContextClient.java`, `src/.../service/CheckingService.java`, `git diff HEAD`)
- refactor(logging): serialización JSON centralizada (`JsonSerializer`, `JacksonJsonSerializer`) y métodos `jsonify` en DTOs (fuente: `src/.../serializer/*`, `src/.../domain/dto/*`, `git diff HEAD`)

### Fixed
- fix(docker): asegura ownership de `/app` para usuario no root (fuente: `Dockerfile`, `git diff HEAD`)

## [0.1.0] - 2025-07-20

### Added

- **Nueva documentación generada por GHActions:** Se ha implementado un nuevo sistema de generación de documentación utilizando GitHub Actions, que genera una página web estática con información del proyecto, diagramas y dependencias.
- **Soporte para Java 24:** Se ha actualizado la versión de Java de 21 a 24.
- **Plugins de Maven:** Se han añadido los plugins `maven-compiler-plugin` y `jacoco-maven-plugin` para mejorar el proceso de construcción y la calidad del código.

### Changed

- **Actualización de dependencias:**
  - Spring Boot: `3.5.0` -> `3.5.3`
  - MercadoPago SDK: `2.4.0` -> `2.5.0`
  - SpringDoc OpenAPI: `2.8.8` -> `2.8.9`
- **Dockerfile:** Se ha mejorado el `Dockerfile` para utilizar un build multi-etapa, resultando en una imagen Docker más pequeña y segura.
- **CI/CD:** Se han actualizado los workflows de GitHub Actions para reflejar los nuevos cambios en la construcción y despliegue de la aplicación.

### Removed

- **Antiguo sistema de documentación:** Se ha eliminado el antiguo sistema de documentación basado en Jekyll.

