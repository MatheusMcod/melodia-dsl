package melodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import melodia.audio.SaidaAudio;
import melodia.audio.Sintetizador;
import melodia.execucao.Interpretador;
import melodia.execucao.Partitura;
import melodia.fonte.CodigoFonte;

class AudioTest {

    private static final int TAXA = Sintetizador.TAXA_DE_AMOSTRAGEM;

    private static float[] sintetizar(String codigo) {
        var resultado = Compilador.compilar(CodigoFonte.deTexto(codigo));
        assertTrue(!resultado.temErros(), () -> resultado.diagnosticos().toString());
        Partitura partitura = new Interpretador(new PrintStream(new ByteArrayOutputStream()))
                .executar(resultado.programa());
        return new Sintetizador().sintetizar(partitura);
    }

    private static float pico(float[] audio, int de, int ate) {
        float pico = 0;
        for (int i = de; i < ate; i++) {
            pico = Math.max(pico, Math.abs(audio[i]));
        }
        return pico;
    }

    @Test
    void tamanhoDoAudioAcompanhaADuracao() {
        float[] audio = sintetizar("bpm 60;\ntocar C4, 2;");
        int esperado = (int) Math.ceil((2.0 + 0.08) * TAXA);
        assertEquals(esperado, audio.length);
    }

    @Test
    void frequenciaDaNotaEstaCerta() {
        float[] audio = sintetizar("bpm 60;\ninstrumento \"seno\";\ntocar A4, 1;");
        // Conta quantas vezes a onda cruza o zero subindo, no meio segundo do meio da nota: A4 = 440 Hz.
        int de = TAXA / 4;
        int ate = de + TAXA / 2;
        int subidas = 0;
        for (int i = de + 1; i < ate; i++) {
            if (audio[i - 1] < 0 && audio[i] >= 0) {
                subidas++;
            }
        }
        assertTrue(Math.abs(subidas - 220) <= 1, "ciclos em 0,5 s: " + subidas);
    }

    @Test
    void pausaGeraSilencio() {
        float[] audio = sintetizar("bpm 60;\npausa 1;\ntocar C4, 1;");
        assertEquals(0f, pico(audio, 0, TAXA - 1));
        assertTrue(pico(audio, TAXA + TAXA / 10, 2 * TAXA - 1) > 0.1f);
    }

    @Test
    void acordeNoVolumeMaximoNaoSatura() {
        float[] audio = sintetizar("volume 1;\ninstrumento \"quadrada\";\nacorde [C4, E4, G4, C5, E5, G5], 1;");
        float pico = pico(audio, 0, audio.length);
        assertTrue(pico <= 0.99f + 1e-6, "pico: " + pico);
    }

    @Test
    void volumeMaiorDaSomMaisForte() {
        float baixo = pico(sintetizar("instrumento \"seno\";\nvolume 0.2;\ntocar C4, 1;"), 0, TAXA / 2);
        float alto = pico(sintetizar("instrumento \"seno\";\nvolume 0.8;\ntocar C4, 1;"), 0, TAXA / 2);
        assertEquals(4.0, alto / baixo, 0.05);
    }

    @Test
    void todosOsTimbresGeramSom() {
        for (String timbre : new String[] {"seno", "quadrada", "triangular", "serra", "piano", "orgao"}) {
            float[] audio = sintetizar("instrumento \"" + timbre + "\";\ntocar C4, 1;");
            assertTrue(pico(audio, 0, audio.length) > 0.05f, timbre);
        }
    }

    @Test
    void gravaUmWavValido(@TempDir Path pasta) throws Exception {
        float[] audio = sintetizar("bpm 120;\ntocar C4, 1;\ntocar E4, 1;");
        Path wav = pasta.resolve("teste.wav");
        SaidaAudio.gravarWav(audio, wav);

        byte[] inicio = Files.readAllBytes(wav);
        assertEquals("RIFF", new String(inicio, 0, 4, "US-ASCII"));
        assertEquals("WAVE", new String(inicio, 8, 4, "US-ASCII"));

        AudioFileFormat formato = AudioSystem.getAudioFileFormat(wav.toFile());
        assertEquals(AudioFileFormat.Type.WAVE, formato.getType());
        assertEquals(TAXA, formato.getFormat().getSampleRate(), 0.1);
        assertEquals(16, formato.getFormat().getSampleSizeInBits());
        assertEquals(audio.length, formato.getFrameLength());
    }
}
