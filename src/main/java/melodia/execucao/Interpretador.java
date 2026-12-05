package melodia.execucao;

import static melodia.ast.Tipo.FLOAT;
import static melodia.ast.Tipo.INT;
import static melodia.ast.Tipo.NOTA;
import static melodia.ast.Tipo.STRING;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;
import java.util.stream.Collectors;

import melodia.ast.Expr;
import melodia.ast.Instr;
import melodia.ast.Programa;
import melodia.ast.Tipo;
import melodia.fonte.Pos;
import melodia.musica.Limites;
import melodia.musica.Nota;
import melodia.musica.Timbre;

/**
 * Backend: interpretador que percorre a AST e executa o programa.
 *
 * <p>Os comandos musicais não tocam nada diretamente: eles acrescentam eventos a uma
 * {@link Partitura}, com o instante e a duração de cada som em segundos. O sintetizador
 * transforma a partitura em áudio depois. Assume que a análise semântica já aprovou o programa;
 * o que só dá para saber executando (valores calculados) é checado aqui e vira {@link ErroExecucao}.
 */
public final class Interpretador {

    public static final int LIMITE_DE_REPETICOES = 100_000;
    public static final int LIMITE_DE_SONS = 100_000;
    public static final double DURACAO_MAXIMA_SEGUNDOS = 600;

    private final PrintStream saida;
    private final Ambiente ambiente = new Ambiente();
    private final List<EventoSom> eventos = new ArrayList<>();

    // Estado musical atual, alterado pelos comandos bpm, instrumento e volume.
    private double bpm = 120;
    private double volume = 0.8;
    private Timbre timbre = Timbre.PIANO;
    private double agora = 0;

    public Interpretador(PrintStream saida) {
        this.saida = saida;
    }

    public Partitura executar(Programa programa) {
        bloco(programa.instrucoes());
        return new Partitura(List.copyOf(eventos), agora);
    }

    // ------------------------------------------------------------------ instruções

    private void bloco(List<Instr> instrucoes) {
        ambiente.abrir();
        try {
            for (Instr instr : instrucoes) {
                executar(instr);
            }
        } finally {
            ambiente.fechar();
        }
    }

    private void executar(Instr instr) {
        switch (instr) {
            case Instr.Declaracao d -> ambiente.declarar(d.nome(), d.tipo(), converter(avaliar(d.valor()), d.tipo()));
            case Instr.Atribuicao a -> {
                Ambiente.Variavel v = ambiente.buscar(a.nome());
                v.valor = converter(avaliar(a.valor()), v.tipo);
            }
            case Instr.Se s -> {
                if (avaliar(s.condicao()).comoBool()) {
                    bloco(s.entao());
                } else if (!s.senao().isEmpty()) {
                    bloco(s.senao());
                }
            }
            case Instr.Enquanto e -> {
                int voltas = 0;
                while (avaliar(e.condicao()).comoBool()) {
                    if (++voltas > LIMITE_DE_REPETICOES) {
                        throw new ErroExecucao(e.pos(), "o while passou de " + LIMITE_DE_REPETICOES
                                + " repetições; parece um laço infinito",
                                "confira se a condição em algum momento fica falsa");
                    }
                    bloco(e.corpo());
                }
            }
            case Instr.Repetir r -> {
                int vezes = avaliar(r.vezes()).comoInt();
                if (vezes < 0 || vezes > LIMITE_DE_REPETICOES) {
                    throw new ErroExecucao(r.vezes().pos(), "o repetir precisa de um número entre 0 e "
                            + LIMITE_DE_REPETICOES + ", mas recebeu " + vezes);
                }
                for (int i = 0; i < vezes; i++) {
                    bloco(r.corpo());
                }
            }
            case Instr.Bpm b -> bpm = naFaixa(b.valor(), Limites.BPM_MINIMO, Limites.BPM_MAXIMO, "o bpm");
            case Instr.Volume v -> volume = naFaixa(v.valor(), Limites.VOLUME_MINIMO, Limites.VOLUME_MAXIMO,
                    "o volume");
            case Instr.Instrumento i -> {
                String nome = avaliar(i.nome()).comoTexto();
                timbre = Timbre.porNome(nome).orElseThrow(() -> new ErroExecucao(i.nome().pos(),
                        "instrumento desconhecido \"" + nome + "\"",
                        "instrumentos disponíveis: " + String.join(", ", Timbre.nomes())));
            }
            case Instr.Tocar t -> soar(List.of(avaliar(t.nota()).comoInt()), tempos(t.duracao()), t.pos());
            case Instr.Acorde a -> soar(a.notas().stream().map(n -> avaliar(n).comoInt()).toList(),
                    tempos(a.duracao()), a.pos());
            case Instr.Pausa p -> avancar(segundos(tempos(p.duracao())), p.pos());
            case Instr.Mostrar m -> saida.println(m.partes().stream()
                    .map(parte -> avaliar(parte).toString())
                    .collect(Collectors.joining()));
        }
    }

