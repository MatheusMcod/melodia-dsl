package melodia;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import javax.sound.sampled.LineUnavailableException;

import org.antlr.v4.runtime.Token;

import melodia.ast.ImpressoraAst;
import melodia.audio.SaidaAudio;
import melodia.audio.Sintetizador;
import melodia.erros.Diagnostico;
import melodia.erros.RelatorErros;
import melodia.execucao.ErroExecucao;
import melodia.execucao.Interpretador;
import melodia.execucao.Partitura;
import melodia.fonte.CodigoFonte;
import melodia.lexico.AnalisadorLexico;

/** Linha de comando do compilador Melodia. */
public final class Main {

    static final int SUCESSO = 0;
    static final int ERRO_COMPILACAO = 1;
    static final int ERRO_EXECUCAO = 2;
    static final int ERRO_ARQUIVO = 3;
    static final int USO_INCORRETO = 64;

    static final String AJUDA = """
            uso: melodia <programa.mel> [opções]

            Compila e executa o programa, gerando um arquivo .wav com a música.

            opções:
              -o <arquivo>  nome do .wav gerado (padrão: o nome do programa com .wav)
              --tocar       toca a música nas caixas de som depois de gerar o .wav
              --partitura   mostra a lista de sons gerada pelo interpretador
              --tokens      mostra os tokens produzidos pela análise léxica e para
              --ast         mostra a árvore sintática abstrata (AST) e para
              --check       só faz as análises léxica, sintática e semântica e para
              --ajuda       mostra esta ajuda

            códigos de saída: 0 sucesso, 1 erro de compilação, 2 erro de execução,
                              3 erro de arquivo ou de áudio, 64 uso incorreto
            """;

    record Opcoes(Path arquivo, Path saida, boolean tokens, boolean ast, boolean check, boolean partitura,
            boolean tocar, boolean ajuda) {

        static Opcoes ler(String[] args) {
            Path arquivo = null;
            Path saida = null;
            boolean tokens = false;
            boolean ast = false;
            boolean check = false;
            boolean partitura = false;
            boolean tocar = false;
            boolean ajuda = false;
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                switch (arg) {
                    case "-o", "--saida" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("a opção " + arg + " precisa do nome do arquivo");
                        }
                        saida = Path.of(args[++i]);
                    }
                    case "--tocar" -> tocar = true;
                    case "--tokens" -> tokens = true;
                    case "--ast" -> ast = true;
                    case "--check" -> check = true;
                    case "--partitura" -> partitura = true;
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
            if (saida == null && arquivo != null) {
                String nome = arquivo.getFileName().toString().replaceFirst("\\.[^.]*$", "") + ".wav";
                saida = arquivo.resolveSibling(nome);
            }
            return new Opcoes(arquivo, saida, tokens, ast, check, partitura, tocar, ajuda);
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
        var relator = new RelatorErros(fonte);

        // Fase léxica isolada
        if (opcoes.tokens()) {
            var lexico = AnalisadorLexico.analisar(fonte);
            imprimirTokens(lexico.tokens().getTokens(), out);
            return relatar(lexico.erros(), relator, err) ? ERRO_COMPILACAO : SUCESSO;
        }

        // Análises léxica, sintática e semântica
        var resultado = Compilador.compilar(fonte);
        if (opcoes.ast() && resultado.programa() != null) {
            out.print(ImpressoraAst.imprimir(resultado.programa()));
        }
        if (relatar(resultado.diagnosticos(), relator, err)) {
            return ERRO_COMPILACAO;
        }
        if (opcoes.ast()) {
            return SUCESSO;
        }
        if (opcoes.check()) {
            long avisos = resultado.diagnosticos().size();
            out.println("Programa válido: nenhum erro"
                    + (avisos == 0 ? "" : avisos == 1 ? ", 1 aviso" : ", " + avisos + " avisos") + ".");
            return SUCESSO;
        }

        // Execução
        Partitura partitura;
        try {
            partitura = new Interpretador(out).executar(resultado.programa());
        } catch (ErroExecucao e) {
            err.print(relator.formatar(e.comoDiagnostico()));
            return ERRO_EXECUCAO;
        }
        if (opcoes.partitura()) {
            out.print(partitura.descrever());
        }

        // Backend de áudio
        float[] audio = new Sintetizador().sintetizar(partitura);
        try {
            SaidaAudio.gravarWav(audio, opcoes.saida());
        } catch (IOException e) {
            err.println("melodia: não foi possível gravar " + opcoes.saida() + ": " + e.getMessage());
            return ERRO_ARQUIVO;
        }
        out.printf(Locale.ROOT, "Música gerada em %s (%d sons, %.2f s).%n", opcoes.saida(),
                partitura.eventos().size(), partitura.duracaoTotal());

        if (opcoes.tocar()) {
            out.println("Tocando...");
            try {
                SaidaAudio.tocar(audio);
            } catch (LineUnavailableException | IllegalArgumentException e) {
                err.println("melodia: não foi possível usar a saída de áudio: " + e.getMessage());
                return ERRO_ARQUIVO;
            }
        }
        return SUCESSO;
    }

    /** Escreve os diagnósticos e diz se algum deles é erro. */
    private static boolean relatar(List<Diagnostico> diagnosticos, RelatorErros relator, PrintStream err) {
        for (Diagnostico d : diagnosticos) {
            err.print(relator.formatar(d));
        }
        long erros = diagnosticos.stream().filter(Diagnostico::ehErro).count();
        if (erros > 0) {
            err.println(erros == 1 ? "1 erro encontrado." : erros + " erros encontrados.");
        }
        return erros > 0;
    }

    private static void imprimirTokens(List<Token> tokens, PrintStream out) {
        out.println(" linha:col  tipo             texto");
        for (Token t : tokens) {
            out.printf("%6d:%-4d %-16s %s%n", t.getLine(), t.getCharPositionInLine() + 1,
                    AnalisadorLexico.nomeDoTipo(t), t.getType() == Token.EOF ? "" : t.getText());
        }
    }
}
