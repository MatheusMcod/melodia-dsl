package melodia.sintatico;

import java.util.List;

import org.antlr.v4.runtime.CommonTokenStream;

import melodia.erros.Diagnostico;
import melodia.parser.MelodiaParser;
import melodia.parser.MelodiaParser.ProgramaContext;

/** Fase sintática: valida a estrutura do programa com o parser gerado pelo ANTLR. */
public final class AnalisadorSintatico {

    public record Resultado(ProgramaContext arvore, List<Diagnostico> erros) {
    }

    private AnalisadorSintatico() {
    }

    public static Resultado analisar(CommonTokenStream tokens) {
        tokens.seek(0);
        var parser = new MelodiaParser(tokens);
        parser.removeErrorListeners();
        var ouvinte = new OuvinteErrosSintaticos(tokens);
        parser.addErrorListener(ouvinte);
        ProgramaContext arvore = parser.programa();
        return new Resultado(arvore, List.copyOf(ouvinte.erros()));
    }
}
