package melodia.sintatico;

import java.util.List;

import melodia.ast.Expr;
import melodia.ast.Instr;
import melodia.ast.Programa;
import melodia.ast.Tipo;
import melodia.fonte.Pos;
import melodia.musica.Nota;
import melodia.parser.MelodiaParser.BinariaContext;
import melodia.parser.MelodiaParser.BlocoContext;
import melodia.parser.MelodiaParser.CmdAcordeContext;
import melodia.parser.MelodiaParser.CmdBpmContext;
import melodia.parser.MelodiaParser.CmdInstrumentoContext;
import melodia.parser.MelodiaParser.CmdMostrarContext;
import melodia.parser.MelodiaParser.CmdPausaContext;
import melodia.parser.MelodiaParser.CmdTocarContext;
import melodia.parser.MelodiaParser.CmdVolumeContext;
import melodia.parser.MelodiaParser.ComandoContext;
import melodia.parser.MelodiaParser.CondicionalContext;
import melodia.parser.MelodiaParser.ExprContext;
import melodia.parser.MelodiaParser.InstrucaoContext;
import melodia.parser.MelodiaParser.LitInteiroContext;
import melodia.parser.MelodiaParser.LitNotaContext;
import melodia.parser.MelodiaParser.LitRealContext;
import melodia.parser.MelodiaParser.LitTextoContext;
import melodia.parser.MelodiaParser.ParentesesContext;
import melodia.parser.MelodiaParser.ProgramaContext;
import melodia.parser.MelodiaParser.UnariaContext;
import melodia.parser.MelodiaParser.VariavelContext;

/**
 * Converte a parse tree do ANTLR na AST própria do compilador.
 *
 * <p>A AST descarta o que só importa para a sintaxe (parênteses, ';', chaves, palavras-chave) e
 * guarda só o significado: tipos, nomes, operadores, valores já convertidos e a posição de cada
 * nó no código. As fases seguintes (semântica e execução) trabalham apenas com a AST.
 */
public final class ConstrutorAst {

    public Programa construir(ProgramaContext ctx) {
        return new Programa(instrucoes(ctx.instrucao()));
    }

    private List<Instr> instrucoes(List<InstrucaoContext> lista) {
        return lista.stream().map(this::instrucao).toList();
    }

    private List<Instr> bloco(BlocoContext ctx) {
        return instrucoes(ctx.instrucao());
    }

    private Instr instrucao(InstrucaoContext ctx) {
        if (ctx.declaracao() != null) {
            var d = ctx.declaracao();
            return new Instr.Declaracao(Tipo.porNome(d.tipo().getText()), d.ID().getText(), expr(d.expr()),
                    Pos.de(d.ID().getSymbol()));
        }
        if (ctx.atribuicao() != null) {
            var a = ctx.atribuicao();
            return new Instr.Atribuicao(a.ID().getText(), expr(a.expr()), Pos.de(a.ID().getSymbol()));
        }
        if (ctx.condicional() != null) {
            return condicional(ctx.condicional());
        }
        if (ctx.enquanto() != null) {
            var e = ctx.enquanto();
            return new Instr.Enquanto(expr(e.expr()), bloco(e.bloco()), Pos.de(e.getStart()));
        }
        if (ctx.repeticao() != null) {
            var r = ctx.repeticao();
            return new Instr.Repetir(expr(r.expr()), bloco(r.bloco()), Pos.de(r.getStart()));
        }
        return comando(ctx.comando());
    }

    private Instr condicional(CondicionalContext ctx) {
        List<Instr> senao;
        if (ctx.condicional() != null) {
            senao = List.of(condicional(ctx.condicional()));
        } else if (ctx.bloco().size() > 1) {
            senao = bloco(ctx.bloco(1));
        } else {
            senao = List.of();
        }
        return new Instr.Se(expr(ctx.expr()), bloco(ctx.bloco(0)), senao, Pos.de(ctx.getStart()));
    }

    private Instr comando(ComandoContext ctx) {
        Pos pos = Pos.de(ctx.getStart());
        return switch (ctx) {
            case CmdBpmContext c -> new Instr.Bpm(expr(c.expr()), pos);
            case CmdInstrumentoContext c -> new Instr.Instrumento(expr(c.expr()), pos);
            case CmdVolumeContext c -> new Instr.Volume(expr(c.expr()), pos);
            case CmdTocarContext c -> new Instr.Tocar(expr(c.expr(0)), expr(c.expr(1)), pos);
            case CmdAcordeContext c -> {
                List<ExprContext> todas = c.expr();
                List<Expr> notas = todas.subList(0, todas.size() - 1).stream().map(this::expr).toList();
                yield new Instr.Acorde(notas, expr(todas.get(todas.size() - 1)), pos);
            }
            case CmdPausaContext c -> new Instr.Pausa(expr(c.expr()), pos);
            case CmdMostrarContext c -> new Instr.Mostrar(c.expr().stream().map(this::expr).toList(), pos);
            default -> throw new IllegalStateException("comando sem conversão para a AST: " + ctx.getText());
        };
    }

    private Expr expr(ExprContext ctx) {
        Pos pos = Pos.intervalo(ctx.getStart(), ctx.getStop());
        return switch (ctx) {
            case ParentesesContext c -> expr(c.expr());
            case UnariaContext c -> new Expr.Unaria(c.op.getText(), expr(c.expr()), pos);
            case BinariaContext c -> new Expr.Binaria(c.op.getText(), expr(c.esq), expr(c.dir), pos);
            case LitInteiroContext c -> new Expr.LitInteiro(Integer.parseInt(c.getText()), pos);
            case LitRealContext c -> new Expr.LitReal(Double.parseDouble(c.getText()), pos);
            case LitTextoContext c -> {
                String texto = c.getText();
                yield new Expr.LitTexto(texto.substring(1, texto.length() - 1), pos);
            }
            case LitNotaContext c -> new Expr.LitNota(Nota.midi(c.getText()), c.getText(), pos);
            case VariavelContext c -> new Expr.Variavel(c.getText(), pos);
            default -> throw new IllegalStateException("expressão sem conversão para a AST: " + ctx.getText());
        };
    }
}
