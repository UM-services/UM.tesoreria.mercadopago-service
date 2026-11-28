# Persistencia de contextos de Mercado Pago

> Fecha: 2026-10-20 (actualizado 2026-11-28)
> Estado: decisión de diseño vigente en la migración hexagonal.
> Motivo: eliminar las llamadas duplicadas a `updateContext` / `updateContexts` y persistir sólo los campos de la preferencia.

## Problema detectado

La creación de una preferencia de cuota persistía el contexto **dos veces**:

1. `CrearPreferenciaCuotaUseCaseImpl.crear(...)` llamaba a `ContextoService.actualizar(...)`.
2. El orquestador (`ChequearCuotaUseCaseImpl`, `CrearContextosChequeraUseCaseImpl`) volvía a llamar a `ContextoService.actualizar(...)` con el mismo contexto.

En el flujo bulk el problema era mayor: `crear(...)` hacía **un PUT individual por cada contexto** y después `CrearContextosChequeraBulkUseCaseImpl` hacía **un PUT batch** con todos, resultando en **N + 1 escrituras** en lugar de una sola.

El patrón venía del código anterior (`PreferenceService.createAndLogPreference` ya llamaba a `updateContext` y `CheckingService`/`ChequeraService` lo repetían).

## Decisión

**El caso de uso de actualización es el único dueño de la persistencia. Los orquestadores deciden *cuándo* invocarlo, una sola vez.**

- Persistencia individual: `UpdatePreferenciaContextoUseCase` (expuesto por `ContextoService.actualizarPreferencia`), que envía `PATCH /updateContext/{id}/preferencia` con sólo los campos de la preferencia (`fechaVencimiento`, `importe`, `initPoint`, `preferenceId`, `preference`, `changed`, `lastVencimientoUpdated`).
- `ActualizarContextoUseCase` / `ActualizarContextosUseCase` (`PUT /updateContext`, `PUT /updateContexts`) siguen existiendo como `ContextoService.actualizar` / `actualizarTodos`, pero los flujos de preferencias ya no los usan: el update completo puede pisar datos de pago del contexto.
- `CrearPreferenciaCuotaUseCase` quedó **puro**: solo crea/actualiza la preferencia en Mercado Pago y muta el contexto en memoria, sin escribir en el core.
- `PreferenciaCuotaService.crearYGuardar(...)` compone `crear` + persistencia para el endpoint HTTP, persistiendo solo si la preferencia se creó o se actualizó con éxito.

```mermaid
flowchart TD
    A["ChequearCuotaUseCase"] --> C["PreferenciaCuotaService.crear (solo MP)"]
    B["CrearContextosChequeraUseCase"] --> C
    C --> D["ContextoService.actualizarPreferencia (PATCH)"]
    E["CrearContextosChequeraBulkUseCase"] --> C
    E --> F["actualizarPreferencia por contexto (PATCH)"]
    G["PreferenceCuotaController"] --> H["PreferenciaCuotaService.crearYGuardar"]
    H --> C
    H --> D
```

## Responsabilidades

| Clase | Responsabilidad |
|---|---|
| `CrearPreferenciaCuotaUseCaseImpl` | Crea/actualiza la preferencia en Mercado Pago. **No persiste.** |
| `ActualizarPreferenciaCuotaUseCaseImpl` | Actualiza la preferencia en Mercado Pago y muta `changed`/`lastVencimientoUpdated`. **No persiste.** |
| `UpdatePreferenciaContextoUseCaseImpl` | Único punto de escritura de estos flujos: `PATCH /updateContext/{id}/preferencia` con sólo los campos de la preferencia. |
| `ActualizarContextoUseCaseImpl` / `ActualizarContextosUseCaseImpl` | Persistencia completa (`PUT`). Siguen disponibles, pero **no** los usan los flujos de preferencias. |
| `ChequearCuotaUseCaseImpl` | Orquesta: crea la preferencia y persiste una vez. |
| `CrearContextosChequeraUseCaseImpl` | Igual, por cada cuota pendiente. |
| `CrearContextosChequeraBulkUseCaseImpl` | Crea todas las preferencias y persiste con **un PATCH por contexto**, aislando el error de cada uno. |
| `PreferenciaCuotaService.crearYGuardar` | Variante atómica para `POST /preference/create`. Persiste una vez si la preferencia se creó o se actualizó con éxito. |
| `PreferenceCuotaController` | Usa `crearYGuardar`. |

