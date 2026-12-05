package melodia.audio;

import melodia.execucao.EventoSom;
import melodia.execucao.Partitura;
import melodia.musica.Nota;
import melodia.musica.Timbre;

/**
 * Transforma uma {@link Partitura} em amostras de áudio (síntese aditiva simples).
 *
 * <p>Cada nota vira uma onda na frequência da nota, multiplicada por um envelope (subida rápida
 * no início e descida suave no fim, para não dar estalos). As notas que soam ao mesmo tempo são
 * somadas e, se a soma passar do limite, o áudio inteiro é reduzido para não saturar.
 */
public final class Sintetizador {

    public static final int TAXA_DE_AMOSTRAGEM = 44_100;
    /** Tempo de subida do volume no começo de cada nota, em segundos. */
    static final double ATAQUE = 0.005;
    /** Tempo que a nota leva para silenciar depois de terminar, em segundos. */
    static final double SOLTURA = 0.08;
    /** Amplitude de uma nota com volume 1 (deixa folga para várias notas juntas). */
    private static final double AMPLITUDE = 0.5;

    public float[] sintetizar(Partitura partitura) {
        int total = (int) Math.ceil((partitura.duracaoTotal() + SOLTURA) * TAXA_DE_AMOSTRAGEM);
        float[] audio = new float[Math.max(total, 1)];
        for (EventoSom evento : partitura.eventos()) {
            double amplitude = AMPLITUDE * evento.volume() / Math.sqrt(evento.notas().size());
            int inicio = (int) Math.round(evento.inicio() * TAXA_DE_AMOSTRAGEM);
            for (int midi : evento.notas()) {
                somarNota(audio, inicio, evento.duracao(), Nota.frequencia(midi), evento.timbre(), amplitude);
            }
        }
        normalizar(audio);
        return audio;
    }

    private static void somarNota(float[] audio, int inicio, double duracao, double frequencia, Timbre timbre,
            double amplitude) {
        int amostras = (int) Math.ceil((duracao + SOLTURA) * TAXA_DE_AMOSTRAGEM);
        for (int i = 0; i < amostras && inicio + i < audio.length; i++) {
            double t = (double) i / TAXA_DE_AMOSTRAGEM;
            audio[inicio + i] += (float) (amplitude * envelope(t, duracao) * onda(timbre, frequencia * t, t));
        }
    }

    /** Volume da nota no instante {@code t}: sobe em ATAQUE, fica estável e desce em SOLTURA após o fim. */
    static double envelope(double t, double duracao) {
        if (t < ATAQUE) {
            return t / ATAQUE;
        }
        if (t < duracao) {
            return 1;
        }
        return Math.max(0, 1 - (t - duracao) / SOLTURA);
    }

    /**
     * Forma de onda de cada timbre.
     *
     * @param ciclos quantos ciclos da onda já passaram (frequência × tempo)
     * @param t      tempo desde o início da nota, para timbres que mudam com o tempo
     */
    static double onda(Timbre timbre, double ciclos, double t) {
        double fase = ciclos - Math.floor(ciclos);
        double angulo = 2 * Math.PI * fase;
        return switch (timbre) {
            case SENO -> Math.sin(angulo);
            case QUADRADA -> fase < 0.5 ? 0.5 : -0.5;
            case TRIANGULAR -> 1 - 4 * Math.abs(fase - 0.5);
            case SERRA -> 0.6 * (2 * fase - 1);
            // Harmônicos que somem com o tempo: som percussivo, parecido com corda martelada.
            case PIANO -> (Math.sin(angulo) + 0.5 * Math.sin(2 * angulo) + 0.25 * Math.sin(3 * angulo)
                    + 0.12 * Math.sin(4 * angulo)) / 1.87 * Math.exp(-2.5 * t);
            // Harmônicos constantes: som sustentado.
            case ORGAO -> (Math.sin(angulo) + 0.6 * Math.sin(2 * angulo) + 0.4 * Math.sin(3 * angulo)
                    + 0.25 * Math.sin(4 * angulo) + 0.15 * Math.sin(6 * angulo)) / 2.4;
        };
    }

    private static void normalizar(float[] audio) {
        float pico = 0;
        for (float a : audio) {
            pico = Math.max(pico, Math.abs(a));
        }
        if (pico > 0.99f) {
            float fator = 0.99f / pico;
            for (int i = 0; i < audio.length; i++) {
                audio[i] *= fator;
            }
        }
    }
}
