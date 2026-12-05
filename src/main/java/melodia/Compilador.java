package melodia;

import java.util.List;

import org.antlr.v4.runtime.CommonTokenStream;

import melodia.erros.Diagnostico;
import melodia.fonte.CodigoFonte;
import melodia.lexico.AnalisadorLexico;

/**
 * Encadeia as fases de análise. Cada fase só roda se a anterior não encontrou erros.
 */
public final class Compilador {

    public record Resultado(CodigoFonte fonte, CommonTokenStream tokens, List<Diagnostico> diagnosticos) {

        public boolean temErros() {
            return diagnosticos.stream().anyMatch(Diagnostico::ehErro);
        }
    }

    private Compilador() {
    }

    public static Resultado compilar(CodigoFonte fonte) {
        var lexico = AnalisadorLexico.analisar(fonte);
        return new Resultado(fonte, lexico.tokens(), lexico.erros());
    }
}
