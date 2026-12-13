package ru.itmo.movies.soap;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.wsdl.wsdl11.SimpleWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;

@Configuration
class SoapConfig {

    @Bean
    SimpleWsdl11Definition movies() {
        return new SimpleWsdl11Definition(new ClassPathResource("wsdl/movies.wsdl"));
    }

    @Bean
    SimpleXsdSchema moviesTypes() {
        return new SimpleXsdSchema(new ClassPathResource("wsdl/movies.xsd"));
    }
}
