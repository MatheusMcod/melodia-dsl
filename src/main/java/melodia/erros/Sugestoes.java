package melodia.erros;

import java.util.Collection;
import java.util.Locale;
import java.util.Optional;

/** Sugere o nome mais parecido ("você quis dizer...?") usando a distância de Levenshtein. */
public final class Sugestoes {

    private Sugestoes() {
    }

    public static Optional<String> maisParecida(String alvo, Collection<String> candidatos) {
        if (alvo.length() < 2) {
            return Optional.empty();
        }
        int limite = alvo.length() <= 3 ? 1 : 2;
        String melhor = null;
        int melhorDistancia = Integer.MAX_VALUE;
        for (String candidato : candidatos) {
            if (candidato.equals(alvo)) {
                continue;
            }
            int d = distancia(alvo.toLowerCase(Locale.ROOT), candidato.toLowerCase(Locale.ROOT));
            if (d <= limite && d < melhorDistancia) {
                melhor = candidato;
                melhorDistancia = d;
            }
        }
        return Optional.ofNullable(melhor);
    }

    /** Número mínimo de inserções, remoções e trocas para transformar {@code a} em {@code b}. */
    public static int distancia(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        int[] atual = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            anterior[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            atual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int troca = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                atual[j] = Math.min(Math.min(atual[j - 1] + 1, anterior[j] + 1), anterior[j - 1] + troca);
            }
            int[] tmp = anterior;
            anterior = atual;
            atual = tmp;
        }
        return anterior[b.length()];
    }
}
