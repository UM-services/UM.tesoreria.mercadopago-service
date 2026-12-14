package um.tesoreria.mercadopago.hexagonal.mercadopago.gateways.mercadoPago.infrastructure.client.mapper;

import tools.jackson.databind.DeserializationFeature;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import com.mercadopago.resources.payment.Payment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import um.tesoreria.mercadopago.hexagonal.mercadopago.shared.domain.model.PagoMercadoPago;

@Component
@Slf4j
public class PagoMapper {

    public PagoMercadoPago toDomain(Payment payment) {
        if (payment == null) return null;

        String paymentString = null;
        try {
            paymentString = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                    .findAndAddModules()
                    .build()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(payment);
        } catch (JacksonException e) {
            log.error("PaymentString Error -> {}", e.getMessage());
        }

        return PagoMercadoPago.builder()
                .paymentId(payment.getId())
                .externalReference(payment.getExternalReference())
                .status(payment.getStatus())
                .statusDetail(payment.getStatusDetail())
                .dateApproved(payment.getDateApproved())
                .dateCreated(payment.getDateCreated())
                .dateLastUpdated(payment.getDateLastUpdated())
                .transactionAmount(payment.getTransactionAmount())
                .json(paymentString)
                .build();
    }

}
