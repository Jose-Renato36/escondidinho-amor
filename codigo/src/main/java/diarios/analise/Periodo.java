package diarios.analise;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NavigableMap;
import java.util.TreeMap;

/** Um intervalo de datas (um dia, uma semana de segunda a domingo ou um mes). */
public final class Periodo {

    public enum Tipo { TUDO, DIA, SEMANA, MES }

    private final String de;
    private final String ate;
    private final String rotulo;

    private Periodo(String de, String ate, String rotulo) {
        this.de = de;
        this.ate = ate;
        this.rotulo = rotulo;
    }

    public static Periodo tudo() {
        return new Periodo("0000-00-00", "9999-99-99", "Todo o período");
    }

    /**
     * So os periodos em que existe algum diario, do mais recente para o mais antigo: assim
     * ninguem escolhe uma semana e encontra a tela vazia.
     */
    public static List<Periodo> disponiveis(Tipo tipo, Iterable<String> datas) {
        NavigableMap<String, Periodo> porInicio = new TreeMap<>();
        for (String data : datas) {
            LocalDate dia;
            try {
                dia = LocalDate.parse(data);
            } catch (DateTimeParseException e) {
                continue; // arquivo sem data no nome
            }
            Periodo p = switch (tipo) {
                case DIA -> new Periodo(data, data, Rotulos.data(data));
                case SEMANA -> semanaDe(dia);
                case MES -> mesDe(dia);
                case TUDO -> tudo();
            };
            porInicio.put(p.de, p);
        }
        return new ArrayList<>(porInicio.descendingMap().values());
    }

    private static Periodo semanaDe(LocalDate dia) {
        LocalDate segunda = dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        String de = segunda.toString();
        String ate = segunda.plusDays(6).toString();
        return new Periodo(de, ate, "Semana de " + Rotulos.data(de).substring(0, 5) + " a " + Rotulos.data(ate));
    }

    private static Periodo mesDe(LocalDate dia) {
        String mes = dia.getMonth().getDisplayName(TextStyle.FULL, Locale.forLanguageTag("pt-BR"));
        return new Periodo(dia.withDayOfMonth(1).toString(), dia.withDayOfMonth(dia.lengthOfMonth()).toString(),
                Character.toUpperCase(mes.charAt(0)) + mes.substring(1) + " de " + dia.getYear());
    }

    public boolean contem(String data) {
        return data.compareTo(de) >= 0 && data.compareTo(ate) <= 0;
    }

    public String getDe()     { return de; }
    public String getAte()    { return ate; }
    public String getRotulo() { return rotulo; }

    @Override
    public boolean equals(Object outro) {
        return outro instanceof Periodo && de.equals(((Periodo) outro).de) && ate.equals(((Periodo) outro).ate);
    }

    @Override
    public int hashCode() {
        return (de + ate).hashCode();
    }

    @Override
    public String toString() {
        return rotulo;
    }
}
