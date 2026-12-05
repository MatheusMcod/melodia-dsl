package melodia.musica;

/**
 * Conversões de notas musicais. Internamente uma nota é o seu número MIDI:
 * C4 (dó central) = 60, A4 (lá 440 Hz) = 69, e cada semitom soma 1.
 */
public final class Nota {

    /** C0. */
    public static final int MIDI_MINIMO = 12;
    /** B8. */
    public static final int MIDI_MAXIMO = 119;

    private static final String[] NOMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};

    private Nota() {
    }

    /** Converte o texto de uma nota ({@code C4}, {@code F#3}, {@code Bb2}) para o número MIDI. */
    public static int midi(String texto) {
        int semitom = switch (texto.charAt(0)) {
            case 'C' -> 0;
            case 'D' -> 2;
            case 'E' -> 4;
            case 'F' -> 5;
            case 'G' -> 7;
            case 'A' -> 9;
            case 'B' -> 11;
            default -> throw new IllegalArgumentException("nota inválida: " + texto);
        };
        int i = 1;
        if (texto.charAt(i) == '#') {
            semitom++;
            i++;
        } else if (texto.charAt(i) == 'b') {
            semitom--;
            i++;
        }
        int oitava = texto.charAt(i) - '0';
        return (oitava + 1) * 12 + semitom;
    }

    public static boolean naFaixa(int midi) {
        return midi >= MIDI_MINIMO && midi <= MIDI_MAXIMO;
    }

    /** Nome da nota com sustenido: 61 vira {@code C#4}. */
    public static String nome(int midi) {
        return NOMES[Math.floorMod(midi, 12)] + (Math.floorDiv(midi, 12) - 1);
    }

    /** Frequência em Hz na afinação padrão (A4 = 440 Hz). */
    public static double frequencia(int midi) {
        return 440.0 * Math.pow(2, (midi - 69) / 12.0);
    }
}
