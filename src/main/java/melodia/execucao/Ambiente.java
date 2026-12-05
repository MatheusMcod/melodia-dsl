package melodia.execucao;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import melodia.ast.Tipo;

/** Memória do programa em execução: variáveis organizadas em escopos, como na análise semântica. */
final class Ambiente {

    static final class Variavel {
        final Tipo tipo;
        Valor valor;

        Variavel(Tipo tipo, Valor valor) {
            this.tipo = tipo;
            this.valor = valor;
        }
    }

    private final Deque<Map<String, Variavel>> escopos = new ArrayDeque<>();

    void abrir() {
        escopos.push(new HashMap<>());
    }

    void fechar() {
        escopos.pop();
    }

    void declarar(String nome, Tipo tipo, Valor valor) {
        escopos.peek().put(nome, new Variavel(tipo, valor));
    }

    Variavel buscar(String nome) {
        for (Map<String, Variavel> escopo : escopos) {
            Variavel v = escopo.get(nome);
            if (v != null) {
                return v;
            }
        }
        // A análise semântica garante que isso não acontece.
        throw new IllegalStateException("variável não encontrada durante a execução: " + nome);
    }
}
