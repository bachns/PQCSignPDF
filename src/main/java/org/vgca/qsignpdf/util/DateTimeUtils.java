package org.vgca.qsignpdf.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;

public final class DateTimeUtils {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private DateTimeUtils() {
        throw new AssertionError("Utility class cannot be instantiated");
    }

    public static String toString(Calendar calendar) {
        if (calendar == null) {
            return null;
        }
        return toString(calendar.toInstant());
    }

    public static String toString(Instant instant) {
        if (instant == null) {
            return null;
        }
        LocalDateTime dateTime = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
        return dateTime.format(FORMATTER);
    }
}
