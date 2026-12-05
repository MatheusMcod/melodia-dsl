package melodia.fonte;

import org.antlr.v4.runtime.Token;

/**
 * Posição de um trecho no código-fonte. Linha e coluna começam em 1;
 * {@code tamanho} é quantos caracteres o trecho ocupa (usado para sublinhar com ^).
 */
public record Pos(int linha, int coluna, int tamanho) {

    public Pos {
        tamanho = Math.max(1, tamanho);
    }

    /** Posição ocupada por um token. */
    public static Pos de(Token token) {
        int tamanho = token.getType() == Token.EOF ? 1 : token.getText().length();
        return new Pos(token.getLine(), token.getCharPositionInLine() + 1, tamanho);
    }

    /** Posição que vai do início de {@code inicio} ao fim de {@code fim} (se estiverem na mesma linha). */
    public static Pos intervalo(Token inicio, Token fim) {
        if (fim == null || fim.getLine() != inicio.getLine() || fim.getStopIndex() < inicio.getStartIndex()) {
            return de(inicio);
        }
        return new Pos(inicio.getLine(), inicio.getCharPositionInLine() + 1,
                fim.getStopIndex() - inicio.getStartIndex() + 1);
    }

    /** Posição logo depois do fim de um token (onde deveria estar algo que faltou, como um ';'). */
    public static Pos depoisDe(Token token) {
        return new Pos(token.getLine(), token.getCharPositionInLine() + 1 + token.getText().length(), 1);
    }
}
