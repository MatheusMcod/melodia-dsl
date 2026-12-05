package melodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import melodia.ast.Expr;
import melodia.ast.Expr.Binaria;
import melodia.ast.Expr.LitInteiro;
import melodia.ast.ImpressoraAst;
import melodia.ast.Instr;
import melodia.ast.Programa;
import melodia.ast.Tipo;
import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.fonte.CodigoFonte;
import melodia.fonte.Pos;

class SintaticoTest {

    private static Programa ast(String codigo) {
        var resultado = Compilador.compilar(CodigoFonte.deTexto(codigo));
        List<Diagnostico> erros = resultado.diagnosticos().stream().filter(Diagnostico::ehErro).toList();
        assertTrue(erros.stream().noneMatch(d -> d.fase() != Fase.SEMANTICO), () -> "erros inesperados: " + erros);
        assertNotNull(resultado.programa());
        return resultado.programa();
    }

    private static List<Diagnostico> erros(String codigo) {
        var diagnosticos = Compilador.compilar(CodigoFonte.deTexto(codigo)).diagnosticos();
        assertFalse(diagnosticos.isEmpty(), "deveria haver erro sintático");
        diagnosticos.forEach(d -> assertEquals(Fase.SINTATICO, d.fase()));
        return diagnosticos;
    }

    private static Expr valorDeclarado(String declaracao) {
        return ((Instr.Declaracao) ast(declaracao).instrucoes().get(0)).valor();
    }

    private static Expr semPos(Expr e) {
        Pos p = new Pos(0, 0, 0);
        return switch (e) {
            case Binaria b -> new Binaria(b.operador(), semPos(b.esquerda()), semPos(b.direita()), p);
            case Expr.Unaria u -> new Expr.Unaria(u.operador(), semPos(u.operando()), p);
            case LitInteiro i -> new LitInteiro(i.valor(), p);
            case Expr.Variavel v -> new Expr.Variavel(v.nome(), p);
            default -> e;
        };
    }

    private static Expr bin(String op, Expr a, Expr b) {
        return new Binaria(op, a, b, new Pos(0, 0, 0));
    }

    private static Expr num(int n) {
        return new LitInteiro(n, new Pos(0, 0, 0));
    }

    @Test
    void multiplicacaoTemPrecedenciaSobreSoma() {
        assertEquals(bin("+", num(1), bin("*", num(2), num(3))), semPos(valorDeclarado("int x = 1 + 2 * 3;")));
    }

    @Test
    void subtracaoAssociaAEsquerda() {
        assertEquals(bin("-", bin("-", num(10), num(4)), num(3)), semPos(valorDeclarado("int x = 10 - 4 - 3;")));
    }

    @Test
    void parentesesMudamAPrecedenciaESomemDaAst() {
        assertEquals(bin("*", bin("+", num(1), num(2)), num(3)), semPos(valorDeclarado("int x = (1 + 2) * 3;")));
    }

    @Test
    void menosUnarioPrendeMaisQueMultiplicacao() {
        Expr esperado = bin("*", new Expr.Unaria("-", new Expr.Variavel("a", new Pos(0, 0, 0)), new Pos(0, 0, 0)),
                num(2));
        assertEquals(esperado, semPos(valorDeclarado("int x = -a * 2;")));
    }

    @Test
    void comparacaoELogicoNaOrdemCerta() {
        Expr e = valorDeclarado("int x = a < 3 && b == 2 || c;");
        Binaria ou = assertInstanceOf(Binaria.class, e);
        assertEquals("||", ou.operador());
        assertEquals("&&", ((Binaria) ou.esquerda()).operador());
    }

    @Test
    void declaracaoGuardaTipoNomeEPosicaoDoNome() {
        var d = (Instr.Declaracao) ast("\n  float ritmo = 0.5;").instrucoes().get(0);
        assertEquals(Tipo.FLOAT, d.tipo());
        assertEquals("ritmo", d.nome());
        assertEquals(new Pos(2, 9, 5), d.pos());
        assertEquals(0.5, ((Expr.LitReal) d.valor()).valor());
    }

    @Test
    void elseIfViraSeAninhado() {
        var se = (Instr.Se) ast("if a { pausa 1; } else if b { pausa 2; } else { pausa 3; }").instrucoes().get(0);
        assertEquals(1, se.entao().size());
        var senaoSe = assertInstanceOf(Instr.Se.class, se.senao().get(0));
        assertEquals(1, senaoSe.senao().size());
    }

