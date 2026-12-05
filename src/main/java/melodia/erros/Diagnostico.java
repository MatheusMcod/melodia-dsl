package melodia.erros;

import melodia.fonte.Pos;

/**
 * Um erro ou aviso encontrado no programa.
 *
 * @param pos  onde está o problema; {@code null} quando se refere ao programa inteiro
 * @param dica sugestão de correção; {@code null} quando não há
 */
public record Diagnostico(Fase fase, Severidade severidade, Pos pos, String mensagem, String dica) {

    public enum Severidade {
        ERRO("erro"),
        AVISO("aviso");

        private final String descricao;

        Severidade(String descricao) {
            this.descricao = descricao;
        }

        public String descricao() {
            return descricao;
        }
    }

    public static Diagnostico erro(Fase fase, Pos pos, String mensagem) {
        return new Diagnostico(fase, Severidade.ERRO, pos, mensagem, null);
    }

    public static Diagnostico erro(Fase fase, Pos pos, String mensagem, String dica) {
        return new Diagnostico(fase, Severidade.ERRO, pos, mensagem, dica);
    }

    public static Diagnostico aviso(Fase fase, Pos pos, String mensagem, String dica) {
        return new Diagnostico(fase, Severidade.AVISO, pos, mensagem, dica);
    }

    public boolean ehErro() {
        return severidade == Severidade.ERRO;
    }

    /** Linha do problema, ou 0 se não houver posição. */
    public int linha() {
        return pos == null ? 0 : pos.linha();
    }
}
