package melodia.execucao;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import melodia.musica.Nota;

/**
 * Resultado da execução: todos os sons em ordem de tempo e a duração total (que inclui pausas
 * no fim). É a representação intermediária entre o interpretador e o sintetizador de áudio.
 */
public record Partitura(List<EventoSom> eventos, double duracaoTotal) {

    /** Tabela legível dos eventos (opção --partitura). */
    public String descrever() {
        var sb = new StringBuilder();
        sb.append("  início   duração  instrumento  volume  notas              linha\n");
        for (EventoSom e : eventos) {
            String notas = e.notas().stream().map(Nota::nome).collect(Collectors.joining(" "));
            sb.append(String.format(Locale.ROOT, "%7.3fs %8.3fs  %-11s  %6.2f  %-17s  %5d",
                    e.inicio(), e.duracao(), e.timbre().nome(), e.volume(), notas, e.linha())).append('\n');
        }
        sb.append(String.format(Locale.ROOT, "%d sons, duração total %.2f s", eventos.size(), duracaoTotal))
                .append('\n');
        return sb.toString();
    }
}
