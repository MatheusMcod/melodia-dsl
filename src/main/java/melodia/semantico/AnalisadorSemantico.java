package melodia.semantico;

import static melodia.ast.Tipo.BOOL;
import static melodia.ast.Tipo.ERRO;
import static melodia.ast.Tipo.FLOAT;
import static melodia.ast.Tipo.INT;
import static melodia.ast.Tipo.NOTA;
import static melodia.ast.Tipo.STRING;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import melodia.ast.Expr;
import melodia.ast.Instr;
import melodia.ast.Programa;
import melodia.ast.Tipo;
import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.erros.Sugestoes;
import melodia.fonte.Pos;
import melodia.musica.Limites;
import melodia.musica.Nota;
import melodia.musica.Timbre;

/**
 * Fase semântica: percorre a AST inteira <b>antes</b> da execução, inclusive os dois lados de
 * cada {@code if} e o corpo dos laços, e verifica declarações, escopos, tipos e as regras do
 * domínio musical. Junta todos os erros e avisos em vez de parar no primeiro.
 */
public final class AnalisadorSemantico {

    private final TabelaSimbolos tabela = new TabelaSimbolos();
    private final List<Diagnostico> diagnosticos = new ArrayList<>();
    /** Variáveis cujo escopo já terminou: nome -> linha da declaração (para explicar erros de escopo). */
    private final Map<String, Integer> foraDeEscopo = new HashMap<>();
    private boolean produzSom;

    public List<Diagnostico> analisar(Programa programa) {
        tabela.abrirEscopo();
        programa.instrucoes().forEach(this::instrucao);
        fecharEscopo();
        if (!produzSom) {
            aviso(null, "o programa não toca nenhuma nota; o áudio gerado será silêncio",
                    "use 'tocar' ou 'acorde' para produzir som");
        }
        diagnosticos.sort(Comparator.comparingInt((Diagnostico d) -> d.pos() == null ? Integer.MAX_VALUE : d.linha())
                .thenComparingInt(d -> d.pos() == null ? 0 : d.pos().coluna()));
        return List.copyOf(diagnosticos);
    }

    // ------------------------------------------------------------------ instruções

    private void bloco(List<Instr> instrucoes) {
        tabela.abrirEscopo();
        instrucoes.forEach(this::instrucao);
        fecharEscopo();
    }

    private void fecharEscopo() {
        for (Simbolo s : tabela.fecharEscopo()) {
            foraDeEscopo.put(s.nome(), s.declaracao().linha());
            if (!s.usado()) {
                aviso(s.declaracao(), "a variável '" + s.nome() + "' é declarada mas seu valor nunca é usado", null);
            }
        }
    }

    private void instrucao(Instr instr) {
        switch (instr) {
            case Instr.Declaracao d -> declaracao(d);
            case Instr.Atribuicao a -> atribuicao(a);
            case Instr.Se s -> {
                exigir(s.condicao(), BOOL, "a condição do if");
                bloco(s.entao());
                if (!s.senao().isEmpty()) {
                    bloco(s.senao());
                }
            }
            case Instr.Enquanto e -> {
                exigir(e.condicao(), BOOL, "a condição do while");
                if (!usaVariavel(e.condicao())) {
                    aviso(e.condicao().pos(), "a condição do while não depende de nenhuma variável",
                            "assim o laço nunca executa ou nunca termina");
                }
                bloco(e.corpo());
            }
            case Instr.Repetir r -> {
                exigir(r.vezes(), INT, "o número de repetições");
                constante(r.vezes()).filter(v -> v <= 0)
                        .ifPresent(v -> aviso(r.vezes().pos(), "o bloco do repetir nunca vai executar", null));
                bloco(r.corpo());
            }
            case Instr.Bpm b -> {
                exigirNumero(b.valor(), "'bpm'");
                faixa(b.valor(), Limites.BPM_MINIMO, Limites.BPM_MAXIMO, "o bpm");
            }
            case Instr.Instrumento i -> instrumento(i);
            case Instr.Volume v -> {
                exigirNumero(v.valor(), "'volume'");
                faixa(v.valor(), Limites.VOLUME_MINIMO, Limites.VOLUME_MAXIMO, "o volume");
            }
            case Instr.Tocar t -> {
                produzSom = true;
                exigirNota(t.nota(), "'tocar'");
                duracao(t.duracao(), "'tocar'");
            }
            case Instr.Acorde a -> {
                produzSom = true;
                a.notas().forEach(n -> exigirNota(n, "'acorde'"));
                if (a.notas().size() < 2) {
                    aviso(a.pos(), "acorde com uma nota só", "para uma nota só use 'tocar'");
                }
                duracao(a.duracao(), "'acorde'");
            }
            case Instr.Pausa p -> duracao(p.duracao(), "'pausa'");
            case Instr.Mostrar m -> m.partes().forEach(this::tipo);
        }
    }

