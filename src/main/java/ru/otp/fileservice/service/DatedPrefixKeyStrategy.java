package ru.otp.fileservice.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class DatedPrefixKeyStrategy implements ObjectKeyStrategy {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public String buildDated(String subfolder, String id, LocalDate date) {
        String datePrefix = date.format(DATE_FMT);
        return subfolder + "/" + datePrefix + "/" + id;
    }

    @Override
    public String buildLegacy(String subfolder, String id) {
        return subfolder + "/" + id;
    }
}