/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : Formats.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : How the desktop client writes money, dates and times, the
 *               same way as the CLI (pounds with two decimals, local time
 *               to the minute).
 *  Design ref : TRD 13, 13a
 *  Traces to  : FR10, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Display formats shared by the views. */
public final class Formats {

    /** Shown when a value is missing. */
    public static final String NONE = "-";

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Formats() {
        // static helpers only
    }

    /**
     * @param amount amount in pounds, may be {@code null}
     * @return for example {@code £320.00}, or {@value #NONE}
     */
    public static String money(BigDecimal amount) {
        return amount == null ? NONE : "£" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * @param timestamp instant, may be {@code null}
     * @param zone      zone to show it in
     * @return for example {@code 2026-12-02 10:30}, or {@value #NONE}
     */
    public static String dateTime(Instant timestamp, ZoneId zone) {
        return timestamp == null ? NONE : DATE_TIME.format(timestamp.atZone(zone));
    }
}
