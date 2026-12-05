package melodia.ast;

/** Tipos da linguagem. {@code BOOL} só existe como resultado de comparações; {@code ERRO} evita erros em cascata. */
public enum Tipo {
    INT("int"),
    FLOAT("float"),
    STRING("string"),
    NOTA("nota"),
    BOOL("bool"),
    ERRO("<erro>");

    private final String nome;

    Tipo(String nome) {
        this.nome = nome;
    }

    public boolean numerico() {
        return this == INT || this == FLOAT;
    }

    public static Tipo porNome(String nome) {
        return switch (nome) {
            case "int" -> INT;
            case "float" -> FLOAT;
            case "string" -> STRING;
            case "nota" -> NOTA;
            default -> throw new IllegalArgumentException("tipo desconhecido: " + nome);
        };
    }

    @Override
    public String toString() {
        return nome;
    }
}
