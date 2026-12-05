package melodia;

import java.util.List;

import org.antlr.v4.runtime.CommonTokenStream;

import melodia.ast.Programa;
import melodia.erros.Diagnostico;
import melodia.fonte.CodigoFonte;
import melodia.lexico.AnalisadorLexico;
import melodia.semantico.AnalisadorSemantico;
import melodia.sintatico.AnalisadorSintatico;
import melodia.sintatico.ConstrutorAst;

/**
 * Encadeia as fases de análise. Cada fase só roda se a anterior não encontrou erros.
 */
public final class Compilador {

    /**
     * @param programa a AST, ou {@code null} se houve erro léxico ou sintático
     */
    public record Resultado(CodigoFonte fonte, CommonTokenStream tokens, Programa programa,
            List<Diagnostico> diagnosticos) {

        public boolean temErros() {
            return diagnosticos.stream().anyMatch(Diagnostico::ehErro);
        }
    }

    private Compilador() {
    }

    public static Resultado compilar(CodigoFonte fonte) {
        var lexico = AnalisadorLexico.analisar(fonte);
        if (!lexico.erros().isEmpty()) {
            return new Resultado(fonte, lexico.tokens(), null, lexico.erros());
        }

        var sintatico = AnalisadorSintatico.analisar(lexico.tokens());
        if (!sintatico.erros().isEmpty()) {
            return new Resultado(fonte, lexico.tokens(), null, sintatico.erros());
        }

        Programa programa = new ConstrutorAst().construir(sintatico.arvore());
        List<Diagnostico> semantico = new AnalisadorSemantico().analisar(programa);
        return new Resultado(fonte, lexico.tokens(), programa, semantico);
    }
}
