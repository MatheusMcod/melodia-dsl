package melodia.sintatico;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.TokenStream;

import melodia.erros.Diagnostico;
import melodia.erros.Fase;
import melodia.erros.Sugestoes;
import melodia.fonte.Pos;
import melodia.parser.MelodiaLexer;

/**
 * Recebe os erros do parser do ANTLR, traduz as mensagens para português, corrige a posição
 * de um ';' esquecido e acrescenta dicas.
 */
final class OuvinteErrosSintaticos extends BaseErrorListener {

    private static final int MAXIMO_DE_ERROS = 20;

    static final Set<String> PALAVRAS_CHAVE = Set.of("int", "float", "string", "nota", "if", "else", "while",
            "repetir", "bpm", "instrumento", "volume", "tocar", "acorde", "pausa", "mostrar");

    private static final Set<String> OPERADORES = Set.of("'*'", "'/'", "'%'", "'+'", "'-'", "'<'", "'<='", "'>'",
            "'>='", "'=='", "'!='", "'&&'", "'||'");

    private static final Pattern FALTOU = Pattern.compile("missing (.+?) at (.+)");
    private static final Pattern SOBROU = Pattern.compile("extraneous input (.+?) expecting (.+)");
    private static final Pattern TROCADO = Pattern.compile("mismatched input (.+?) expecting (.+)");
    private static final Pattern INVIAVEL = Pattern.compile("no viable alternative at input (.+)");

    private final TokenStream tokens;
    private final List<Diagnostico> erros = new ArrayList<>();

    OuvinteErrosSintaticos(TokenStream tokens) {
        this.tokens = tokens;
    }

    List<Diagnostico> erros() {
        return erros;
    }

    @Override
    public void syntaxError(Recognizer<?, ?> recognizer, Object simbolo, int linha, int coluna, String msg,
            RecognitionException e) {
        if (erros.size() >= MAXIMO_DE_ERROS) {
            return;
        }
        Token atual = (Token) simbolo;
        Token anterior = vizinho(atual, -1);
        Pos pos = Pos.de(atual);
        String mensagem;
        Matcher m;

        if ((m = FALTOU.matcher(msg)).matches()) {
            String falta = m.group(1);
            mensagem = "faltou " + falta + (falta.equals("';'") ? " no fim da instrução" : " antes de " + texto(atual));
            if (anterior != null) {
                pos = Pos.depoisDe(anterior);
            }
        } else if ((m = TROCADO.matcher(msg)).matches() || (m = SOBROU.matcher(msg)).matches()) {
            String esperado = esperado(m.group(2));
            if (esperado.equals("';'") && anterior != null && atual.getLine() > anterior.getLine()) {
                mensagem = "faltou ';' no fim da instrução";
                pos = Pos.depoisDe(anterior);
            } else if (atual.getType() == Token.EOF) {
                mensagem = "o programa terminou antes do esperado; esperava-se " + esperado;
            } else if (msg.startsWith("extraneous")) {
                mensagem = "símbolo inesperado " + texto(atual) + "; esperava-se " + esperado;
            } else {
                mensagem = "encontrado " + texto(atual) + ", mas esperava-se " + esperado;
            }
        } else if (INVIAVEL.matcher(msg).matches()) {
            mensagem = "não foi possível entender a instrução a partir de " + texto(atual);
        } else {
            mensagem = msg;
        }

        String dica = dica(atual, anterior, msg);

        // "toca C4, 1;": o problema real é a palavra desconhecida no início da instrução.
        Token palavra = palavraChaveDigitadaErrada(atual, anterior);
        if (palavra != null) {
            mensagem = "palavra desconhecida '" + palavra.getText() + "' no início da instrução";
            pos = Pos.de(palavra);
        }

        // Um erro por linha: os seguintes costumam ser consequência do primeiro.
        int linhaDoErro = pos.linha();
        if (erros.stream().anyMatch(d -> d.linha() == linhaDoErro)) {
            return;
        }
        erros.add(Diagnostico.erro(Fase.SINTATICO, pos, mensagem, dica));
    }

