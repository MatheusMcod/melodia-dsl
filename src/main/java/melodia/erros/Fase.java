package melodia.erros;

/** Fase do compilador que encontrou o problema. */
public enum Fase {
    LEXICO("léxico"),
    SINTATICO("sintático"),
    SEMANTICO("semântico"),
    EXECUCAO("de execução");

    private final String descricao;

    Fase(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }
}