    private void soar(List<Integer> notas, double tempos, Pos pos) {
        if (eventos.size() >= LIMITE_DE_SONS) {
            throw new ErroExecucao(pos, "a música passou de " + LIMITE_DE_SONS + " sons");
        }
        double duracao = segundos(tempos);
        eventos.add(new EventoSom(agora, duracao, notas, timbre, volume, pos.linha()));
        avancar(duracao, pos);
    }

    private void avancar(double duracao, Pos pos) {
        agora += duracao;
        if (agora > DURACAO_MAXIMA_SEGUNDOS) {
            throw new ErroExecucao(pos, "a música passou de " + (int) (DURACAO_MAXIMA_SEGUNDOS / 60) + " minutos",
                    "confira os laços e as durações");
        }
    }

    /** Converte tempos (batidas) para segundos usando o bpm atual. */
    private double segundos(double tempos) {
        return tempos * 60.0 / bpm;
    }

    private double tempos(Expr duracao) {
        double v = avaliar(duracao).comoNumero();
        if (v <= 0) {
            throw new ErroExecucao(duracao.pos(), "a duração precisa ser maior que zero, mas é "
                    + Valor.formatarReal(v));
        }
        return v;
    }

    private double naFaixa(Expr expr, double minimo, double maximo, String nome) {
        double v = avaliar(expr).comoNumero();
        if (v < minimo || v > maximo) {
            throw new ErroExecucao(expr.pos(), nome + " precisa estar entre " + (int) minimo + " e " + (int) maximo
                    + ", mas é " + Valor.formatarReal(v));
        }
        return v;
    }

    private static Valor converter(Valor valor, Tipo destino) {
        return destino == FLOAT && valor.tipo() == INT ? Valor.real(valor.comoInt()) : valor;
    }

    // ------------------------------------------------------------------ expressões

    private Valor avaliar(Expr expr) {
        return switch (expr) {
            case Expr.LitInteiro i -> Valor.inteiro(i.valor());
            case Expr.LitReal r -> Valor.real(r.valor());
            case Expr.LitTexto t -> Valor.texto(t.valor());
            case Expr.LitNota n -> Valor.nota(n.midi());
            case Expr.Variavel v -> ambiente.buscar(v.nome()).valor;
            case Expr.Unaria u -> {
                Valor x = avaliar(u.operando());
                if (u.operador().equals("!")) {
                    yield Valor.bool(!x.comoBool());
                }
                yield x.tipo() == INT ? Valor.inteiro(inteiro(u.pos(), 0, x.comoInt(), Math::subtractExact))
                        : Valor.real(-x.comoNumero());
            }
            case Expr.Binaria b -> binaria(b);
        };
    }