## Escrituras por flujo

| Flujo | Escrituras actuales |
|---|---|
| Unitario, preferencia nueva | 1 `PATCH` (`actualizarPreferencia`) |
| Unitario, `changed == 1` | 1 `PATCH` |
| Unitario, sin cambios | 0 |
| Bulk, N preferencias | N `PATCH` (uno por contexto) |
| `POST /preference/create`, preferencia nueva | 1 `PATCH` |
| `POST /preference/create`, sin cambios | 0 |
| `POST /preference/create`, actualización fallida | 0 |

En 0.13.1 estos flujos usaban `PUT /updateContext` (individual) y `PUT /updateContexts` (batch). El cambio reduce el payload y evita pisar datos de pago, a costa de N llamadas en el bulk.

## Diferencias de comportamiento a vigilar

Si aparecen problemas, revisar primero estos cuatro puntos (son cambios reales respecto del comportamiento anterior, no solo deduplicación):

1. **`POST /preference/create` con `changed == 1` ahora persiste.**
   Antes el controller no escribía en el core en ese camino: el contexto quedaba con `changed = 1` y `lastVencimientoUpdated` viejo, y se reintentaba la actualización en la llamada siguiente. Ahora `crearYGuardar` guarda `changed = 0` y la fecha. Se considera un bug fix.

2. **Los errores del core al persistir ya no abortan el flujo.**
   Antes la escritura interna de `crear(...)` estaba fuera del `try/catch` del orquestador; una excepción del core cortaba `chequear(...)`, el loop de `crearContextosChequera(...)` y el bulk completo. Ahora la única escritura está dentro del `try/catch` existente (en el bulk, uno por contexto): se loguea (`Error updating context in Core...`) y el flujo continúa devolviendo las preferencias.

3. **Se eliminó el "retry accidental".**
   Antes, una preferencia nueva hacía dos PUT y el segundo podía compensar un fallo transitorio del primero. Ahora hay un solo intento por contexto. Si se necesita resiliencia, agregar un retry explícito en `UpdatePreferenciaContextoUseCaseImpl`, no volver a duplicar la llamada.

4. **`crearYGuardar` no persiste si la actualización de la preferencia falló.**
   Si `ActualizarPreferenciaCuotaUseCase` devuelve el contexto con `changed = 1`, `crearYGuardar` no invoca el patch: no marca `changed = 0` ni actualiza `lastVencimientoUpdated`, así el contexto queda pendiente para el próximo barrido (fuente: `PreferenciaCuotaService.java`, `PreferenciaCuotaServiceTest.crearYGuardarNoPersisteSiLaActualizacionFallo`).

## Diagnóstico rápido

- Buscar llamadas a `contextoService.actualizarPreferencia` en `procesos/`:
  - `ChequearCuotaUseCaseImpl`
  - `CrearContextosChequeraUseCaseImpl`
  - `CrearContextosChequeraBulkUseCaseImpl`
  - `PreferenciaCuotaService.crearYGuardar`
  - `CrearPreferenciaVacanteUseCaseImpl` (flujo de vacantes, persiste dentro de su propio caso de uso)
  - `RenovarVencimientosUseCaseImpl` (renovación de vencimientos)
- Si aparece `contextoService.actualizar` o `contextoService.actualizarTodos` en `procesos/`, revisar: son updates completos (`PUT`) y pueden pisar datos de pago del contexto.
- Si aparece una escritura extra, verificar que no se haya vuelto a agregar persistencia dentro de `CrearPreferenciaCuotaUseCaseImpl` o `ActualizarPreferenciaCuotaUseCaseImpl`.

## Tests

- `PreferenciaCuotaServiceTest`: `crear` no persiste; `crearYGuardar` persiste una sola vez y solo cuando corresponde; `crearYGuardarNoPersisteSiLaActualizacionFallo` cubre la actualización fallida.
- `PreferenciaCuotaUseCasesTest`: el caso de uso de creación ya no persiste.
- `ChequearCuotaUseCaseImplTest` y `ChequeraUseCasesTest`: los orquestadores persisten con `actualizarPreferencia` (individual o uno por contexto en el bulk).
- `HttpContractTest`: el controller usa `crearYGuardar`.

Los tests actuales **no** cubren la semántica de error del punto 2 (aborto vs. log-and-continue). Si se decide restaurar el comportamiento estricto, agregar un test que verifique la propagación.
