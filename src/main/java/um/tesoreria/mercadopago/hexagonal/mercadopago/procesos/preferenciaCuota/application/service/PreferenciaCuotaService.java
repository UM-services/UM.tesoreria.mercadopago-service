package um.tesoreria.mercadopago.hexagonal.mercadopago.procesos.preferenciaCuota.application.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import um.tesoreria.mercadopago.hexagonal.mercadopago.datos.contexto.application.service.ContextoService;
import um.tesoreria.mercadopago.hexagonal.mercadopago.procesos.preferenciaCuota.domain.ports.in.ActualizarPreferenciaCuotaUseCase;
import um.tesoreria.mercadopago.hexagonal.mercadopago.procesos.preferenciaCuota.domain.ports.in.CrearPreferenciaCuotaUseCase;
import um.tesoreria.mercadopago.hexagonal.mercadopago.procesos.preferenciaCuota.domain.ports.in.RecuperarPreferenciaCuotaUseCase;
import um.tesoreria.mercadopago.hexagonal.mercadopago.shared.domain.model.ChequeraCuota;
import um.tesoreria.mercadopago.hexagonal.mercadopago.shared.domain.model.ContextoMercadoPago;
import um.tesoreria.mercadopago.hexagonal.mercadopago.shared.domain.model.PreferenciaMercadoPago;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PreferenciaCuotaService {

    private final CrearPreferenciaCuotaUseCase crearPreferenciaCuotaUseCase;
    private final ActualizarPreferenciaCuotaUseCase actualizarPreferenciaCuotaUseCase;
    private final RecuperarPreferenciaCuotaUseCase recuperarPreferenciaCuotaUseCase;
    private final ContextoService contextoService;

    public ContextoMercadoPago crear(ContextoMercadoPago contexto, ChequeraCuota cuota) {
        return crearPreferenciaCuotaUseCase.crear(contexto, cuota);
    }

    /**
     * Crea o actualiza la preferencia en Mercado Pago y persiste el contexto una única vez
     * mediante el patch de preferencia (nunca toca datos de pago).
     *
     * <p>No marca {@code changed=0} si la actualización falló: en ese caso el contexto queda
     * pendiente para el próximo barrido.</p>
     */
    public ContextoMercadoPago crearYGuardar(ContextoMercadoPago contexto, ChequeraCuota cuota) {
        boolean requierePersistencia = contexto != null
                && (contexto.getInitPoint() == null || Byte.valueOf((byte) 1).equals(contexto.getChanged()));
        String preferenciaAnterior = contexto == null ? null : contexto.getPreferenceId();

        var resultado = crear(contexto, cuota);
        if (!requierePersistencia || resultado == null || resultado.getInitPoint() == null) {
            return resultado;
        }

        boolean creoPreferencia = preferenciaAnterior == null
                || !Objects.equals(preferenciaAnterior, resultado.getPreferenceId());
        boolean actualizo = Byte.valueOf((byte) 0).equals(resultado.getChanged());
        if (!creoPreferencia && !actualizo) {
            return resultado;
        }

        // La preferencia quedó publicada: deja de estar "changed" y registra la fecha.
        resultado.setChanged((byte) 0);
        resultado.setLastVencimientoUpdated(OffsetDateTime.now(ZoneOffset.UTC));
        contextoService.actualizarPreferencia(resultado);
        return resultado;
    }

    public ContextoMercadoPago actualizar(ContextoMercadoPago contexto) {
        return actualizarPreferenciaCuotaUseCase.actualizar(contexto);
    }

    public ContextoMercadoPago actualizar(ContextoMercadoPago contexto, ChequeraCuota cuota) {
        return actualizarPreferenciaCuotaUseCase.actualizar(contexto, cuota);
    }

    public PreferenciaMercadoPago recuperar(String preferenceId) {
        return recuperarPreferenciaCuotaUseCase.recuperar(preferenceId);
    }

}