    /** Um nome no começo da linha, parecido com uma palavra-chave (como "toca" ou "Tocar"), ou null. */
    private Token palavraChaveDigitadaErrada(Token atual, Token anterior) {
        for (Token t : new Token[] {atual, anterior}) {
            if (t == null || t.getType() != MelodiaLexer.ID) {
                continue;
            }
            Token antes = vizinho(t, -1);
            boolean inicioDaLinha = antes == null || antes.getLine() < t.getLine();
            if (inicioDaLinha && Sugestoes.maisParecida(t.getText(), PALAVRAS_CHAVE).isPresent()) {
                return t;
            }
        }
        return null;
    }

    private String dica(Token atual, Token anterior, String msg) {
        if (atual.getType() == MelodiaLexer.ATRIBUICAO && msg.contains("'{'")) {
            return "para comparar valores use '=='";
        }
        Token seguinte = vizinho(atual, +1);
        if (atual.getType() == MelodiaLexer.VIRGULA && anterior != null && seguinte != null
                && anterior.getType() == MelodiaLexer.INTEIRO && seguinte.getType() == MelodiaLexer.INTEIRO) {
            return "números reais usam ponto, não vírgula: " + anterior.getText() + "." + seguinte.getText();
        }
        for (Token t : new Token[] {atual, anterior}) {
            if (t != null && t.getType() == MelodiaLexer.ID) {
                var sugestao = Sugestoes.maisParecida(t.getText(), PALAVRAS_CHAVE);
                if (sugestao.isPresent()) {
                    return "você quis dizer '" + sugestao.get() + "'?";
                }
            }
        }
        if (msg.startsWith("missing '{'") || msg.contains("expecting '{'") || msg.contains("expecting {'{'")) {
            return "os blocos de if, else, while e repetir ficam entre { e }";
        }
        if (atual.getType() == Token.EOF && msg.contains("'}'")) {
            return "algum bloco aberto com '{' não foi fechado com '}'";
        }
        return null;
    }

    private Token vizinho(Token token, int deslocamento) {
        int indice = token.getTokenIndex() + deslocamento;
        if (token.getTokenIndex() < 0 || indice < 0 || indice >= tokens.size()) {
            return null;
        }
        return tokens.get(indice);
    }

    private static String texto(Token token) {
        return token.getType() == Token.EOF ? "o fim do arquivo" : "'" + token.getText() + "'";
    }

    /** Traduz o conjunto de tokens esperados do ANTLR ("{';', ','}") para algo legível. */
    private static String esperado(String conjunto) {
        String s = conjunto.trim();
        List<String> itens = s.startsWith("{")
                ? Arrays.asList(s.substring(1, s.length() - 1).split(", "))
                : List.of(s);
        if (itens.contains("'tocar'") || itens.contains("'int'")) {
            return itens.contains("'}'") ? "uma instrução ou '}'" : "uma instrução";
        }
        if (itens.contains("ID") || itens.contains("INTEIRO") || itens.contains("NOTA")) {
            return "uma expressão (número, nota, texto, variável ou '(')";
        }
        List<String> semOperadores = itens.stream().filter(i -> !OPERADORES.contains(i)).toList();
        if (semOperadores.isEmpty()) {
            return "um operador";
        }
        return semOperadores.stream().map(OuvinteErrosSintaticos::descrever).collect(Collectors.joining(" ou "));
    }

    private static String descrever(String item) {
        return switch (item) {
            case "<EOF>" -> "o fim do arquivo";
            case "ID" -> "um nome";
            case "INTEIRO" -> "um número inteiro";
            case "REAL" -> "um número real";
            case "TEXTO" -> "um texto";
            case "NOTA" -> "uma nota";
            default -> item;
        };
    }
}
