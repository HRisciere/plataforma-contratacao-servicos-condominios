package br.edu.faesa.condominio.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatação em português usada nas mensagens e notificações. */
public final class Formatos {

    public static final Locale PT_BR = Locale.of("pt", "BR");
    public static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    public static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private Formatos() {
    }

    public static String data(LocalDate d) {
        return d == null ? "" : d.format(DATA);
    }

    public static String hora(LocalTime t) {
        return t == null ? "" : t.format(HORA);
    }

    public static String moeda(BigDecimal valor) {
        return valor == null ? "" : NumberFormat.getCurrencyInstance(PT_BR).format(valor).replace(' ', ' ');
    }

    /** Ex.: "19/10/2026, das 08:00 às 12:00" ou "19/10 a 23/10/2026, das 08:00 às 17:00". */
    public static String periodo(LocalDate inicio, LocalDate fim, LocalTime horaInicio, LocalTime horaFim) {
        String dias = inicio.equals(fim) ? data(inicio) : inicio.format(DIA_MES) + " a " + data(fim);
        return dias + ", das " + hora(horaInicio) + " às " + hora(horaFim);
    }
}
