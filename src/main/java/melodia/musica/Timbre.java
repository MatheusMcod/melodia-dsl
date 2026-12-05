package melodia.musica;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Instrumentos (timbres) disponíveis no comando {@code instrumento}. */
public enum Timbre {
    SENO("seno"),
    QUADRADA("quadrada"),
    TRIANGULAR("triangular"),
    SERRA("serra"),
    PIANO("piano"),
    ORGAO("orgao");

    private final String nome;

    Timbre(String nome) {
        this.nome = nome;
    }

    public String nome() {
        return nome;
    }

    public static Optional<Timbre> porNome(String nome) {
        return Arrays.stream(values()).filter(t -> t.nome.equals(nome)).findFirst();
    }

    public static List<String> nomes() {
        return Arrays.stream(values()).map(Timbre::nome).toList();
    }
}
