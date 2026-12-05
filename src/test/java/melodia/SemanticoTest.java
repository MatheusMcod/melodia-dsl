package melodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.fonte.CodigoFonte;

class SemanticoTest {

    /** Programa mínimo que toca algo, para não gerar o aviso de "programa sem som". */
    private static final String SOM = "\ntocar C4, 1;";

    private static List<Diagnostico> diagnosticos(String codigo) {
        var resultado = Compilador.compilar(CodigoFonte.deTexto(codigo + SOM));
        resultado.diagnosticos().forEach(d -> assertEquals(Fase.SEMANTICO, d.fase(), d.toString()));
        return resultado.diagnosticos();
    }

    private static List<Diagnostico> erros(String codigo) {
        return diagnosticos(codigo).stream().filter(Diagnostico::ehErro).toList();
    }

    private static List<Diagnostico> avisos(String codigo) {
        return diagnosticos(codigo).stream().filter(d -> !d.ehErro()).toList();
    }

    private static Diagnostico unicoErro(String codigo) {
        List<Diagnostico> erros = erros(codigo);
        assertEquals(1, erros.size(), () -> "esperava 1 erro: " + erros);
        return erros.get(0);
    }

    private static void semErros(String codigo) {
        List<Diagnostico> erros = erros(codigo);
        assertTrue(erros.isEmpty(), () -> "não esperava erros: " + erros);
    }

    // ------------------------------------------------------------- declarações e escopo

    @Test
    void programaValidoNaoTemErrosNemAvisos() {
        assertEquals(List.of(), diagnosticos("""
                int voltas = 0;
                nota n = C4;
                while voltas < 4 {
                    tocar n, 1;
                    n = n + 2;
                    voltas = voltas + 1;
                }
                """));
    }

    @Test
    void variavelNaoDeclaradaSugereNomeParecido() {
        Diagnostico erro = unicoErro("nota inicio = C4;\ntocar inico, 1;");
        assertEquals("a variável 'inico' não foi declarada", erro.mensagem());
        assertEquals("você quis dizer 'inicio'?", erro.dica());
        assertEquals(2, erro.linha());
    }

    @Test
    void naoPodeUsarAVariavelNaPropriaDeclaracao() {
        assertTrue(unicoErro("int x = x + 1;\nmostrar x;").mensagem().contains("'x' não foi declarada"));
    }

    @Test
    void redeclaracaoNoMesmoEscopo() {
        Diagnostico erro = unicoErro("int x = 1;\nint x = 2;\nmostrar x;");
        assertTrue(erro.mensagem().contains("já foi declarada neste escopo, na linha 1"), erro.mensagem());
        assertEquals(2, erro.linha());
    }

    @Test
    void variavelSoExisteDentroDoBloco() {
        Diagnostico erro = unicoErro("""
                if 1 < 2 {
                    int dentro = 3;
                    mostrar dentro;
                }
                mostrar dentro;
                """);
        assertTrue(erro.mensagem().contains("fora do escopo"), erro.mensagem());
        assertTrue(erro.dica().contains("linha 2"), erro.dica());
        assertEquals(5, erro.linha());
    }

    @Test
    void blocoInternoEnxergaVariavelExterna() {
        semErros("int total = 0;\nrepetir 3 { total = total + 1; }\nmostrar total;");
    }

    @Test
    void sombraEmBlocoInternoGeraAviso() {
        List<Diagnostico> avisos = avisos("int x = 1;\nif x > 0 { int x = 2; mostrar x; }\nmostrar x;");
        assertEquals(1, avisos.size(), avisos::toString);
        assertTrue(avisos.get(0).mensagem().contains("esconde outra"));
    }

    @Test
    void variavelNuncaLidaGeraAviso() {
        List<Diagnostico> avisos = avisos("int sobra = 1;\nsobra = 2;");
        assertEquals(1, avisos.size(), avisos::toString);
        assertTrue(avisos.get(0).mensagem().contains("'sobra'"));
    }

    @Test
    void programaSemSomGeraAviso() {
        var resultado = Compilador.compilar(CodigoFonte.deTexto("mostrar \"oi\";"));
        assertEquals(1, resultado.diagnosticos().size());
        assertTrue(resultado.diagnosticos().get(0).mensagem().contains("não toca nenhuma nota"));
    }

    // ------------------------------------------------------------- tipos

    @Test
    void stringMaisIntEhErro() {
        Diagnostico erro = unicoErro("string titulo = \"Faixa \" + 1;\nmostrar titulo;");
        assertEquals("o operador '+' não pode ser usado entre string e int", erro.mensagem());
        assertTrue(erro.dica().contains("vírgula"));
    }

    @Test
    void stringMaisStringConcatena() {
        semErros("string a = \"do\" + \"ré\";\nmostrar a;");
    }

