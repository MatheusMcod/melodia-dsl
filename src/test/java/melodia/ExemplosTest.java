package melodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import melodia.audio.Sintetizador;
import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.execucao.ErroExecucao;
import melodia.execucao.Interpretador;
import melodia.execucao.Partitura;
import melodia.fonte.CodigoFonte;

/**
 * Roda todos os programas de {@code exemplos/}. Os válidos precisam compilar sem erros nem avisos,
 * executar e gerar áudio. Cada inválido declara na primeira linha o erro esperado, por exemplo
 * {@code // espera: semantico linha 4}, e o teste confere a fase e a linha do primeiro erro.
 */
class ExemplosTest {

    private static final Pattern ESPERA =
            Pattern.compile("// espera: (lexico|sintatico|semantico|execucao) linha (\\d+)");

    static Stream<Path> validos() throws IOException {
        return listar("exemplos/validos");
    }

    static Stream<Path> invalidos() throws IOException {
        return listar("exemplos/invalidos");
    }

    private static Stream<Path> listar(String pasta) throws IOException {
        List<Path> arquivos;
        try (Stream<Path> s = Files.list(Path.of(pasta))) {
            arquivos = s.filter(p -> p.toString().endsWith(".mel")).sorted().toList();
        }
        assertFalse(arquivos.isEmpty(), "nenhum exemplo em " + pasta);
        return arquivos.stream();
    }

    private static PrintStream descartar() {
        return new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validos")
    void exemploValidoCompilaExecutaEGeraAudio(Path arquivo) throws IOException {
        var resultado = Compilador.compilar(CodigoFonte.deArquivo(arquivo));
        assertEquals(List.of(), resultado.diagnosticos(), "não deveria ter erros nem avisos");

        Partitura partitura = new Interpretador(descartar()).executar(resultado.programa());
        assertFalse(partitura.eventos().isEmpty(), "o exemplo deveria tocar alguma coisa");

        float[] audio = new Sintetizador().sintetizar(partitura);
        assertTrue(audio.length > Sintetizador.TAXA_DE_AMOSTRAGEM, "o áudio deveria ter mais de 1 segundo");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidos")
    void exemploInvalidoFalhaNaFaseENaLinhaAnotadas(Path arquivo) throws IOException {
        CodigoFonte fonte = CodigoFonte.deArquivo(arquivo);
        Matcher espera = ESPERA.matcher(fonte.linha(1).strip());
        assertTrue(espera.matches(), "a primeira linha deve ser: // espera: <fase> linha <n>");
        Fase fase = switch (espera.group(1)) {
            case "lexico" -> Fase.LEXICO;
            case "sintatico" -> Fase.SINTATICO;
            case "semantico" -> Fase.SEMANTICO;
            default -> Fase.EXECUCAO;
        };
        int linha = Integer.parseInt(espera.group(2));

        var resultado = Compilador.compilar(fonte);
        Diagnostico primeiroErro;
        if (resultado.temErros()) {
            primeiroErro = resultado.diagnosticos().stream().filter(Diagnostico::ehErro).findFirst().orElseThrow();
        } else {
            try {
                new Interpretador(descartar()).executar(resultado.programa());
                fail("o programa deveria falhar, mas executou até o fim");
                return;
            } catch (ErroExecucao e) {
                primeiroErro = e.comoDiagnostico();
            }
        }
        assertEquals(fase, primeiroErro.fase(), primeiroErro.toString());
        assertEquals(linha, primeiroErro.linha(), primeiroErro.toString());
    }
}
