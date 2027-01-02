# MercadoPago Service

[![UM.tesoreria.mercadopago-service Build JVM Image](https://github.com/UM-services/UM.tesoreria.mercadopago-service/actions/workflows/maven.yml/badge.svg)](https://github.com/UM-services/UM.tesoreria.mercadopago-service/actions/workflows/maven.yml)
[![Generate Documentation](https://github.com/UM-services/UM.tesoreria.mercadopago-service/actions/workflows/generate-docs.yml/badge.svg)](https://github.com/UM-services/UM.tesoreria.mercadopago-service/actions/workflows/generate-docs.yml)

[![Java](https://img.shields.io/badge/Java-25-red?logo=java)](https://www.java.com)
[![Version](https://img.shields.io/badge/Version-0.15.0-orange)](https://github.com/UM-services/UM.tesoreria.mercadopago-service)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen?logo=spring)](https://spring.io/projects/spring-boot)
[![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2026.0.0-blue?logo=spring)](https://spring.io/projects/spring-cloud)
[![Spring Security](https://img.shields.io/badge/Spring%20Security-6DB33F?logo=springsecurity&logoColor=white)](https://spring.io/projects/spring-security)
[![MercadoPago](https://img.shields.io/badge/MercadoPago%20SDK-3.7.0-lightblue?logo=mercadopago)](https://www.mercadopago.com.ar/developers/es)
[![OpenAPI](https://img.shields.io/badge/OpenAPI-3.3.0-green?logo=openapi-initiative)](https://www.openapis.org/)
[![Maven](https://img.shields.io/badge/Maven-3.9+-purple?logo=apache-maven)](https://maven.apache.org/)
[![Kafka](https://img.shields.io/badge/Apache%20Kafka-spring--boot--starter--kafka-black?logo=apachekafka)](https://kafka.apache.org)
[![Caffeine](https://img.shields.io/badge/Caffeine-cache-blue)](https://github.com/ben-manes/caffeine)
[![Docker](https://img.shields.io/badge/Docker-runtime--only-blue?logo=docker)](https://www.docker.com)

Servicio de integración con MercadoPago para la gestión de pagos y preferencias.

## Versión del Proyecto

- **Versión actual:** 0.15.0 _(fuente: pom.xml)_

## Características Principales

- Gestión de preferencias de pago en MercadoPago (cuotas y reserva de vacantes)
- Arquitectura hexagonal por slices con puertos de entrada/salida y adaptadores Feign, SDK de MercadoPago y Kafka
- Configuración de métodos de pago por tipo de chequera
- Soporte para tarjetas de crédito con configuración específica (cuotas, monto máximo)
- Manejo robusto de errores y logging detallado con serialización JSON centralizada
- Integración con sistema de chequeras y reserva de vacantes
- Soporte para copias de email en notificaciones
- Registro de última actualización de vencimiento de preferencias
- Envío automático de notificaciones de cuota para usuarios específicos
- Renovación diaria (00:30 ART) de los enlaces de pago cuyo vencimiento cayó en las últimas 72 h
- Tareas programadas para verificación automática diaria
- Publicación del evento `payment-processed` en Kafka con payload JSON (sin header `__TypeId__`)
- Declaración de los topics propios (`payment-processed`, `tesoreria-audit-evento`) al arrancar
- Auditoría de requests, cambios de preferencias y ejecuciones de jobs hacia `tesoreria-auditoria` (cola en memoria + envío por lotes con `X-API-Key` y `X-Audit-Service`)
- Autenticación JWT contra el JWKS de `tesoreria-core-service`, autorización por permisos (`@RequierePermiso`) y propagación de identidad o JWT de servicio en clientes Feign

## Arquitectura

El código vive en un único slice `um.tesoreria.mercadopago.hexagonal.mercadopago` con cuatro áreas:

- `datos`: acceso al `tesoreria-core-service` (`chequeraCuota`, `contexto`, `tipoChequeraTarjeta`).
- `gateways`: salidas hacia MercadoPago (`mercadoPago`) y Kafka (`mensajeria`).
- `procesos`: casos de uso orquestadores (`checking`, `chequera`, `pago`, `preferenciaCuota`, `preferenciaVacante`, `renovacion`).
- `shared`: modelo de dominio, DTOs, mappers y servicios comunes.

Cada slice declara `domain/model`, `domain/ports/in`, `domain/ports/out`, `application/usecases` e `infrastructure`; la regla de dependencias (`domain` ← `application` ← `infrastructure` y `shared` sin depender de otras slices) se verifica en `ArquitecturaHexagonalTest`. Ver [diagrama de arquitectura hexagonal](docs/diagrams/arquitectura-hexagonal.mmd).

Fuera del slice, el paquete `audit` implementa la captura y el envío de eventos de auditoría (`AuditRequestFilter`, `AuditQueue`, `AuditSender`, `AuditEventPublisher`) y `configuration` agrupa la configuración de Spring, Feign (`FeignAuthorizationConfig`), Kafka (`KafkaTopicsConfiguration`) y seguridad (`configuration/security`: `SecurityConfiguration`, `JwtAuthenticationFilter`, `PermisoInterceptor`, `PermisoEvaluator`, `ServiceTokenClient`).

## Requisitos

- Java 25 _(fuente: pom.xml)_
- Spring Boot 4.2.0 _(fuente: pom.xml)_
- Spring Cloud 2026.0.0 _(fuente: pom.xml)_
- MercadoPago SDK Java 3.7.0 _(fuente: pom.xml)_
- Springdoc OpenAPI 3.3.0 _(fuente: pom.xml)_
- Spring Security con `spring-security-oauth2-jose` (versión gestionada por Spring Boot) _(fuente: pom.xml)_

## Configuración

### Variables de Entorno

```properties
# MercadoPago
APP_ACCESS_TOKEN=your_access_token
APP_NOTIFICATION_URL=https://tu-host/api/tesoreria/mercadopago/payment/listener
APP_SECRET_KEY=your_webhook_secret

# Logging y Swagger (deshabilitado por defecto)
APP_LOGGING=info
APP_SWAGGER_ENABLED=false

# Servicios (Feign Clients)
TESORERIA_CORE_SERVICE_URL=http://tesoreria-core-service:8080

# Seguridad (JWT y permisos)
APP_SERVICE_CLIENT_ID=<client-id>
APP_SERVICE_CLIENT_SECRET=<client-secret>

# Kafka (requerido al arrancar: spring.kafka.admin.fail-fast=true)
SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092

# Topics propios (opcional; RF ambiental)
APP_KAFKA_TOPIC_PARTITIONS=1
APP_KAFKA_TOPIC_REPLICAS=1
```

### Seguridad

Por defecto (`app.security.enabled=true`) toda petición salvo `/actuator/health`, `/actuator/health/**`,
`/error` y `/api/tesoreria/mercadopago/payment/listener` exige `Authorization: Bearer <JWT>` válido
contra el JWKS de `tesoreria-core-service` (emisor `tesoreria-core`, audiencias `tesoreria` y
`tesoreria-mercadopago-service`). El filtro responde `401` JSON ante token faltante o inválido.

Los controladores usan `@RequierePermiso`: `CheckingController` exige `pagos.mercadopago.consultar`;
`ChequeraController`, `PreferenceCuotaController`, `PreferenceVacanteController`, `RenovacionController`
y `GET /payment/update/{dataId}` exigen `pagos.mercadopago.administrar`. El `PermisoInterceptor`
consulta `GET /permisoEfectivo/usuario/{userId}` en core con el token del usuario (cache 60 s) y
permite el acceso a tokens de servicio con `ROLE_SERVICE`; sin permiso válido responde `403`.

Los clientes Feign reenvían el `Authorization` del request; en jobs/schedulers/Kafka sin request HTTP
`ServiceTokenClient` solicita un JWT de servicio a `POST /auth/service-token` con
`APP_SERVICE_CLIENT_ID`/`APP_SERVICE_CLIENT_SECRET` (sólo para servicios internos conocidos). Con
`app.security.enabled=false` se desactiva el filtro JWT y el interceptor de permisos.

El acceso de Swagger/OpenAPI está deshabilitado por defecto y se habilita con
`APP_SWAGGER_ENABLED=true`. Actuator expone sólo `health` e `info`, con probes habilitados y sin
detalles (`show-details: never`).

### Auditoría

El paquete `audit` registra tres familias de eventos y las envía a `tesoreria-auditoria` por HTTP
en lotes (`POST {TESORERIA_AUDIT_URL}/api/tesoreria/auditoria/evento/lote`, headers `X-API-Key` y
`X-Audit-Service: tesoreria-mercadopago`):

| Nivel | Entidad | Cuándo |
| --- | --- | --- |
| `CHANGE` | `MercadoPagoPreference` | Alta, actualización (sólo si cambió algún campo del snapshot) y fallo de preferencias de cuota o vacante |
| `REQUEST` | `MercadoPagoNotification` | Toda notificación de pago recibida: webhook v1, IPN legacy y replay manual, incluso si se rechaza |
| `REQUEST` | — | Ejecución de los jobs `checking-all-active` y `renovacion-vencimientos` (duración y resultado) |

```properties
TESORERIA_AUDIT_MODE=SEND                  # OFF | LOG | SEND
TESORERIA_AUDIT_URL=http://localhost:8211
TESORERIA_AUDIT_API_KEY=<api-key>
TESORERIA_AUDIT_REQUEST_EVENTS=true
TESORERIA_AUDIT_CHANGE_EVENTS=true
TESORERIA_AUDIT_ACCESS_EVENTS=false         # auditar también GET
TESORERIA_AUDIT_QUEUE_CAPACITY=5000
TESORERIA_AUDIT_BATCH_SIZE=200
TESORERIA_AUDIT_MAX_ATTEMPTS=10
TESORERIA_AUDIT_SENDER_DELAY_MS=2000
TESORERIA_AUDIT_SENDER_INITIAL_DELAY_MS=5000
TESORERIA_AUDIT_INCLUDE_PREFIXES=/api/tesoreria/mercadopago
TESORERIA_AUDIT_TOPIC=tesoreria-audit-evento
TESORERIA_AUDIT_TOPIC_PARTITIONS=3
```

- `OFF`: no captura nada. `LOG`: captura y loguea sin enviar. `SEND` (default): encola y envía.
- Sin `URL` o `API_KEY` el sender no envía y los eventos quedan en la cola.
- No hay outbox: la cola es en memoria y acotada. Si se llena, los eventos se descartan y se
  incrementa el contador `dropped`; si el proceso muere, se pierden los eventos en vuelo.
- Los lotes con `400`, `401`, `403` o `422` se descartan; otros estados y los errores de red se
  reintentan hasta `TESORERIA_AUDIT_MAX_ATTEMPTS`.
- `tesoreria-audit-evento` lo declara este servicio (`KafkaTopicsConfiguration`) con 3 particiones,
  retención de 7 días / 1 GiB por partición y `cleanup.policy=delete`.

Detalle completo en [docs/auditoria-mercadopago.md](docs/auditoria-mercadopago.md).

## Uso

El servicio expone endpoints REST para la gestión de preferencias de pago y pagos:

### Preferencias (Cuotas)
- `POST /api/tesoreria/mercadopago/preference/create`: Crear una nueva preferencia de pago para cuota
- `GET /api/tesoreria/mercadopago/preference/retrieve/{preferenceId}`: Obtener una preferencia específica

### Preferencias (Vacantes)
- `POST /api/tesoreria/mercadopago/vacante/preference/create`: Crear una nueva preferencia de pago para reserva de vacante

### Pagos
- `POST /api/tesoreria/mercadopago/payment/listener`: Webhook de notificaciones de pago (IPN).
  - Acepta el formato v1 (`?data.id=<id>&type=payment`, valida `x-signature` con `app.secret-key`)
    y también el IPN legacy (`?id=<paymentId>&topic=payment`), que se procesa sin validar firma
    porque el pago se autentica al recuperarlo con las credenciales propias.
  - Las notificaciones legacy de `topic=merchant_order` se acknowledgean con `200` y se ignoran
    (el pago llega igual por el webhook v1).
  - Códigos de respuesta: `200` procesado, `400` falta/ es inválido `data.id`,
    `401` firma faltante o inválida, `502` no se pudo recuperar el pago desde Mercado Pago
    (Mercado Pago reintenta ante respuestas no exitosas).
- `GET /api/tesoreria/mercadopago/payment/update/{dataId}`: Forzar actualización de un pago
  (`200` si se publicó el evento, `502` si no se pudo recuperar desde Mercado Pago).

#### Validación de firma del webhook

`app.webhook.signature-validation` (env `APP_WEBHOOK_SIGNATURE_VALIDATION`, default `true`):

- `true`: se exige `x-signature`/`x-request-id` y se valida el HMAC con `app.secret-key`.
- `false`: **modo permisivo, solo para entornos de prueba**. Procesa la notificación aunque falten
  las cabeceras o la firma no coincida. Igual deja una traza informativa por request:

  ```
  WARN  Validación de firma de webhooks DESHABILITADA (app.webhook.signature-validation=false) ...
  WARN  [firma informativa] data.id=185328617014: la firma NO valida (ts=..., v1=..., huella secret=69dcc06cec14);
        se procesa igual por modo permisivo
  ```

  Cuando Mercado Pago empiece a firmar con el secret correcto, esa traza pasa a
  `[firma informativa] ...: la firma HABRÍA validado`, así se detecta sin tocar código.
  La huella del secret configurado se compara con
  `printf '%s' "<secret>" | sha256sum | cut -c1-12`.

  > No usar `false` en producción: es la única barrera que garantiza que la notificación la envió
  > Mercado Pago.

#### Fallback IPN legacy

`app.webhook.legacy-ipn-enabled` (env `APP_WEBHOOK_LEGACY_IPN_ENABLED`, default `false`):

- `false`: las notificaciones IPN legacy (`?id=<paymentId>&topic=payment`, sin `data.id`) se
  acknowledgean con **200** ("Notificación legacy ignorada") y se loguean, sin publicar nada. El 200
  evita que Mercado Pago entre en reintentos.
- `true`: se procesa el pago y se publica el evento con `source=IPN_LEGACY`. Habilitarlo **sólo** en
  entornos controlados y con los consumidores idempotentes ya desplegados: mientras el webhook v1 y
  el legacy procesen el mismo pago, el duplicado lo absorben core (índice único
  `uk_chequera_pago_id_mp`) y umhub (claim de notificación en `reserva_vacante`).

El evento `payment-processed` incluye además `source` (`WEBHOOK_V1` | `IPN_LEGACY` | `MANUAL`) y
`dateLastUpdated` (el `date_last_updated` del pago en Mercado Pago), que core usa para descartar
eventos entregados fuera de orden.

### Chequeras
- `GET /api/tesoreria/mercadopago/chequera/create/context/{facultadId}/{tipoChequeraId}/{chequeraSerieId}/{alternativaId}`: Crear preferencias para cuotas pendientes (una por una)
- `GET /api/tesoreria/mercadopago/chequera/create/context/bulk/{facultadId}/{tipoChequeraId}/{chequeraSerieId}/{alternativaId}`: Crear preferencias para cuotas pendientes en modo batch (obtiene todos los contextos del core en una sola llamada)

### Verificación (legado, `@Deprecated`)
- `GET /api/tesoreria/mercadopago/checking/cuota/{chequeraCuotaId}`: Verificar/renovar cuota individual
- `GET /api/tesoreria/mercadopago/checking/all/active`: Verificar todas las preferencias activas
- El scheduler de ese flujo está deshabilitado por defecto (`app.checking.legacy-scheduler.enabled=false`) y el barrido de 90 días (`/checking/all/active`) está marcado `@Deprecated`: lo reemplaza `/renovacion/run`.
- `GET /checking/cuota/{id}` se mantiene como herramienta manual de soporte.

### Renovación de vencimientos (proceso vigente)
- `POST /api/tesoreria/mercadopago/renovacion/run`: corrida manual del proceso. Body opcional:
  `{"lookbackDias": 3, "dryRun": true}`.
  - Corre todos los días a las **00:30** (`America/Argentina/Mendoza`).
  - Toma los contextos activos cuyo vencimiento publicado cayó en las últimas **72 h** (3 días) y, si la
    cuota está pendiente y tiene un vencimiento posterior vigente, actualiza el enlace en Mercado Pago.
  - `dryRun=true` recorre y loguea lo que haría, sin tocar Mercado Pago ni el core.
  - Devuelve un resumen: `paginas`, `escaneados`, `actualizados`, `creados`, `sinCambios`, `fallidos`,
    `duracionMs` y los ids fallidos.

Configuración (`bootstrap.yml`):

```properties
APP_RENOVACION_ENABLED=true
APP_RENOVACION_CRON=0 30 0 * * *
APP_RENOVACION_ZONE=America/Argentina/Mendoza
APP_RENOVACION_LOOKBACK_DIAS=3
APP_RENOVACION_PAGE_SIZE=200
APP_CHECKING_LEGACY_ENABLED=false
```

## Logging

El servicio implementa logging detallado para:
- Configuración de tipo de chequera
- Métodos de pago configurados
- Errores de integración con MercadoPago
- Operaciones de preferencias

## Contribución

1. Fork el repositorio
2. Crea una rama para tu feature (`git checkout -b feature/AmazingFeature`)
3. Commit tus cambios (`git commit -m 'feat: add some amazing feature'`)
4. Push a la rama (`git push origin feature/AmazingFeature`)
5. Abre un Pull Request

## Licencia

Este proyecto está bajo la Licencia MIT - ver el archivo [LICENSE](LICENSE) para más detalles.

# UM.tesoreria.mercadopago-service

## Autor ✍️

- Daniel Quinteros

## Descripción

Servicio de integración con MercadoPago para la arquitectura de microservicios de UM Tesorería. Este servicio proporciona funcionalidades para:
- Procesamiento de pagos
- Gestión de preferencias de pago
- Manejo de webhooks de MercadoPago
- Integración con el sistema de facturación

## Documentación

La documentación del proyecto se genera automáticamente con cada push a la rama `main` y se puede consultar en:

- [Documentación del Servicio](https://um-services.github.io/UM.tesoreria.mercadopago-service)
- [Wiki del Proyecto](https://github.com/UM-services/UM.tesoreria.mercadopago-service/wiki)
- [Persistencia de contextos de Mercado Pago](docs/persistencia-contexto-mercadopago.md)
- [Auditoría de MercadoPago Service](docs/auditoria-mercadopago.md)
- [Idempotencia end-to-end de `payment-processed`](docs/idempotencia-payment-processed.md)
- [Documentación de MercadoPago](https://www.mercadopago.com.ar/developers/es/reference)

## Estado del Proyecto

El estado actual del proyecto, incluyendo issues activos y milestones, se puede consultar en la [documentación del servicio](https://um-services.github.io/UM.tesoreria.mercadopago-service).

## Tecnologías

- Java 25 _(fuente: pom.xml)_
- Spring Boot 4.2.0 _(fuente: pom.xml)_
- Spring Cloud 2026.0.0 _(fuente: pom.xml)_
- MercadoPago SDK Java 3.7.0 _(fuente: pom.xml)_
- Spring Security con `spring-security-oauth2-jose` _(fuente: pom.xml)_
- Caffeine (para caché)
- Springdoc OpenAPI 3.3.0 _(fuente: pom.xml)_

## Endpoints

La documentación de los endpoints está deshabilitada por defecto (`APP_SWAGGER_ENABLED=false`). Al
habilitarla (`APP_SWAGGER_ENABLED=true`) está disponible en:
- Swagger UI: `/swagger-ui.html`
- OpenAPI JSON: `/v3/api-docs`

## Desarrollo

Para ejecutar el servicio localmente:

```bash
mvn spring-boot:run
```

### Requisitos

- Java 25
- Maven 3.9+
- Broker Kafka accesible (la declaración de topics usa `spring.kafka.admin.fail-fast: true`)
- Token de acceso de MercadoPago

## CI/CD

El proyecto utiliza GitHub Actions para:
- Compilación y pruebas continuas
- Análisis de código con SonarCloud
- Generación y despliegue automático de documentación
- Construcción y publicación de imágenes Docker

## Métodos de Pago

El servicio acepta los siguientes métodos de pago:
- Transferencias bancarias
- Pago en efectivo
- Tarjetas de crédito (configurable por tipo de chequera)

Los siguientes métodos están excluidos:
- Tarjetas prepagas
- Pagos con ticket

### Configuración de Tarjetas de Crédito

La configuración de tarjetas de crédito se realiza a través del tipo de chequera, permitiendo:
- Habilitar/deshabilitar tarjetas de crédito por tipo de chequera
- Configurar el número máximo de cuotas
- Establecer el número de cuotas por defecto

### Manejo de Errores

El servicio incluye un sistema mejorado de logging para errores de MercadoPago que proporciona:
- Detalles completos de la respuesta de la API
- Códigos de estado HTTP
- Mensajes de error específicos
- Información de la solicitud que causó el error

## Notas sobre versiones y dependencias

- Todas las versiones indicadas provienen directamente del archivo `pom.xml` y pueden ser verificadas allí
- Los cambios recientes en las versiones están documentados en el [CHANGELOG.md](CHANGELOG.md)
- La información de commits y cambios está disponible en el historial de git
- Si alguna dependencia cambia, por favor actualizar este README y referenciar la fuente