package melodia.semantico;

import static melodia.ast.Tipo.BOOL;
import static melodia.ast.Tipo.FLOAT;
import static melodia.ast.Tipo.INT;
import static melodia.ast.Tipo.NOTA;
import static melodia.ast.Tipo.STRING;

import java.util.Optional;

import melodia.ast.Tipo;

/**
 * Regras de tipos da linguagem. Usadas pela análise semântica para descobrir o tipo de cada
 * expressão e rejeitar combinações inválidas antes da execução.
 *
 * <pre>
 * int   op int    -> int        (+ - * / %; a divisão entre ints descarta a parte decimal)
 * int   op float  -> float      (+ - * /)
 * string + string -> string     (concatenação)
 * nota  + int     -> nota       (transpõe a nota em semitons: C4 + 7 = G4)
 * nota  - int     -> nota
 * nota  - nota    -> int        (intervalo em semitons: G4 - C4 = 7)
 * números ou notas com &lt; &lt;= &gt; &gt;=  -> bool
 * mesmo tipo (ou números) com == != -> bool
 * bool && bool, bool || bool, !bool -> bool
 * </pre>
 */
public final class RegrasTipos {

    private RegrasTipos() {
    }

    public static Optional<Tipo> binaria(String operador, Tipo a, Tipo b) {
        Tipo resultado = switch (operador) {
            case "+" -> soma(a, b);
            case "-" -> subtracao(a, b);
            case "*", "/" -> numerico(a, b);
            case "%" -> a == INT && b == INT ? INT : null;
            case "<", "<=", ">", ">=" -> (a.numerico() && b.numerico()) || (a == NOTA && b == NOTA) ? BOOL : null;
            case "==", "!=" -> a == b || (a.numerico() && b.numerico()) ? BOOL : null;
            case "&&", "||" -> a == BOOL && b == BOOL ? BOOL : null;
            default -> null;
        };
        return Optional.ofNullable(resultado);
    }

    public static Optional<Tipo> unaria(String operador, Tipo t) {
        Tipo resultado = switch (operador) {
            case "-" -> t.numerico() ? t : null;
            case "!" -> t == BOOL ? BOOL : null;
            default -> null;
        };
        return Optional.ofNullable(resultado);
    }

    /** Se um valor do tipo {@code origem} pode ser guardado numa variável do tipo {@code destino}. */
    public static boolean atribuivel(Tipo destino, Tipo origem) {
        return destino == origem || (destino == FLOAT && origem == INT);
    }

    private static Tipo numerico(Tipo a, Tipo b) {
        if (!a.numerico() || !b.numerico()) {
            return null;
        }
        return a == INT && b == INT ? INT : FLOAT;
    }

    private static Tipo soma(Tipo a, Tipo b) {
        if (a == STRING && b == STRING) {
            return STRING;
        }
        if ((a == NOTA && b == INT) || (a == INT && b == NOTA)) {
            return NOTA;
        }
        return numerico(a, b);
    }

    private static Tipo subtracao(Tipo a, Tipo b) {
        if (a == NOTA && b == INT) {
            return NOTA;
        }
        if (a == NOTA && b == NOTA) {
            return INT;
        }
        return numerico(a, b);
    }
}