    private void declaracao(Instr.Declaracao d) {
        Tipo tipoValor = tipo(d.valor()); // antes de declarar: "int x = x + 1;" é erro
        Optional<Simbolo> noMesmoEscopo = tabela.noEscopoAtual(d.nome());
        if (noMesmoEscopo.isPresent()) {
            erro(d.pos(), "a variável '" + d.nome() + "' já foi declarada neste escopo, na linha "
                    + noMesmoEscopo.get().declaracao().linha(),
                    "para mudar o valor dela, escreva só: " + d.nome() + " = ...;");
        } else {
            tabela.buscar(d.nome()).ifPresent(externa -> aviso(d.pos(), "a variável '" + d.nome()
                    + "' esconde outra de mesmo nome declarada na linha " + externa.declaracao().linha(), null));
            tabela.declarar(new Simbolo(d.nome(), d.tipo(), d.pos()));
            foraDeEscopo.remove(d.nome());
        }
        verificarAtribuicao(d.tipo(), tipoValor, d.valor(), d.nome());
    }

    private void atribuicao(Instr.Atribuicao a) {
        Optional<Simbolo> simbolo = tabela.buscar(a.nome()); // escrever não conta como uso
        if (simbolo.isEmpty()) {
            erroNaoDeclarada(a.nome(), a.pos());
        }
        Tipo tipoValor = tipo(a.valor());
        simbolo.ifPresent(s -> verificarAtribuicao(s.tipo(), tipoValor, a.valor(), a.nome()));
    }

    private void verificarAtribuicao(Tipo destino, Tipo origem, Expr valor, String nome) {
        if (origem == ERRO || RegrasTipos.atribuivel(destino, origem)) {
            return;
        }
        String dica = null;
        if (destino == INT && origem == FLOAT) {
            dica = "int não guarda casas decimais; declare '" + nome + "' como float";
        } else if (destino == NOTA && origem == STRING) {
            dica = "notas são escritas sem aspas: C4, F#3, Bb2";
        } else if (destino == STRING && origem != STRING) {
            dica = "para exibir números junto com texto, use vírgulas no mostrar: mostrar \"valor: \", x;";
        }
        erro(valor.pos(), "não é possível guardar um valor " + origem + " na variável '" + nome
                + "', que é " + destino, dica);
    }

    private void instrumento(Instr.Instrumento i) {
        Tipo t = tipo(i.nome());
        if (t != STRING && t != ERRO) {
            erro(i.nome().pos(), "'instrumento' espera um texto com o nome do timbre, mas recebeu " + t,
                    "instrumentos disponíveis: " + String.join(", ", Timbre.nomes()));
            return;
        }
        if (i.nome() instanceof Expr.LitTexto texto && Timbre.porNome(texto.valor()).isEmpty()) {
            String dica = Sugestoes.maisParecida(texto.valor(), Timbre.nomes())
                    .map(s -> "você quis dizer \"" + s + "\"?")
                    .orElse("instrumentos disponíveis: " + String.join(", ", Timbre.nomes()));
            erro(texto.pos(), "instrumento desconhecido \"" + texto.valor() + "\"", dica);
        }
    }

    // ------------------------------------------------------------------ expressões

    /** Descobre o tipo de uma expressão, reportando os erros que encontrar. */
    private Tipo tipo(Expr expr) {
        return switch (expr) {
            case Expr.LitInteiro i -> INT;
            case Expr.LitReal r -> FLOAT;
            case Expr.LitTexto t -> STRING;
            case Expr.LitNota n -> {
                if (!Nota.naFaixa(n.midi())) {
                    erro(n.pos(), "a nota " + n.texto() + " está fora da faixa aceita (C0 a B8)", null);
                }
                yield NOTA;
            }
            case Expr.Variavel v -> {
                Optional<Simbolo> s = tabela.buscar(v.nome());
                if (s.isEmpty()) {
                    erroNaoDeclarada(v.nome(), v.pos());
                    yield ERRO;
                }
                s.get().marcarUso();
                yield s.get().tipo();
            }
            case Expr.Unaria u -> {
                Tipo t = tipo(u.operando());
                if (t == ERRO) {
                    yield ERRO;
                }
                Optional<Tipo> r = RegrasTipos.unaria(u.operador(), t);
                if (r.isEmpty()) {
                    erro(u.pos(), "o operador '" + u.operador() + "' não pode ser usado com " + t, null);
                    yield ERRO;
                }
                yield r.get();
            }
            case Expr.Binaria b -> binaria(b);
        };
    }

    private Tipo binaria(Expr.Binaria b) {
        Tipo a = tipo(b.esquerda());
        Tipo d = tipo(b.direita());
        if (a == ERRO || d == ERRO) {
            return ERRO; // o erro já foi reportado; evita mensagens em cascata
        }
        if ((b.operador().equals("/") || b.operador().equals("%"))
                && constante(b.direita()).filter(v -> v == 0).isPresent()) {
            erro(b.direita().pos(), "divisão por zero", null);
        }
        Optional<Tipo> r = RegrasTipos.binaria(b.operador(), a, d);
        if (r.isEmpty()) {
            erro(b.pos(), "o operador '" + b.operador() + "' não pode ser usado entre " + a + " e " + d,
                    dicaOperador(b.operador(), a, d));
            return ERRO;
        }
        return r.get();
    }

