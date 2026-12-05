package melodia.ast;

import melodia.fonte.Pos;

/** Nós de expressão da AST. */
public sealed interface Expr {

    Pos pos();

    record LitInteiro(int valor, Pos pos) implements Expr {
    }

    record LitReal(double valor, Pos pos) implements Expr {
    }

    record LitTexto(String valor, Pos pos) implements Expr {
    }

    /** Nota escrita no código, como {@code C#4}; {@code midi} é o número MIDI (C4 = 60). */
    record LitNota(int midi, String texto, Pos pos) implements Expr {
    }

    record Variavel(String nome, Pos pos) implements Expr {
    }

    /** {@code -x} ou {@code !x}. */
    record Unaria(String operador, Expr operando, Pos pos) implements Expr {
    }

    record Binaria(String operador, Expr esquerda, Expr direita, Pos pos) implements Expr {
    }
}
