package ru.otp.fileservice.service;

import java.time.LocalDate;

/**
 * Стратегия формирования ключей (objectName) для объектов в хранилище.
 */
public interface ObjectKeyStrategy {

    /**
     * Путь с датой: subfolder/yyyy-MM-dd/id.
     */
    String buildDated(String subfolder, String id, LocalDate date);

    /**
     * Старый путь без даты: subfolder/id.
     */
    String buildLegacy(String subfolder, String id);
}