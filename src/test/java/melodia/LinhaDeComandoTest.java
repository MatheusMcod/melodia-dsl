package melodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Testa o programa de ponta a ponta pela linha de comando (códigos de saída e arquivos gerados). */
class LinhaDeComandoTest {

    @TempDir
    Path pasta;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int rodar(String... args) {
        return Main.executar(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    private Path programa(String codigo) throws IOException {
        Path arquivo = pasta.resolve("musica.mel");
        Files.writeString(arquivo, codigo, StandardCharsets.UTF_8);
        return arquivo;
    }

    private String saida() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String erros() {
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void programaValidoGeraWavComONomeDoPrograma() throws IOException {
        Path arquivo = programa("tocar C4, 1;\nmostrar \"oi\";");
        assertEquals(Main.SUCESSO, rodar(arquivo.toString()));
        assertTrue(Files.size(pasta.resolve("musica.wav")) > 44);
        assertTrue(saida().contains("oi"));
        assertTrue(saida().contains("Música gerada em"));
    }

    @Test
    void opcaoOEscolheOArquivoDeSaida() throws IOException {
        Path wav = pasta.resolve("outro nome.wav");
        assertEquals(Main.SUCESSO, rodar(programa("tocar C4, 1;").toString(), "-o", wav.toString()));
        assertTrue(Files.exists(wav));
    }

    @Test
    void erroDeCompilacaoSaiComCodigo1ENaoGeraAudio() throws IOException {
        assertEquals(Main.ERRO_COMPILACAO, rodar(programa("tocar C4 @ 1;").toString()));
        assertTrue(erros().contains("erro léxico [linha 1, coluna 10]"), erros());
        assertTrue(Files.notExists(pasta.resolve("musica.wav")));
    }

    @Test
    void erroDeExecucaoSaiComCodigo2() throws IOException {
        assertEquals(Main.ERRO_EXECUCAO, rodar(programa("nota n = B8;\ntocar n + 1, 1;").toString()));
        assertTrue(erros().contains("erro de execução [linha 2"), erros());
    }

    @Test
    void checkNaoExecuta() throws IOException {
        assertEquals(Main.SUCESSO, rodar(programa("tocar C4, 1;\nmostrar \"oi\";").toString(), "--check"));
        assertTrue(saida().contains("Programa válido"));
        assertTrue(!saida().contains("oi\n"));
        assertTrue(Files.notExists(pasta.resolve("musica.wav")));
    }

    @Test
    void tokensEAst() throws IOException {
        Path arquivo = programa("tocar C4, 1;");
        assertEquals(Main.SUCESSO, rodar(arquivo.toString(), "--tokens"));
        assertTrue(saida().contains("TOCAR"));
        assertEquals(Main.SUCESSO, rodar(arquivo.toString(), "--ast"));
        assertTrue(saida().contains("└── Tocar"));
    }

    @Test
    void arquivoInexistenteEOpcaoInvalida() {
        assertEquals(Main.ERRO_ARQUIVO, rodar(pasta.resolve("nao_existe.mel").toString()));
        assertEquals(Main.USO_INCORRETO, rodar("--qualquer"));
        assertEquals(Main.USO_INCORRETO, rodar());
    }
}