    private Valor binaria(Expr.Binaria b) {
        // && e || só avaliam o lado direito se precisarem (curto-circuito)
        if (b.operador().equals("&&")) {
            return Valor.bool(avaliar(b.esquerda()).comoBool() && avaliar(b.direita()).comoBool());
        }
        if (b.operador().equals("||")) {
            return Valor.bool(avaliar(b.esquerda()).comoBool() || avaliar(b.direita()).comoBool());
        }
        Valor a = avaliar(b.esquerda());
        Valor d = avaliar(b.direita());
        return switch (b.operador()) {
            case "+" -> soma(a, d, b.pos());
            case "-" -> subtracao(a, d, b.pos());
            case "*" -> aritmetica(a, d, b.pos(), Math::multiplyExact, a.comoNumero() * d.comoNumero());
            case "/" -> {
                verificarDivisor(d, b.direita());
                yield aritmetica(a, d, b.pos(), (x, y) -> x / y, a.comoNumero() / d.comoNumero());
            }
            case "%" -> {
                verificarDivisor(d, b.direita());
                yield Valor.inteiro(a.comoInt() % d.comoInt());
            }
            case "<" -> Valor.bool(a.comoNumero() < d.comoNumero());
            case "<=" -> Valor.bool(a.comoNumero() <= d.comoNumero());
            case ">" -> Valor.bool(a.comoNumero() > d.comoNumero());
            case ">=" -> Valor.bool(a.comoNumero() >= d.comoNumero());
            case "==" -> Valor.bool(iguais(a, d));
            case "!=" -> Valor.bool(!iguais(a, d));
            default -> throw new IllegalStateException("operador desconhecido: " + b.operador());
        };
    }

    private Valor soma(Valor a, Valor d, Pos pos) {
        if (a.tipo() == STRING) {
            return Valor.texto(a.comoTexto() + d.comoTexto());
        }
        if (a.tipo() == NOTA) {
            return transpor(a.comoInt() + d.comoInt(), pos);
        }
        if (d.tipo() == NOTA) {
            return transpor(d.comoInt() + a.comoInt(), pos);
        }
        return aritmetica(a, d, pos, Math::addExact, a.comoNumero() + d.comoNumero());
    }

    private Valor subtracao(Valor a, Valor d, Pos pos) {
        if (a.tipo() == NOTA && d.tipo() == NOTA) {
            return Valor.inteiro(a.comoInt() - d.comoInt());
        }
        if (a.tipo() == NOTA) {
            return transpor(a.comoInt() - d.comoInt(), pos);
        }
        return aritmetica(a, d, pos, Math::subtractExact, a.comoNumero() - d.comoNumero());
    }

    /** int com int usa a operação inteira (detectando estouro); se algum for float, usa o resultado real. */
    private static Valor aritmetica(Valor a, Valor d, Pos pos, IntBinaryOperator inteira, double real) {
        if (a.tipo() == INT && d.tipo() == INT) {
            return Valor.inteiro(inteiro(pos, a.comoInt(), d.comoInt(), inteira));
        }
        return Valor.real(real);
    }

    private static int inteiro(Pos pos, int a, int b, IntBinaryOperator operacao) {
        try {
            return operacao.applyAsInt(a, b);
        } catch (ArithmeticException e) {
            throw new ErroExecucao(pos, "o resultado não cabe em um int (estouro)", "use float para valores muito grandes");
        }
    }

    private static void verificarDivisor(Valor divisor, Expr expr) {
        if (divisor.comoNumero() == 0) {
            throw new ErroExecucao(expr.pos(), "divisão por zero");
        }
    }

    private static Valor transpor(int midi, Pos pos) {
        if (!Nota.naFaixa(midi)) {
            throw new ErroExecucao(pos, "a nota resultante, " + Nota.nome(midi) + ", fica fora da faixa aceita (C0 a B8)");
        }
        return Valor.nota(midi);
    }

    private static boolean iguais(Valor a, Valor d) {
        if (a.tipo().numerico() && d.tipo().numerico()) {
            return a.comoNumero() == d.comoNumero();
        }
        return a.dado().equals(d.dado());
    }
}