    private static String dicaOperador(String op, Tipo a, Tipo b) {
        if (op.equals("+") && (a == STRING || b == STRING)) {
            return "para juntar texto e números, separe-os por vírgula no mostrar: mostrar \"total: \", x;";
        }
        if (op.equals("+") && a == NOTA && b == NOTA) {
            return "notas não se somam; para transpor some um int (C4 + 7) e para o intervalo use '-' (G4 - C4)";
        }
        if (op.equals("%")) {
            return "o resto da divisão (%) só funciona entre ints";
        }
        if (op.equals("&&") || op.equals("||")) {
            return "&& e || ligam comparações, por exemplo: x > 0 && x < 10";
        }
        if (a == NOTA || b == NOTA) {
            return "com notas dá para somar/subtrair ints (transpor) e comparar com outras notas";
        }
        return null;
    }

    // ------------------------------------------------------------------ checagens auxiliares

    private void exigir(Expr expr, Tipo esperado, String contexto) {
        Tipo t = tipo(expr);
        if (t == ERRO || t == esperado) {
            return;
        }
        if (esperado == BOOL) {
            erro(expr.pos(), contexto + " precisa ser uma comparação (bool), mas é " + t,
                    "use uma comparação, por exemplo: x > 0");
        } else {
            erro(expr.pos(), contexto + " precisa ser " + esperado + ", mas é " + t, null);
        }
    }

    private void exigirNumero(Expr expr, String comando) {
        Tipo t = tipo(expr);
        if (t != ERRO && !t.numerico()) {
            erro(expr.pos(), comando + " espera um número, mas recebeu " + t, null);
        }
    }

    private void exigirNota(Expr expr, String comando) {
        Tipo t = tipo(expr);
        if (t == ERRO || t == NOTA) {
            return;
        }
        String dica = expr instanceof Expr.LitTexto texto && texto.valor().matches("[A-G][#b]?[0-8]")
                ? "notas são escritas sem aspas: " + texto.valor()
                : "notas são escritas como C4, F#3 ou Bb2";
        erro(expr.pos(), comando + " espera uma nota, mas recebeu " + t, dica);
    }

    private void duracao(Expr expr, String comando) {
        Tipo t = tipo(expr);
        if (t != ERRO && !t.numerico()) {
            erro(expr.pos(), "a duração de " + comando + " precisa ser um número de tempos, mas é " + t,
                    "1 = um tempo, 0.5 = meio tempo, 2 = dois tempos");
            return;
        }
        constante(expr).filter(v -> v <= 0)
                .ifPresent(v -> erro(expr.pos(), "a duração precisa ser maior que zero", null));
    }

    private void faixa(Expr expr, double minimo, double maximo, String nome) {
        constante(expr).filter(v -> v < minimo || v > maximo)
                .ifPresent(v -> erro(expr.pos(), nome + " precisa estar entre " + formatar(minimo) + " e "
                        + formatar(maximo) + ", mas é " + formatar(v), null));
    }

    private void erroNaoDeclarada(String nome, Pos pos) {
        Integer linha = foraDeEscopo.get(nome);
        if (linha != null) {
            erro(pos, "a variável '" + nome + "' não existe neste ponto (está fora do escopo)",
                    "ela foi declarada na linha " + linha + " dentro de um bloco { } e só existe lá dentro;"
                            + " declare-a antes do bloco para usá-la aqui");
            return;
        }
        String dica = Sugestoes.maisParecida(nome, tabela.nomesVisiveis())
                .map(s -> "você quis dizer '" + s + "'?")
                .orElse("declare a variável antes de usar, por exemplo: int " + nome + " = 0;");
        erro(pos, "a variável '" + nome + "' não foi declarada", dica);
    }

    /** Valor numérico de uma expressão literal (como {@code 2}, {@code 0.5} ou {@code -1}), se for uma. */
    private static Optional<Double> constante(Expr expr) {
        return switch (expr) {
            case Expr.LitInteiro i -> Optional.of((double) i.valor());
            case Expr.LitReal r -> Optional.of(r.valor());
            case Expr.Unaria u when u.operador().equals("-") -> constante(u.operando()).map(v -> -v);
            default -> Optional.empty();
        };
    }

    private static boolean usaVariavel(Expr expr) {
        return switch (expr) {
            case Expr.Variavel v -> true;
            case Expr.Unaria u -> usaVariavel(u.operando());
            case Expr.Binaria b -> usaVariavel(b.esquerda()) || usaVariavel(b.direita());
            default -> false;
        };
    }

    private static String formatar(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%s", v);
    }

    private void erro(Pos pos, String mensagem, String dica) {
        diagnosticos.add(Diagnostico.erro(Fase.SEMANTICO, pos, mensagem, dica));
    }

    private void aviso(Pos pos, String mensagem, String dica) {
        diagnosticos.add(Diagnostico.aviso(Fase.SEMANTICO, pos, mensagem, dica));
    }
}
