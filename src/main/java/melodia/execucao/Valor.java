package melodia.execucao;

import java.math.BigDecimal;
import java.math.RoundingMode;

import melodia.ast.Tipo;
import melodia.musica.Nota;

/**
 * Valor calculado durante a execução. Ints e notas guardam um {@link Integer} (a nota é o número
 * MIDI), floats um {@link Double}, strings uma {@link String} e bools um {@link Boolean}.
 */
public record Valor(Tipo tipo, Object dado) {

    public static Valor inteiro(int v) {
        return new Valor(Tipo.INT, v);
    }

    public static Valor real(double v) {
        return new Valor(Tipo.FLOAT, v);
    }

    public static Valor texto(String v) {
        return new Valor(Tipo.STRING, v);
    }

    public static Valor nota(int midi) {
        return new Valor(Tipo.NOTA, midi);
    }

    public static Valor bool(boolean v) {
        return new Valor(Tipo.BOOL, v);
    }

    public double comoNumero() {
        return dado instanceof Integer i ? i : (Double) dado;
    }

    /** Para int e nota. */
    public int comoInt() {
        return (Integer) dado;
    }

    public String comoTexto() {
        return (String) dado;
    }

    public boolean comoBool() {
        return (Boolean) dado;
    }

    /** Como o valor aparece no {@code mostrar}. */
    @Override
    public String toString() {
        return switch (tipo) {
            case FLOAT -> formatarReal(comoNumero());
            case NOTA -> Nota.nome(comoInt());
            case BOOL -> comoBool() ? "verdadeiro" : "falso";
            default -> String.valueOf(dado);
        };
    }

    /** Até 6 casas decimais, sem zeros sobrando, mas sempre com ponto: 2.0, 0.3, 3.141593. */
    static String formatarReal(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return String.valueOf(v);
        }
        String s = BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return s.contains(".") ? s : s + ".0";
    }
}
