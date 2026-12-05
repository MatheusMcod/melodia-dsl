package melodia.fonte;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Texto de um programa Melodia e o nome de onde ele veio (arquivo ou teste). */
public final class CodigoFonte {

    private final String nome;
    private final String texto;
    private final List<String> linhas;

    public CodigoFonte(String nome, String texto) {
        this.nome = nome;
        this.texto = texto;
        this.linhas = texto.lines().toList();
    }

    public static CodigoFonte deArquivo(Path caminho) throws IOException {
        return new CodigoFonte(caminho.toString(), Files.readString(caminho, StandardCharsets.UTF_8));
    }

    public static CodigoFonte deTexto(String texto) {
        return new CodigoFonte("<texto>", texto);
    }

    public String nome() {
        return nome;
    }

    public String texto() {
        return texto;
    }

    /** Linha {@code numero} (começando em 1), ou {@code null} se não existir. */
    public String linha(int numero) {
        return numero >= 1 && numero <= linhas.size() ? linhas.get(numero - 1) : null;
    }
}
