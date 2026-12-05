package melodia.erros;

import melodia.fonte.CodigoFonte;
import melodia.fonte.Pos;

/**
 * Formata diagnósticos no estilo:
 *
 * <pre>
 * erro léxico [linha 3, coluna 10]: caractere inválido '@'
 *     3 | tocar C4 @ 1;
 *       |          ^
 *       dica: ...
 * </pre>
 */
public final class RelatorErros {

    private final CodigoFonte fonte;

    public RelatorErros(CodigoFonte fonte) {
        this.fonte = fonte;
    }

    public String formatar(Diagnostico d) {
        var sb = new StringBuilder();
        sb.append(d.severidade().descricao()).append(' ').append(d.fase().descricao());
        Pos pos = d.pos();
        if (pos != null) {
            sb.append(" [linha ").append(pos.linha()).append(", coluna ").append(pos.coluna()).append(']');
        }
        sb.append(": ").append(d.mensagem()).append('\n');

        String texto = pos == null ? null : fonte.linha(pos.linha());
        if (texto != null) {
            sb.append(String.format("%5d | %s", pos.linha(), texto)).append('\n');
            sb.append(String.format("%5s | %s", "", marcador(texto, pos))).append('\n');
        }
        if (d.dica() != null) {
            sb.append("      dica: ").append(d.dica()).append('\n');
        }
        return sb.toString();
    }

    /** Linha com espaços até a coluna do erro e ^ embaixo do trecho (tabs são preservados para alinhar). */
    private static String marcador(String texto, Pos pos) {
        var sb = new StringBuilder();
        int inicio = Math.min(pos.coluna() - 1, texto.length());
        for (int i = 0; i < inicio; i++) {
            sb.append(texto.charAt(i) == '\t' ? '\t' : ' ');
        }
        int tamanho = Math.max(1, Math.min(pos.tamanho(), texto.length() - inicio));
        sb.append("^".repeat(tamanho));
        return sb.toString();
    }
}
