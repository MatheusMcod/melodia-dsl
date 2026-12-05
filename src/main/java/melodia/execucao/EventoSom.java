package melodia.execucao;

import java.util.List;

import melodia.musica.Timbre;

/**
 * Um som da partitura: uma ou mais notas (acorde) tocadas juntas.
 *
 * @param inicio  instante em que começa, em segundos
 * @param duracao quanto dura, em segundos (já convertido pelo bpm do momento)
 * @param notas   números MIDI das notas
 * @param linha   linha do programa que gerou o som
 */
public record EventoSom(double inicio, double duracao, List<Integer> notas, Timbre timbre, double volume,
        int linha) {
}
