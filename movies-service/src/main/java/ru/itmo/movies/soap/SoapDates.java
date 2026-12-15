package ru.itmo.movies.soap;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

public final class SoapDates {
    private SoapDates() {}

    public static String format(OffsetDateTime value) {
        return value == null ? null : DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value);
    }
}