    @Test
    void comandosMusicaisViramNosDaAst() {
        var instrucoes = ast("""
                bpm 90;
                instrumento "piano";
                tocar C#4, 1;
                acorde [C4, E4, G4], 2;
                repetir 2 { pausa 0.5; }
                mostrar "fim", 1;
                """).instrucoes();
        assertInstanceOf(Instr.Bpm.class, instrucoes.get(0));
        assertInstanceOf(Instr.Instrumento.class, instrucoes.get(1));
        var tocar = assertInstanceOf(Instr.Tocar.class, instrucoes.get(2));
        assertEquals(61, ((Expr.LitNota) tocar.nota()).midi());
        var acorde = assertInstanceOf(Instr.Acorde.class, instrucoes.get(3));
        assertEquals(3, acorde.notas().size());
        assertEquals(List.of(60, 64, 67), acorde.notas().stream().map(n -> ((Expr.LitNota) n).midi()).toList());
        assertEquals(2, ((LitInteiro) acorde.duracao()).valor());
        assertEquals(1, assertInstanceOf(Instr.Repetir.class, instrucoes.get(4)).corpo().size());
        assertEquals(2, assertInstanceOf(Instr.Mostrar.class, instrucoes.get(5)).partes().size());
    }

    @Test
    void notasComBemolEOitavas() {
        var acorde = (Instr.Acorde) ast("acorde [Bb3, A4, C0, B8], 1;").instrucoes().get(0);
        assertEquals(List.of(58, 69, 12, 119), acorde.notas().stream().map(n -> ((Expr.LitNota) n).midi()).toList());
    }

    @Test
    void pontoEVirgulaEsquecidoApontaALinhaDoComando() {
        Diagnostico erro = erros("tocar C4, 1\ntocar D4, 1;").get(0);
        assertEquals("faltou ';' no fim da instrução", erro.mensagem());
        assertEquals(new Pos(1, 12, 1), erro.pos());
    }

    @Test
    void palavraChaveDigitadaErradaGanhaDica() {
        Diagnostico erro = erros("bpm 90;\ntoca C4, 1;").get(0);
        assertEquals("palavra desconhecida 'toca' no início da instrução", erro.mensagem());
        assertEquals(new Pos(2, 1, 4), erro.pos());
        assertEquals("você quis dizer 'tocar'?", erro.dica());
    }

    @Test
    void virgulaDecimalGanhaDica() {
        Diagnostico erro = erros("volume 0,5;").get(0);
        assertEquals("números reais usam ponto, não vírgula: 0.5", erro.dica());
    }

    @Test
    void atribuicaoNoLugarDeComparacaoGanhaDica() {
        Diagnostico erro = erros("int x = 1;\nif x = 1 { pausa 1; }").get(0);
        assertEquals(2, erro.linha());
        assertEquals("para comparar valores use '=='", erro.dica());
    }

    @Test
    void mensagensEmPortugues() {
        for (String codigo : List.of("tocar C4 1;", "if { }", "int = 3;", "acorde [C4, E4 2;", "bpm 120")) {
            for (Diagnostico d : erros(codigo)) {
                assertFalse(d.mensagem().matches(".*(expecting|missing|extraneous|mismatched|viable).*"),
                        () -> codigo + " -> " + d.mensagem());
            }
        }
    }

    @Test
    void reportaErrosDeLinhasDiferentes() {
        var erros = erros("tocar C4 1;\nbpm ;\npausa 1;\nvolume 0.5 0.6;");
        assertEquals(List.of(1, 2, 4), erros.stream().map(Diagnostico::linha).toList());
    }

    @Test
    void impressoraDesenhaAArvore() {
        String arvore = ImpressoraAst.imprimir(ast("nota n = C4;\nwhile n < C5 { tocar n, 1; n = n + 2; }"));
        assertTrue(arvore.startsWith("Programa\n├── Declaração nota n  (linha 1)\n"), arvore);
        assertTrue(arvore.contains("└── Enquanto  (linha 2)"), arvore);
        assertTrue(arvore.contains("Nota C4 (MIDI 60, 261.63 Hz)"), arvore);
        assertTrue(arvore.contains("Binária +"), arvore);
    }
}
