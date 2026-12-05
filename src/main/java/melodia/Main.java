package melodia;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;

import org.antlr.v4.runtime.Token;

import melodia.erros.Diagnostico;
import melodia.erros.RelatorErros;
import melodia.fonte.CodigoFonte;
import melodia.lexico.AnalisadorLexico;

/** Linha de comando do compilador Melodia. */
public final class Main {

    static final int SUCESSO = 0;
    static final int ERRO_COMPILACAO = 1;
    static final int ERRO_ARQUIVO = 3;
    static final int USO_INCORRETO = 64;

    static final String AJUDA = """
            uso: melodia <programa.mel> [opções]

            opções:
              --tokens      mostra os tokens produzidos pela análise léxica
              --ajuda       mostra esta ajuda

            códigos de saída: 0 sucesso, 1 erro de compilação, 3 erro ao ler arquivo, 64 uso incorreto
            """;

    record Opcoes(Path arquivo, boolean tokens, boolean ajuda) {

        static Opcoes ler(String[] args) {
            Path arquivo = null;
            boolean tokens = false;
            boolean ajuda = false;
            for (String arg : args) {
                switch (arg) {
                    case "--tokens" -> tokens = true;
                    case "--ajuda", "-h", "--help" -> ajuda = true;
                    default -> {
                        if (arg.startsWith("-")) {
                            throw new IllegalArgumentException("opção desconhecida: " + arg);
                        }
                        if (arquivo != null) {
                            throw new IllegalArgumentException("informe apenas um programa por vez");
                        }
                        arquivo = Path.of(arg);
                    }
                }
            }
            if (arquivo == null && !ajuda) {
                throw new IllegalArgumentException("informe o arquivo do programa (.mel)");
            }
            return new Opcoes(arquivo, tokens, ajuda);
        }
    }

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(executar(args, System.out, System.err));
    }

    static int executar(String[] args, PrintStream out, PrintStream err) {
        Opcoes opcoes;
        try {
            opcoes = Opcoes.ler(args);
        } catch (IllegalArgumentException e) {
            err.println("melodia: " + e.getMessage());
            err.println();
            err.print(AJUDA);
            return USO_INCORRETO;
        }
        if (opcoes.ajuda()) {
            out.print(AJUDA);
            return SUCESSO;
        }

        CodigoFonte fonte;
        try {
            fonte = CodigoFonte.deArquivo(opcoes.arquivo());
        } catch (IOException e) {
            err.println("melodia: não foi possível ler o arquivo " + opcoes.arquivo());
            return ERRO_ARQUIVO;
        }

        var resultado = Compilador.compilar(fonte);
        if (opcoes.tokens()) {
            imprimirTokens(resultado, out);
        }
        var relator = new RelatorErros(fonte);
        for (Diagnostico d : resultado.diagnosticos()) {
            err.print(relator.formatar(d));
        }
        if (resultado.temErros()) {
            err.println(resumo(resultado));
            return ERRO_COMPILACAO;
        }
        if (!opcoes.tokens()) {
            out.println("Análise léxica concluída sem erros. (As próximas fases chegam nas etapas seguintes.)");
        }
        return SUCESSO;
    }

    private static void imprimirTokens(Compilador.Resultado resultado, PrintStream out) {
        out.println(" linha:col  tipo             texto");
        for (Token t : resultado.tokens().getTokens()) {
            out.printf("%6d:%-4d %-16s %s%n", t.getLine(), t.getCharPositionInLine() + 1,
                    AnalisadorLexico.nomeDoTipo(t), t.getType() == Token.EOF ? "" : t.getText());
        }
    }

    private static String resumo(Compilador.Resultado resultado) {
        long erros = resultado.diagnosticos().stream().filter(Diagnostico::ehErro).count();
        return erros == 1 ? "1 erro encontrado." : erros + " erros encontrados.";
    }
}
