package melodia.audio;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/** Grava o áudio em WAV ou toca nas caixas de som, usando só o javax.sound do JDK. */
public final class SaidaAudio {

    /** PCM 16 bits, mono, 44,1 kHz, little-endian: o formato do WAV de CD (em mono). */
    public static final AudioFormat FORMATO = new AudioFormat(Sintetizador.TAXA_DE_AMOSTRAGEM, 16, 1, true, false);

    private SaidaAudio() {
    }

    public static void gravarWav(float[] audio, Path arquivo) throws IOException {
        byte[] pcm = paraPcm16(audio);
        try (var entrada = new AudioInputStream(new ByteArrayInputStream(pcm), FORMATO, audio.length)) {
            AudioSystem.write(entrada, AudioFileFormat.Type.WAVE, arquivo.toFile());
        }
    }

    public static void tocar(float[] audio) throws LineUnavailableException {
        byte[] pcm = paraPcm16(audio);
        try (SourceDataLine linha = AudioSystem.getSourceDataLine(FORMATO)) {
            linha.open(FORMATO);
            linha.start();
            linha.write(pcm, 0, pcm.length);
            linha.drain();
        }
    }

    static byte[] paraPcm16(float[] audio) {
        byte[] pcm = new byte[audio.length * 2];
        for (int i = 0; i < audio.length; i++) {
            float limitado = Math.max(-1f, Math.min(1f, audio[i]));
            short amostra = (short) Math.round(limitado * Short.MAX_VALUE);
            pcm[2 * i] = (byte) amostra;
            pcm[2 * i + 1] = (byte) (amostra >> 8);
        }
        return pcm;
    }
}
