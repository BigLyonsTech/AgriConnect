package com.agriconnect.common.validation;

import java.time.LocalDate;

/** Date checks shared by the services. Failures become a 400 with the message given here. */
public final class DateRules {

    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    private static final int MAX_YEARS_AHEAD = 50;

    private DateRules() {
    }

    /** For things that already happened, such as an expense or a harvest. */
    public static void requireNotFuture(LocalDate date, String label) {
        requirePlausible(date, label);
        // One day of slack: the user's timezone can be ahead of the server's.
        if (date != null && date.isAfter(LocalDate.now().plusDays(1))) {
            throw new IllegalArgumentException(label + " cannot be in the future");
        }
    }

    /** Catches typos such as the year 0202 or 9999 in dates that may lie ahead. Null is allowed. */
    public static void requirePlausible(LocalDate date, String label) {
        if (date != null && (date.isBefore(EARLIEST) || date.isAfter(LocalDate.now().plusYears(MAX_YEARS_AHEAD)))) {
            throw new IllegalArgumentException(label + " is not a realistic date");
        }
    }
}
