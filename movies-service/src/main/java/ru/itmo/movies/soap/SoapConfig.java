package ru.itmo.movies.soap;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.WsConfigurer;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.EndpointInterceptor;
import org.springframework.ws.soap.server.endpoint.interceptor.PayloadRootSmartSoapEndpointInterceptor;
import org.springframework.ws.soap.server.endpoint.interceptor.PayloadValidatingInterceptor;
import org.springframework.ws.wsdl.wsdl11.SimpleWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.xml.sax.SAXParseException;

import ru.itmo.movies.error.ApiException;
import ru.itmo.movies.error.ErrorCode;
import ru.itmo.movies.error.FieldError;

@Configuration
class SoapConfig implements WsConfigurer {
    static final String NAMESPACE = "urn:soa:movies:v1";
    private final InternalTokenInterceptor token;

    SoapConfig(InternalTokenInterceptor token) {
        this.token = token;
    }

    @Override
    public void addInterceptors(List<EndpointInterceptor> interceptors) {
        interceptors.add(new PayloadRootSmartSoapEndpointInterceptor(token, NAMESPACE, "ExecuteOperationRequest"));
        interceptors.add(requestValidator());
    }

    @Bean
    PayloadValidatingInterceptor requestValidator() {
        var validator = new PayloadValidatingInterceptor() {
            @Override
            protected boolean handleRequestValidationErrors(MessageContext context, SAXParseException[] errors) {
                // Xerces reports a facet violation followed by a generic element error.
                for (var error : errors) {
                    var message = error.getMessage();
                    if (message.startsWith("cvc-minInclusive") || message.startsWith("cvc-minExclusive")
                            || message.startsWith("cvc-maxInclusive") || message.startsWith("cvc-pattern-valid")) {
                        throw new ApiException(ErrorCode.VALIDATION_FAILED, "Невалидные значения полей запроса",
                                List.of(new FieldError("request", message)));
                    }
                }
                throw new ApiException(ErrorCode.INVALID_PARAMETER, "Запрос не соответствует схеме Movies");
            }
        };
        validator.setXsdSchema(moviesTypes());
        validator.setValidateRequest(true);
        validator.setValidateResponse(false);
        return validator;
    }

    @Bean
    SimpleWsdl11Definition movies() {
        return new SimpleWsdl11Definition(new ClassPathResource("wsdl/movies.wsdl"));
    }

    @Bean
    SimpleXsdSchema moviesTypes() {
        return new SimpleXsdSchema(new ClassPathResource("wsdl/movies.xsd"));
    }
}