    @Test
    void intRecebeIntEFloatRecebeInt() {
        semErros("int a = 7 / 2;\nfloat b = a;\nmostrar a, b;");
    }

    @Test
    void intNaoRecebeFloat() {
        Diagnostico erro = unicoErro("int a = 2.5;\nmostrar a;");
        assertEquals("não é possível guardar um valor float na variável 'a', que é int", erro.mensagem());
    }

    @Test
    void atribuicaoComTipoErrado() {
        assertTrue(unicoErro("nota n = C4;\nn = \"D4\";\ntocar n, 1;").dica().contains("sem aspas"));
    }

    @Test
    void notaMaisIntTranspoeENotaMenosNotaDaIntervalo() {
        semErros("nota quinta = C4 + 7;\nint intervalo = G4 - C4;\ntocar quinta - intervalo, 1;");
    }

    @Test
    void notaMaisNotaEhErro() {
        assertTrue(unicoErro("nota n = C4 + E4;\ntocar n, 1;").dica().contains("transpor"));
    }

    @Test
    void restoSoComInt() {
        unicoErro("float r = 5.0 % 2;\nmostrar r;");
    }

    @Test
    void condicaoPrecisaSerComparacao() {
        Diagnostico erro = unicoErro("int x = 1;\nif x { mostrar x; }");
        assertEquals("a condição do if precisa ser uma comparação (bool), mas é int", erro.mensagem());
    }

    @Test
    void logicoSoEntreComparacoes() {
        unicoErro("int x = 1;\nif x > 0 && 2 { mostrar x; }");
    }

    @Test
    void comparacaoEntreTiposDiferentes() {
        unicoErro("string s = \"a\";\nif s == 1 { mostrar s; }");
    }

    @Test
    void naoGeraErroEmCascata() {
        // 'y' não existe: um erro só, e não outro de tipo no '+' nem no 'tocar'
        assertEquals(1, erros("tocar y + 2, 1;").size());
    }

    @Test
    void juntaVariosErrosDeUmaVez() {
        List<Diagnostico> erros = erros("int a = \"x\";\ntocar 5, 1;\nmostrar b;");
        assertEquals(List.of(1, 2, 3), erros.stream().map(Diagnostico::linha).toList());
    }

    // ------------------------------------------------------------- checagem estática

    @Test
    void erroEmRamoQueNuncaExecutaTambemEhDetectado() {
        List<Diagnostico> erros = erros("""
                int x = 1;
                if x > 5 {
                    string s = "a" + 1;
                    y = 3;
                }
                """);
        assertEquals(2, erros.size(), erros::toString);
        assertEquals(List.of(3, 4), erros.stream().map(Diagnostico::linha).toList());
    }

    // ------------------------------------------------------------- domínio musical

    @Test
    void tocarExigeNota() {
        Diagnostico erro = unicoErro("tocar \"C4\", 1;");
        assertEquals("'tocar' espera uma nota, mas recebeu string", erro.mensagem());
        assertEquals("notas são escritas sem aspas: C4", erro.dica());
    }

    @Test
    void duracaoPrecisaSerPositiva() {
        assertEquals("a duração precisa ser maior que zero", unicoErro("pausa 0;").mensagem());
        unicoErro("tocar D4, -1;");
    }

    @Test
    void acordeExigeSoNotas() {
        assertEquals(1, erros("acorde [C4, 3, G4], 2;").size());
    }

    @Test
    void instrumentoDesconhecidoSugereONome() {
        Diagnostico erro = unicoErro("instrumento \"pian\";");
        assertEquals("instrumento desconhecido \"pian\"", erro.mensagem());
        assertEquals("você quis dizer \"piano\"?", erro.dica());
    }

    @Test
    void faixasDeBpmEVolume() {
        assertEquals("o bpm precisa estar entre 20 e 400, mas é 1000", unicoErro("bpm 1000;").mensagem());
        assertEquals("o volume precisa estar entre 0 e 1, mas é 1.5", unicoErro("volume 1.5;").mensagem());
        semErros("bpm 90;\nvolume 0.5;");
    }

    @Test
    void notaForaDaFaixa() {
        assertTrue(unicoErro("tocar Cb0, 1;").mensagem().contains("fora da faixa"));
    }

    @Test
    void divisaoPorZeroLiteral() {
        assertEquals("divisão por zero", unicoErro("int a = 4 / 0;\nmostrar a;").mensagem());
    }

    @Test
    void repetirPrecisaDeInt() {
        unicoErro("repetir 2.5 { pausa 1; }");
    }

    @Test
    void whileComCondicaoConstanteGeraAviso() {
        List<Diagnostico> avisos = avisos("while 1 < 2 { pausa 1; }");
        assertEquals(1, avisos.size(), avisos::toString);
        assertTrue(avisos.get(0).mensagem().contains("não depende de nenhuma variável"));
    }
}
