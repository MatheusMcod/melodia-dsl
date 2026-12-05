package melodia.ast;

import java.util.List;

import melodia.fonte.Pos;

/** Nós de instrução da AST. */
public sealed interface Instr {

    Pos pos();

    /** {@code tipo nome = valor;} — {@code pos} aponta para o nome. */
    record Declaracao(Tipo tipo, String nome, Expr valor, Pos pos) implements Instr {
    }

    /** {@code nome = valor;} — {@code pos} aponta para o nome. */
    record Atribuicao(String nome, Expr valor, Pos pos) implements Instr {
    }

    /** {@code if}; um {@code else if} vira um {@code Se} sozinho dentro de {@code senao}. */
    record Se(Expr condicao, List<Instr> entao, List<Instr> senao, Pos pos) implements Instr {
    }

    record Enquanto(Expr condicao, List<Instr> corpo, Pos pos) implements Instr {
    }

    record Repetir(Expr vezes, List<Instr> corpo, Pos pos) implements Instr {
    }

    // ---- comandos do domínio musical ----

    record Bpm(Expr valor, Pos pos) implements Instr {
    }

    record Instrumento(Expr nome, Pos pos) implements Instr {
    }

    record Volume(Expr valor, Pos pos) implements Instr {
    }

    record Tocar(Expr nota, Expr duracao, Pos pos) implements Instr {
    }

    record Acorde(List<Expr> notas, Expr duracao, Pos pos) implements Instr {
    }

    record Pausa(Expr duracao, Pos pos) implements Instr {
    }

    record Mostrar(List<Expr> partes, Pos pos) implements Instr {
    }
}
