package melodia.lexico;

import java.util.ArrayList;
import java.util.List;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.fonte.CodigoFonte;
import melodia.fonte.Pos;
import melodia.parser.MelodiaLexer;

/**
 * Fase léxica: transforma o texto em tokens e reporta os caracteres inválidos.
 *
 * <p>A gramática tem dois tokens de erro ({@code ERRO} e {@code TEXTO_ABERTO}) que casam com
 * qualquer coisa que não forme um token válido. Esta classe percorre todos os tokens antes do
 * parser e converte cada token de erro em um erro léxico com linha e coluna. Assim, os erros
 * léxicos são identificados como léxicos (e não como "entrada inesperada" do parser) e todos
 * aparecem de uma vez.
 */
public final class AnalisadorLexico {

    public record Resultado(CommonTokenStream tokens, List<Diagnostico> erros) {
    }

    private AnalisadorLexico() {
    }

    public static Resultado analisar(CodigoFonte fonte) {
        var erros = new ArrayList<Diagnostico>();
        var lexer = new MelodiaLexer(CharStreams.fromString(fonte.texto(), fonte.nome()));
        lexer.removeErrorListeners();
        // Rede de segurança: com o token ERRO o ANTLR não deveria reportar nada sozinho.
        lexer.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> r, Object simbolo, int linha, int coluna,
                    String msg, RecognitionException e) {
                erros.add(Diagnostico.erro(Fase.LEXICO, new Pos(linha, coluna + 1, 1), msg));
            }
        });

        var tokens = new CommonTokenStream(lexer);
        tokens.fill();
        verificar(tokens.getTokens(), erros);
        return new Resultado(tokens, erros);
    }

    private static void verificar(List<Token> lista, List<Diagnostico> erros) {
        for (int i = 0; i < lista.size(); i++) {
            Token token = lista.get(i);
            switch (token.getType()) {
                case MelodiaLexer.ERRO -> {
                    // Junta caracteres inválidos vizinhos ("@@@") em um único erro.
                    int fim = i;
                    var texto = new StringBuilder(token.getText());
                    while (fim + 1 < lista.size()
                            && lista.get(fim + 1).getType() == MelodiaLexer.ERRO
                            && lista.get(fim + 1).getStartIndex() == lista.get(fim).getStopIndex() + 1) {
                        fim++;
                        texto.append(lista.get(fim).getText());
                    }
                    String mensagem = (texto.length() == 1 ? "caractere inválido '" : "caracteres inválidos '")
                            + texto + "'";
                    var pos = new Pos(token.getLine(), token.getCharPositionInLine() + 1, texto.length());
                    erros.add(Diagnostico.erro(Fase.LEXICO, pos, mensagem, dica(texto.toString())));
                    i = fim;
                }
                case MelodiaLexer.TEXTO_ABERTO -> erros.add(Diagnostico.erro(Fase.LEXICO, Pos.de(token),
                        "texto sem aspas de fechamento",
                        "feche o texto com \" na mesma linha em que ele começa"));
                case MelodiaLexer.INTEIRO -> {
                    try {
                        Integer.parseInt(token.getText());
                    } catch (NumberFormatException e) {
                        erros.add(Diagnostico.erro(Fase.LEXICO, Pos.de(token),
                                "número inteiro grande demais", "o maior int aceito é " + Integer.MAX_VALUE));
                    }
                }
                default -> {
                    // token válido
                }
            }
        }
    }

    private static String dica(String texto) {
        return switch (texto) {
            case "'" -> "textos usam aspas duplas: \"assim\"";
            case "&" -> "para o 'e' lógico use &&";
            case "|" -> "para o 'ou' lógico use ||";
            case "." -> "números reais precisam de dígitos dos dois lados do ponto: 1.0, 0.5";
            case "#" -> "sustenido só existe dentro de uma nota, colado nela: C#4";
            default -> null;
        };
    }

    /** Nome legível do tipo de um token, para a opção --tokens. */
    public static String nomeDoTipo(Token token) {
        if (token.getType() == Token.EOF) {
            return "EOF";
        }
        return MelodiaLexer.VOCABULARY.getSymbolicName(token.getType());
    }
}
