%dw 2.0
import fail from dw::Runtime
ns soap http://schemas.xmlsoap.org/soap/envelope/
ns m urn:soa:movies:v1

fun toXml(value) =
    value match {
        case obj is Object -> obj mapObject ((entry, name) -> { m#"$(name as String)": toXml(entry) })
        case arr is Array -> { (arr map ((item) -> {m#item: toXml(item)})) }
        else -> value
    }

fun soapRequest(route, body) = {
    soap#Envelope: {
        soap#Body: {
            m#"$(route.operation ++ "Request")": toXml(
                ((route.params default {}) filterObject ((value) -> value != null)) ++
                (if (route.bodyField == "operation") body
                 else if (route.bodyField != null) { (route.bodyField): body }
                 else {}))
        }
    }
}

fun nullableNumber(value) = if (value == null) null else value as Number

fun coordinatesToJson(coordinates) = {
    x: coordinates.m#x as Number,
    y: coordinates.m#y as Number
}

fun locationToJson(location) = {
    x: location.m#x as Number,
    y: location.m#y as Number,
    z: location.m#z as Number
}

fun screenwriterToJson(screenwriter) = {
    name: screenwriter.m#name as String,
    height: screenwriter.m#height as Number,
    eyeColor: screenwriter.m#eyeColor as String,
    (hairColor: screenwriter.m#hairColor) if (screenwriter.m#hairColor?),
    nationality: screenwriter.m#nationality as String,
    location: locationToJson(screenwriter.m#location)
}

fun movieToJson(movie) = {
    id: movie.m#id as Number,
    name: movie.m#name as String,
    coordinates: coordinatesToJson(movie.m#coordinates),
    creationDate: movie.m#creationDate as String,
    oscarsCount: movie.m#oscarsCount as Number,
    (budget: nullableNumber(movie.m#budget)) if (movie.m#budget?),
    genre: movie.m#genre as String,
    mpaaRating: movie.m#mpaaRating as String,
    (screenwriter: if (movie.m#screenwriter == null) null else screenwriterToJson(movie.m#screenwriter))
        if (movie.m#screenwriter?)
}

fun pageToJson(page) = {
    page: page.m#page as Number,
    size: page.m#size as Number,
    totalElements: page.m#totalElements as Number,
    totalPages: page.m#totalPages as Number,
    content: (page.m#content.*m#item default []) map movieToJson($)
}

fun operationResultToJson(result) = {
    jobId: result.m#jobId as String,
    status: result.m#status as String,
    (updatedCount: nullableNumber(result.m#updatedCount)) if (result.m#updatedCount?),
    (errorCode: result.m#errorCode) if (result.m#errorCode?),
    (errorMessage: result.m#errorMessage) if (result.m#errorMessage?),
    retryable: result.m#retryable as Boolean
}

fun faultToJson(fault) = {
    timestamp: fault.m#timestamp as String,
    status: fault.m#status as Number,
    (code: fault.m#code) if (fault.m#code?),
    message: fault.m#message as String,
    (details: if (fault.m#details == null) null
        else (fault.m#details.*m#item default []) map ((detail) -> {
            field: detail.m#field as String,
            message: detail.m#message as String
        })) if (fault.m#details?)
}

fun resultToJson(operation, result) =
    operation match {
        case "CreateMovie" -> movieToJson(result)
        case "GetMovie" -> movieToJson(result)
        case "UpdateMovie" -> movieToJson(result)
        case "FilterMovies" -> pageToJson(result)
        case "GetAverageBudget" -> {averageBudget: result.m#averageBudget as Number}
        case "GetTotalOscars" -> {totalOscars: result.m#totalOscars as String}
        case "DeleteByMpaaRating" -> {deletedCount: result.m#deletedCount as Number}
        case "ExecuteOperation" -> operationResultToJson(result)
        else -> fail("Unsupported SOAP response: " ++ operation)
    }

fun restResponse(route, message) = do {
    var body = message.soap#Envelope.soap#Body
    var fault = body.soap#Fault.detail.m#MoviesFault
    var response = body[(route.operation ++ "Response")]
    ---
    if (fault != null) {status: fault.m#status as Number, body: faultToJson(fault)}
    else if (route.status == 204 and ((keysOf(body) map ($ as String)) contains (route.operation ++ "Response")))
        {status: 204, body: null}
    else if (response.m#result != null)
        {status: route.status, body: resultToJson(route.operation, response.m#result)}
    else {status: 502, body: restError(502, null, "Некорректный ответ SOAP-сервиса")}
}

fun restError(status, code, message) =
    {timestamp: now(), status: status, code: code, message: message, details: null}
