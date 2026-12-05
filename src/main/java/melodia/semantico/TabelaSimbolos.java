package melodia.semantico;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tabela de símbolos com pilha de escopos. O programa é o escopo global e cada bloco
 * ({@code { ... }}) abre um escopo novo, que deixa de existir quando o bloco termina.
 */
public final class TabelaSimbolos {

    private final Deque<Map<String, Simbolo>> escopos = new ArrayDeque<>();

    public void abrirEscopo() {
        escopos.push(new LinkedHashMap<>());
    }

    /** Fecha o escopo atual e devolve os símbolos que existiam nele. */
    public List<Simbolo> fecharEscopo() {
        return List.copyOf(escopos.pop().values());
    }

    public void declarar(Simbolo simbolo) {
        escopos.peek().put(simbolo.nome(), simbolo);
    }

    /** Procura só no escopo mais interno (para detectar redeclaração). */
    public Optional<Simbolo> noEscopoAtual(String nome) {
        return Optional.ofNullable(escopos.peek().get(nome));
    }

    /** Procura do escopo mais interno para o mais externo. */
    public Optional<Simbolo> buscar(String nome) {
        for (Map<String, Simbolo> escopo : escopos) {
            Simbolo s = escopo.get(nome);
            if (s != null) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    /** Nomes de todas as variáveis visíveis agora (para sugerir nomes parecidos). */
    public Set<String> nomesVisiveis() {
        var nomes = new TreeSet<String>();
        escopos.forEach(escopo -> nomes.addAll(escopo.keySet()));
        return nomes;
    }
}
