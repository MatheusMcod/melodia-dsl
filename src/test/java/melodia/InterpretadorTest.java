package melodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import melodia.erros.Diagnostico;
import melodia.execucao.ErroExecucao;
import melodia.execucao.EventoSom;
import melodia.execucao.Interpretador;
import melodia.execucao.Partitura;
import melodia.fonte.CodigoFonte;
import melodia.musica.Timbre;

class InterpretadorTest {

    private record Execucao(Partitura partitura, String saida) {
    }

    private static Execucao executar(String codigo) {
        var resultado = Compilador.compilar(CodigoFonte.deTexto(codigo));
        List<Diagnostico> erros = resultado.diagnosticos().stream().filter(Diagnostico::ehErro).toList();
        assertTrue(erros.isEmpty(), () -> "o programa de teste tem erros: " + erros);
        var bytes = new ByteArrayOutputStream();
        var saida = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        Partitura partitura = new Interpretador(saida).executar(resultado.programa());
        return new Execucao(partitura, bytes.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"));
    }

    private static String saida(String codigo) {
        return executar(codigo).saida();
    }

    private static List<EventoSom> sons(String codigo) {
        return executar(codigo).partitura().eventos();
    }

    private static ErroExecucao erro(String codigo) {
        return assertThrows(ErroExecucao.class, () -> executar(codigo));
    }

    // ------------------------------------------------------------- tempo e comandos musicais

    @Test
    void duracaoEmTemposViraSegundosPeloBpm() {
        List<EventoSom> sons = sons("bpm 120;\ntocar C4, 1;\ntocar D4, 2;");
        assertEquals(2, sons.size());
        assertEquals(0.0, sons.get(0).inicio(), 1e-9);
        assertEquals(0.5, sons.get(0).duracao(), 1e-9);
        assertEquals(0.5, sons.get(1).inicio(), 1e-9);
        assertEquals(1.0, sons.get(1).duracao(), 1e-9);
        assertEquals(List.of(62), sons.get(1).notas());
    }

    @Test
    void bpmPodeMudarNoMeioDaMusica() {
        List<EventoSom> sons = sons("bpm 60;\ntocar C4, 1;\nbpm 120;\ntocar C4, 1;");
        assertEquals(1.0, sons.get(0).duracao(), 1e-9);
        assertEquals(0.5, sons.get(1).duracao(), 1e-9);
    }

    @Test
    void pausaAvancaOTempoSemGerarSom() {
        Execucao e = executar("bpm 60;\ntocar C4, 1;\npausa 2;\ntocar E4, 1;\npausa 1;");
        assertEquals(2, e.partitura().eventos().size());
        assertEquals(3.0, e.partitura().eventos().get(1).inicio(), 1e-9);
        assertEquals(5.0, e.partitura().duracaoTotal(), 1e-9);
    }

    @Test
    void acordeTocaNotasJuntas() {
        assertEquals(List.of(60, 64, 67), sons("acorde [C4, E4, G4], 2;").get(0).notas());
    }

    @Test
    void instrumentoEVolumeFicamRegistradosNosSons() {
        List<EventoSom> sons = sons("tocar C4, 1;\ninstrumento \"orgao\";\nvolume 0.3;\ntocar C4, 1;");
        assertEquals(Timbre.PIANO, sons.get(0).timbre());
        assertEquals(0.8, sons.get(0).volume(), 1e-9);
        assertEquals(Timbre.ORGAO, sons.get(1).timbre());
        assertEquals(0.3, sons.get(1).volume(), 1e-9);
    }

    @Test
    void escalaComWhileEIfTransporNotas() {
        List<EventoSom> sons = sons("""
                nota atual = C4;
                int grau = 0;
                while grau < 8 {
                    tocar atual, 1;
                    if grau == 2 || grau == 6 {
                        atual = atual + 1;
                    } else {
                        atual = atual + 2;
                    }
                    grau = grau + 1;
                }
                """);
        assertEquals(List.of(60, 62, 64, 65, 67, 69, 71, 72),
                sons.stream().map(s -> s.notas().get(0)).toList());
    }

    @Test
    void repetirExecutaOBlocoNVezes() {
        assertEquals(6, sons("repetir 3 { tocar C4, 0.5; tocar G4, 0.5; }").size());
    }

    // ------------------------------------------------------------- valores e expressões

    @Test
    void divisaoEntreIntsDescartaADecimal() {
        assertEquals("3 3.5 1\n", saida("mostrar 7 / 2, \" \", 7 / 2.0, \" \", 7 % 2;"));
    }

    @Test
    void floatRecebeIntComoReal() {
        assertEquals("2.0\n", saida("float f = 2;\nmostrar f;"));
    }

    @Test
    void floatsSaoMostradosSemLixoDeArredondamento() {
        assertEquals("0.3\n", saida("mostrar 0.1 + 0.2;"));
    }

    @Test
    void aritmeticaDeNotas() {
        assertEquals("G4 7 A#4\n", saida("mostrar C4 + 7, \" \", G4 - C4, \" \", Bb4;"));
    }

    @Test
    void mostrarComparacoesEConcatenacao() {
        assertEquals("verdadeiro falso dó ré\n",
                saida("mostrar 1 < 2, \" \", C4 > D4, \" \", \"dó\" + \" ré\";"));
    }

    @Test
    void escoposDosBlocos() {
        assertEquals("5\n1\n", saida("int x = 1;\nif x > 0 { int x = 5; mostrar x; }\nmostrar x;"));
    }

    @Test
    void atribuicaoEmBlocoAlteraVariavelExterna() {
        assertEquals("3\n", saida("int total = 0;\nrepetir 3 { total = total + 1; }\nmostrar total;"));
    }

    @Test
    void eLogicoTemCurtoCircuito() {
        assertEquals("ok\n", saida("int zero = 0;\nif zero > 0 && 10 / zero > 1 { mostrar \"nunca\"; }\nmostrar \"ok\";"));
    }

    // ------------------------------------------------------------- erros de execução

    @Test
    void notaCalculadaForaDaFaixa() {
        ErroExecucao e = erro("nota n = B8;\ntocar n + 1, 1;");
        assertEquals(2, e.pos().linha());
        assertTrue(e.getMessage().contains("C9"), e.getMessage());
    }

    @Test
    void divisaoPorZeroCalculada() {
        ErroExecucao e = erro("int z = 0;\nint a = 4 / z;\nmostrar a;");
        assertEquals("divisão por zero", e.getMessage());
        assertEquals(2, e.pos().linha());
    }

    @Test
    void lacoInfinitoEhInterrompido() {
        ErroExecucao e = erro("int x = 0;\nwhile x >= 0 {\n    x = x * 1;\n}");
        assertTrue(e.getMessage().contains("laço infinito"), e.getMessage());
        assertEquals(2, e.pos().linha());
    }

    @Test
    void musicaLongaDemais() {
        assertTrue(erro("repetir 2000 { tocar C4, 1; }").getMessage().contains("10 minutos"));
    }

    @Test
    void valoresCalculadosForaDaFaixa() {
        assertTrue(erro("int b = 10;\nbpm b;").getMessage().contains("o bpm precisa estar entre 20 e 400"));
        assertTrue(erro("float d = 0;\ntocar C4, d;").getMessage().contains("maior que zero"));
        assertTrue(erro("string i = \"violino\";\ninstrumento i;").getMessage().contains("violino"));
        assertTrue(erro("int n = 0 - 1;\nrepetir n { pausa 1; }").getMessage().contains("-1"));
    }

    @Test
    void estouroDeInt() {
        assertTrue(erro("int x = 2147483647;\nx = x + 1;\nmostrar x;").getMessage().contains("estouro"));
    }
}
