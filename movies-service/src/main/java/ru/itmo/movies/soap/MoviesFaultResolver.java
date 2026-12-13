package ru.itmo.movies.soap;

import java.util.Locale;

import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.server.endpoint.AbstractSoapFaultDefinitionExceptionResolver;
import org.springframework.ws.soap.server.endpoint.SoapFaultDefinition;

import ru.itmo.movies.error.ApiException;
import ru.itmo.movies.error.Error;

@Slf4j
@Component
class MoviesFaultResolver extends AbstractSoapFaultDefinitionExceptionResolver {

    private final SoapPayloads payloads;

    MoviesFaultResolver(SoapPayloads payloads) {
        this.payloads = payloads;
        setOrder(Ordered.HIGHEST_PRECEDENCE);
    }

    @Override
    protected SoapFaultDefinition getFaultDefinition(Object endpoint, Exception exception) {
        var fault = new SoapFaultDefinition();
        if (exception instanceof ApiException api) {
            fault.setFaultCode(api.getStatus() < 500 ? SoapFaultDefinition.CLIENT : SoapFaultDefinition.SERVER);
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
        Error error = exception instanceof ApiException api
                ? new Error(api.getStatus(), api.getCode(), api.getMessage(), api.getDetails())
                : new Error(500, null, fault.getFaultStringOrReason());
        var element = payloads.element("MoviesFault");
        payloads.writeFields(element, error);
        try {
            TransformerFactory.newDefaultInstance().newTransformer()
                    .transform(new DOMSource(element), fault.addFaultDetail().getResult());
        } catch (javax.xml.transform.TransformerException transformFailure) {
            throw new IllegalStateException("Cannot serialize MoviesFault", transformFailure);
        }
    }
}
