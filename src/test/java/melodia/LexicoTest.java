package melodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.antlr.v4.runtime.Token;
import org.junit.jupiter.api.Test;

import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.erros.RelatorErros;
import melodia.fonte.CodigoFonte;
import melodia.lexico.AnalisadorLexico;
import melodia.parser.MelodiaLexer;

class LexicoTest {

    private static AnalisadorLexico.Resultado analisar(String codigo) {
        return AnalisadorLexico.analisar(CodigoFonte.deTexto(codigo));
    }

    private static List<Integer> tipos(String codigo) {
        return analisar(codigo).tokens().getTokens().stream()
                .map(Token::getType)
                .filter(t -> t != Token.EOF)
                .toList();
    }

    @Test
    void reconheceNotasComSustenidoEBemol() {
        assertEquals(List.of(MelodiaLexer.NOTA, MelodiaLexer.NOTA, MelodiaLexer.NOTA), tipos("C4 F#3 Bb2"));
    }

    @Test
    void distingueNotaDeIdentificador() {
        assertEquals(List.of(MelodiaLexer.ID, MelodiaLexer.ID, MelodiaLexer.ID), tipos("C4x melodia H2"));
    }

    @Test
    void reconheceNumerosTextoEPalavrasChave() {
        assertEquals(List.of(MelodiaLexer.TOCAR, MelodiaLexer.INTEIRO, MelodiaLexer.REAL, MelodiaLexer.TEXTO,
                MelodiaLexer.TIPO_FLOAT, MelodiaLexer.REPETIR), tipos("tocar 12 0.5 \"oi\" float repetir"));
    }

    @Test
    void aceitaAcentosEmIdentificadores() {
        assertEquals(List.of(MelodiaLexer.TIPO_INT, MelodiaLexer.ID), tipos("int duração"));
    }

    @Test
    void ignoraComentariosEEspacos() {
        assertEquals(List.of(MelodiaLexer.PAUSA, MelodiaLexer.INTEIRO, MelodiaLexer.PONTO_VIRGULA),
                tipos("// introdução\n  pausa\t1; // fim"));
    }

    @Test
    void operadoresDeDoisCaracteres() {
        assertEquals(List.of(MelodiaLexer.MENOR_IGUAL, MelodiaLexer.IGUAL, MelodiaLexer.DIFERENTE,
                MelodiaLexer.E_LOGICO, MelodiaLexer.OU_LOGICO), tipos("<= == != && ||"));
    }

    @Test
    void caractereInvalidoViraErroLexicoComLinhaEColuna() {
        var erros = analisar("bpm 120;\ntocar C4 @ 1;").erros();
        assertEquals(1, erros.size());
        Diagnostico erro = erros.get(0);
        assertEquals(Fase.LEXICO, erro.fase());
        assertEquals(2, erro.pos().linha());
        assertEquals(10, erro.pos().coluna());
        assertTrue(erro.mensagem().contains("'@'"));
    }

    @Test
    void caracteresInvalidosVizinhosViramUmErro() {
        var erros = analisar("tocar $$$;").erros();
        assertEquals(1, erros.size());
        assertEquals(3, erros.get(0).pos().tamanho());
    }

    @Test
    void reportaTodosOsErrosLexicosDeUmaVez() {
        var erros = analisar("int a = 1 @ 2;\nint b = 3 $ 4;\nmostrar \"sem fim;").erros();
        assertEquals(3, erros.size());
        assertEquals(List.of(1, 2, 3), erros.stream().map(Diagnostico::linha).toList());
        assertTrue(erros.get(2).mensagem().contains("aspas"));
    }

    @Test
    void dicaParaOperadorIncompleto() {
        var erros = analisar("if a & b { }").erros();
        assertEquals("para o 'e' lógico use &&", erros.get(0).dica());
    }

    @Test
    void inteiroGrandeDemais() {
        var erros = analisar("int x = 99999999999;").erros();
        assertEquals(1, erros.size());
        assertTrue(erros.get(0).mensagem().contains("grande demais"));
    }

    @Test
    void relatorMarcaOTrechoComCircunflexo() {
        var fonte = CodigoFonte.deTexto("tocar C4 @@ 1;");
        var erro = AnalisadorLexico.analisar(fonte).erros().get(0);
        String texto = new RelatorErros(fonte).formatar(erro);
        assertTrue(texto.startsWith("erro léxico [linha 1, coluna 10]: caracteres inválidos '@@'"), texto);
        assertTrue(texto.contains("    1 | tocar C4 @@ 1;\n"), texto);
        assertTrue(texto.contains("      |          ^^\n"), texto);
    }
}
