package ru.itmo.movies.soap;

import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import ru.itmo.movies.error.ApiException;
import ru.itmo.movies.error.ErrorCode;

@Component
class SoapPayloads {

    static final String NAMESPACE = "urn:soa:movies:v1";
    private static final Set<String> REQUEST_ARRAYS = Set.of("ids", "genres");

    private final ObjectMapper objectMapper;

    SoapPayloads(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    <T> T read(JsonNode value, Class<T> type) {
        try {
            return objectMapper.treeToValue(value, type);
        } catch (com.fasterxml.jackson.core.JsonProcessingException | IllegalArgumentException exception) {
            throw invalidRequest();
        }
    }

    ObjectNode read(Element request) {
        ObjectNode result = objectMapper.createObjectNode();
        for (Node node = request.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) {
                String name = child.getLocalName();
                if (!NAMESPACE.equals(child.getNamespaceURI()) || result.has(name)) {
                    throw invalidRequest();
                }
                result.set(name, readValue(child));
            }
        }
        return result;
    }

    Element response(String name, Object result) {
        Element response = element(name);
        if (result != null) {
            write(response, "result", objectMapper.valueToTree(result));
        }
        return response;
    }

    Element element(String name) {
        try {
            var document = DocumentBuilderFactory.newNSInstance().newDocumentBuilder().newDocument();
            return document.createElementNS(NAMESPACE, "m:" + name);
        } catch (ParserConfigurationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    void writeFields(Element parent, Object value) {
        JsonNode tree = objectMapper.valueToTree(value);
        tree.fields().forEachRemaining(field -> write(parent, field.getKey(), field.getValue()));
    }

    private JsonNode readValue(Element element) {
        String nil = element.getAttributeNS(XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI, "nil");
        if ("true".equals(nil) || "1".equals(nil)) {
            return objectMapper.nullNode();
        }
        if (REQUEST_ARRAYS.contains(element.getLocalName())) {
            var items = objectMapper.createArrayNode();
            for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node instanceof Element child) {
                    if (!NAMESPACE.equals(child.getNamespaceURI()) || !"item".equals(child.getLocalName())) {
                        throw invalidRequest();
                    }
                    items.add(readValue(child));
                }
            }
            return items;
        }
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element) {
                return read(element);
            }
        }
        if (Set.of("filter", "movie", "arguments", "coordinates", "screenwriter", "location")
                .contains(element.getLocalName())) {
            return objectMapper.createObjectNode();
        }
        return objectMapper.getNodeFactory().textNode(element.getTextContent());
    }

    private void write(Element parent, String name, JsonNode value) {
        var child = parent.getOwnerDocument().createElementNS(NAMESPACE, "m:" + name);
        parent.appendChild(child);
        if (value.isNull()) {
            child.setAttributeNS(XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI, "xsi:nil", "true");
        } else if (value.isArray()) {
            value.forEach(item -> write(child, "item", item));
        } else if (value.isObject()) {
            value.fields().forEachRemaining(field -> write(child, field.getKey(), field.getValue()));
        } else {
            child.setTextContent(value.asText());
        }
    }

    static ApiException invalidRequest() {
        return new ApiException(ErrorCode.INVALID_PARAMETER, "Некорректное тело или параметры запроса");
    }
}
