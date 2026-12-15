package ru.itmo.movies.soap;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.server.endpoint.AbstractSoapFaultDefinitionExceptionResolver;
import org.springframework.ws.soap.server.endpoint.SoapFaultDefinition;

import ru.itmo.movies.error.ApiException;
import ru.itmo.movies.model.DetailsList;
import ru.itmo.movies.model.FieldError;
import ru.itmo.movies.model.MoviesFault;

@Slf4j
@Component
class MoviesFaultResolver extends AbstractSoapFaultDefinitionExceptionResolver {

    private final JAXBContext binding;

    MoviesFaultResolver() throws JAXBException {
        binding = JAXBContext.newInstance(MoviesFault.class);
        setOrder(Ordered.HIGHEST_PRECEDENCE);
    }

    @Override
    protected SoapFaultDefinition getFaultDefinition(Object endpoint, Exception exception) {
        var fault = new SoapFaultDefinition();
        if (exception instanceof ApiException api) {
            var status = HttpStatusCode.valueOf(api.getStatus());
            fault.setFaultCode(status.is4xxClientError() ? SoapFaultDefinition.CLIENT : SoapFaultDefinition.SERVER);
            fault.setFaultStringOrReason(api.getMessage());
        } else {
            log.error("Unhandled Movies SOAP operation failure", exception);
            fault.setFaultCode(SoapFaultDefinition.SERVER);
            fault.setFaultStringOrReason("Внутренняя ошибка сервера");
        }
        fault.setLocale(Locale.forLanguageTag("ru"));
        return fault;
    }

    @Override
    protected void customizeFault(Object endpoint, Exception exception, SoapFault fault) {
        var detail = new MoviesFault();
        detail.setTimestamp(OffsetDateTime.now(ZoneOffset.UTC));
        detail.setMessage(fault.getFaultStringOrReason());
        detail.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        if (exception instanceof ApiException api) {
            detail.setStatus(api.getStatus());
            detail.setCode(api.getCode().name());
            if (api.getDetails() != null) {
                var details = new DetailsList();
                for (var violation : api.getDetails()) {
                    var item = new FieldError();
                    item.setField(violation.getField());
                    item.setMessage(violation.getMessage());
                    details.getItem().add(item);
                }
                detail.setDetails(details);
            }
        }
        try {
            binding.createMarshaller().marshal(detail, fault.addFaultDetail().getResult());
        } catch (JAXBException ex) {
            throw new IllegalStateException("Cannot serialize MoviesFault", ex);
        }
    }
}
