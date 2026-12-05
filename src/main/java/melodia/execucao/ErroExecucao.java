package melodia.execucao;

import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.fonte.Pos;

/** Erro que só pode ser descoberto executando o programa (ex.: nota calculada fora da faixa). */
public final class ErroExecucao extends RuntimeException {

    private final transient Pos pos;
    private final String dica;

    public ErroExecucao(Pos pos, String mensagem, String dica) {
        super(mensagem);
        this.pos = pos;
        this.dica = dica;
    }

    public ErroExecucao(Pos pos, String mensagem) {
        this(pos, mensagem, null);
    }

    public Pos pos() {
        return pos;
    }

    public Diagnostico comoDiagnostico() {
        return Diagnostico.erro(Fase.EXECUCAO, pos, getMessage(), dica);
    }
}
