/*
 * Gramática da linguagem Melodia.
 *
 * O ANTLR gera a partir deste arquivo o lexer (MelodiaLexer) e o parser (MelodiaParser).
 * A parse tree produzida pelo parser é convertida em uma AST própria (pacote melodia.ast)
 * antes das análises semânticas e da execução.
 */
grammar Melodia;

// =====================================================================
// Regras sintáticas
// =====================================================================

programa
    : instrucao* EOF
    ;

instrucao
    : declaracao
    | atribuicao
    | condicional
    | enquanto
    | repeticao
    | comando
    ;

declaracao
    : tipo ID '=' expr ';'
    ;

tipo
    : 'int'
    | 'float'
    | 'string'
    | 'nota'
    ;

atribuicao
    : ID '=' expr ';'
    ;

condicional
    : 'if' expr bloco ('else' (bloco | condicional))?
    ;

enquanto
    : 'while' expr bloco
    ;

repeticao
    : 'repetir' expr bloco
    ;

bloco
    : '{' instrucao* '}'
    ;

// Instruções nativas do domínio musical
comando
    : 'bpm' expr ';'                                    # CmdBpm
    | 'instrumento' expr ';'                            # CmdInstrumento
    | 'volume' expr ';'                                 # CmdVolume
    | 'tocar' expr ',' expr ';'                         # CmdTocar
    | 'acorde' '[' expr (',' expr)* ']' ',' expr ';'    # CmdAcorde
    | 'pausa' expr ';'                                  # CmdPausa
    | 'mostrar' expr (',' expr)* ';'                    # CmdMostrar
    ;

// Expressões, da maior para a menor precedência
expr
    : '(' expr ')'                                      # Parenteses
    | op=('-' | '!') expr                               # Unaria
    | esq=expr op=('*' | '/' | '%') dir=expr            # Binaria
    | esq=expr op=('+' | '-') dir=expr                  # Binaria
    | esq=expr op=('<' | '<=' | '>' | '>=') dir=expr    # Binaria
    | esq=expr op=('==' | '!=') dir=expr                # Binaria
    | esq=expr op='&&' dir=expr                         # Binaria
    | esq=expr op='||' dir=expr                         # Binaria
    | INTEIRO                                           # LitInteiro
    | REAL                                              # LitReal
    | TEXTO                                             # LitTexto
    | NOTA                                              # LitNota
    | ID                                                # Variavel
    ;

// =====================================================================
// Regras léxicas
// =====================================================================

// Tipos
TIPO_INT    : 'int' ;
TIPO_FLOAT  : 'float' ;
TIPO_STRING : 'string' ;
TIPO_NOTA   : 'nota' ;

// Controle de fluxo
IF      : 'if' ;
ELSE    : 'else' ;
WHILE   : 'while' ;
REPETIR : 'repetir' ;

// Comandos do domínio
BPM         : 'bpm' ;
INSTRUMENTO : 'instrumento' ;
VOLUME      : 'volume' ;
TOCAR       : 'tocar' ;
ACORDE      : 'acorde' ;
PAUSA       : 'pausa' ;
MOSTRAR     : 'mostrar' ;

// Operadores e pontuação
IGUAL          : '==' ;
DIFERENTE      : '!=' ;
MENOR_IGUAL    : '<=' ;
MAIOR_IGUAL    : '>=' ;
MENOR          : '<' ;
MAIOR          : '>' ;
E_LOGICO       : '&&' ;
OU_LOGICO      : '||' ;
NAO            : '!' ;
ATRIBUICAO     : '=' ;
MAIS           : '+' ;
MENOS          : '-' ;
VEZES          : '*' ;
DIVIDIDO       : '/' ;
RESTO          : '%' ;
ABRE_PAR       : '(' ;
FECHA_PAR      : ')' ;
ABRE_CHAVE     : '{' ;
FECHA_CHAVE    : '}' ;
ABRE_COLCHETE  : '[' ;
FECHA_COLCHETE : ']' ;
VIRGULA        : ',' ;
PONTO_VIRGULA  : ';' ;

// Literais. NOTA vem antes de ID: "C4" é nota, não variável.
NOTA    : [A-G] ('#' | 'b')? [0-8] ;
REAL    : DIGITO+ '.' DIGITO+ ;
INTEIRO : DIGITO+ ;
TEXTO   : '"' ~["\r\n]* '"' ;
ID      : [\p{L}_] [\p{L}\p{N}_]* ;

// Ignorados
COMENTARIO : '//' ~[\r\n]* -> skip ;
ESPACO     : [ \t\r\n]+ -> skip ;

// Tokens de erro: nunca chegam ao parser, a fase léxica (AnalisadorLexico) os transforma
// em mensagens de erro léxico com linha e coluna.
TEXTO_ABERTO : '"' ~["\r\n]* ;
ERRO         : . ;

fragment DIGITO : [0-9] ;
