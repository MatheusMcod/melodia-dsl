package melodia.semantico;

import melodia.ast.Tipo;
import melodia.fonte.Pos;

/** Entrada da tabela de símbolos: uma variável declarada. */
public final class Simbolo {

    private final String nome;
    private final Tipo tipo;
    private final Pos declaracao;
    private boolean usado;

    public Simbolo(String nome, Tipo tipo, Pos declaracao) {
        this.nome = nome;
        this.tipo = tipo;
        this.declaracao = declaracao;
    }

    public String nome() {
        return nome;
    }

    public Tipo tipo() {
        return tipo;
    }

    public Pos declaracao() {
        return declaracao;
    }

    public boolean usado() {
        return usado;
    }

    /** Marca que o valor da variável foi lido em algum lugar. */
    public void marcarUso() {
        usado = true;
    }
}
