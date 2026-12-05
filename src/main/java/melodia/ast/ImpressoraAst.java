package melodia.ast;

import java.util.ArrayList;
import java.util.List;

import melodia.musica.Nota;

/** Desenha a AST como árvore de texto (opção --ast). */
public final class ImpressoraAst {

    private record No(String rotulo, List<No> filhos) {

        No(String rotulo, No... filhos) {
            this(rotulo, List.of(filhos));
        }
    }

    private ImpressoraAst() {
    }

    public static String imprimir(Programa programa) {
        var raiz = new No("Programa", programa.instrucoes().stream().map(ImpressoraAst::no).toList());
        var sb = new StringBuilder(raiz.rotulo()).append('\n');
        desenharFilhos(raiz, "", sb);
        return sb.toString();
    }

    private static void desenharFilhos(No no, String prefixo, StringBuilder sb) {
        for (int i = 0; i < no.filhos().size(); i++) {
            No filho = no.filhos().get(i);
            boolean ultimo = i == no.filhos().size() - 1;
            sb.append(prefixo).append(ultimo ? "└── " : "├── ").append(filho.rotulo()).append('\n');
            desenharFilhos(filho, prefixo + (ultimo ? "    " : "│   "), sb);
        }
    }

    private static No no(Instr instr) {
        String linha = "  (linha " + instr.pos().linha() + ")";
        return switch (instr) {
            case Instr.Declaracao d -> new No("Declaração " + d.tipo() + " " + d.nome() + linha, no(d.valor()));
            case Instr.Atribuicao a -> new No("Atribuição " + a.nome() + linha, no(a.valor()));
            case Instr.Se s -> {
                var filhos = new ArrayList<No>();
                filhos.add(new No("condição", no(s.condicao())));
                filhos.add(bloco("então", s.entao()));
                if (!s.senao().isEmpty()) {
                    filhos.add(bloco("senão", s.senao()));
                }
                yield new No("Se" + linha, filhos);
            }
            case Instr.Enquanto e -> new No("Enquanto" + linha, new No("condição", no(e.condicao())),
                    bloco("corpo", e.corpo()));
            case Instr.Repetir r -> new No("Repetir" + linha, new No("vezes", no(r.vezes())),
                    bloco("corpo", r.corpo()));
            case Instr.Bpm b -> new No("Bpm" + linha, no(b.valor()));
            case Instr.Instrumento i -> new No("Instrumento" + linha, no(i.nome()));
            case Instr.Volume v -> new No("Volume" + linha, no(v.valor()));
            case Instr.Tocar t -> new No("Tocar" + linha, new No("nota", no(t.nota())),
                    new No("duração", no(t.duracao())));
            case Instr.Acorde a -> new No("Acorde" + linha,
                    new No("notas", a.notas().stream().map(ImpressoraAst::no).toList()),
                    new No("duração", no(a.duracao())));
            case Instr.Pausa p -> new No("Pausa" + linha, no(p.duracao()));
            case Instr.Mostrar m -> new No("Mostrar" + linha, m.partes().stream().map(ImpressoraAst::no).toList());
        };
    }

    private static No bloco(String rotulo, List<Instr> instrucoes) {
        if (instrucoes.isEmpty()) {
            return new No(rotulo + " (vazio)");
        }
        return new No(rotulo, instrucoes.stream().map(ImpressoraAst::no).toList());
    }

    private static No no(Expr expr) {
        return switch (expr) {
            case Expr.LitInteiro i -> new No("Inteiro " + i.valor());
            case Expr.LitReal r -> new No("Real " + r.valor());
            case Expr.LitTexto t -> new No("Texto \"" + t.valor() + "\"");
            case Expr.LitNota n -> new No("Nota " + n.texto() + " (MIDI " + n.midi() + ", "
                    + String.format(java.util.Locale.ROOT, "%.2f Hz", Nota.frequencia(n.midi())) + ")");
            case Expr.Variavel v -> new No("Variável " + v.nome());
            case Expr.Unaria u -> new No("Unária " + u.operador(), no(u.operando()));
            case Expr.Binaria b -> new No("Binária " + b.operador(), no(b.esquerda()), no(b.direita()));
        };
    }
}
