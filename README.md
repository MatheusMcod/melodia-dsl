# Melodia

Melodia é uma linguagem de domínio específico (DSL) para **compor música com código**. Você
escreve um programa com variáveis, condicionais, laços e comandos musicais (`tocar`, `acorde`,
`pausa`, `bpm`, `instrumento`, `volume`). O compilador, escrito em Java com ANTLR4, faz as
análises léxica, sintática e semântica, executa o programa e gera um arquivo **`.wav`** que você
pode ouvir.

```text
// exemplos/validos/escala.mel (trecho)
bpm 160;
instrumento "piano";

nota atual = C4;
int grau = 0;

while grau < 7 {
    tocar atual, 1;
    if grau == 2 || grau == 6 {
        atual = atual + 1;      // semitom
    } else {
        atual = atual + 2;      // tom
    }
    grau = grau + 1;
}
```

```text
> .\melodia.cmd exemplos\validos\escala.mel
Escala de dó maior tocada, de C4 até C5 e de volta.
Música gerada em exemplos\validos\escala.wav (15 sons, 6.38 s).
```

## Sumário

- [Requisitos](#requisitos)
- [Como compilar e rodar](#como-compilar-e-rodar)
- [A linguagem](#a-linguagem)
- [Gramática](#gramática)
- [Como o compilador funciona](#como-o-compilador-funciona)
- [Exemplos](#exemplos)
- [Testes](#testes)
- [Estrutura do projeto](#estrutura-do-projeto)
- [Limitações](#limitações)

## Requisitos

- **Java 21** ou superior no `PATH` (`java -version`).
- Não é preciso instalar Maven nem ANTLR: o Maven Wrapper (`mvnw` / `mvnw.cmd`) baixa o Maven,
  e o `antlr4-maven-plugin` (ANTLR **4.13.2**) gera o lexer e o parser a partir da gramática
  durante o build.

## Como compilar e rodar

Compilar, rodar os testes e gerar o jar executável `target/melodia.jar`:

```powershell
.\mvnw.cmd clean package
```

```bash
./mvnw clean package        # Linux/macOS
```

Rodar um programa (gera o `.wav` ao lado do `.mel`):

```powershell
.\melodia.cmd exemplos\validos\brilha_estrelinha.mel
```

```bash
./melodia exemplos/validos/brilha_estrelinha.mel      # Linux/macOS
java -jar target/melodia.jar exemplos/validos/brilha_estrelinha.mel   # em qualquer sistema
```

Ouvir na hora, além de gravar:

```powershell
.\melodia.cmd exemplos\validos\progressao_acordes.mel --tocar
```

### Opções

| Opção | O que faz |
|---|---|
| `-o <arquivo>` | nome do `.wav` gerado (padrão: o nome do programa com `.wav`) |
| `--tocar` | toca a música nas caixas de som depois de gerar o arquivo |
| `--partitura` | mostra a lista de sons gerada pelo interpretador (início, duração, instrumento, notas) |
| `--tokens` | mostra os tokens da análise léxica e para |
| `--ast` | desenha a árvore sintática abstrata (AST) e para |
| `--check` | faz só as análises léxica, sintática e semântica, sem executar |
| `--ajuda` | mostra a ajuda |

Códigos de saída: `0` sucesso, `1` erro de compilação (léxico, sintático ou semântico), `2` erro
de execução, `3` erro de arquivo ou de áudio, `64` uso incorreto.

> Se os acentos aparecerem trocados no terminal do Windows, rode `chcp 65001` antes.

## A linguagem

### Tipos

| Tipo | Exemplos | Observação |
|---|---|---|
| `int` | `0`, `42`, `-3` | inteiro de 32 bits |
| `float` | `0.5`, `2.0`, `120.75` | real; o ponto precisa de dígitos dos dois lados |
| `string` | `"piano"`, `"Fim!"` | entre aspas duplas, numa linha só |
| `nota` | `C4`, `F#3`, `Bb2`, `A4` | tipo do domínio: letra (`A`–`G`), `#` ou `b` opcional, oitava (`0`–`8`) |

Comparações produzem um valor `bool`, que só pode ser usado em condições (não há variáveis bool).

### Variáveis e escopo

```text
int voltas = 0;          // declaração: tipo nome = valor;
voltas = voltas + 1;     // atribuição
float volumeAtual = 1;   // um int pode ser guardado em float (vira 1.0)
```

- Toda variável precisa ser declarada antes do uso, com um valor inicial.
- Cada bloco `{ ... }` abre um escopo novo. Uma variável declarada dentro do bloco deixa de
  existir quando ele termina. Blocos internos enxergam as variáveis de fora.
- Não pode declarar o mesmo nome duas vezes no mesmo escopo. Num bloco interno pode, e o
  compilador avisa que a variável de fora ficou escondida.
- Nomes aceitam letras acentuadas (`duração`), mas não podem ter a forma de uma nota (`C4`).

### Operadores

Da maior para a menor precedência:

| Operadores | Significado |
|---|---|
| `( )` | agrupamento |
| `-x`, `!x` | negativo, negação lógica |
| `*`, `/`, `%` | multiplicação, divisão, resto |
| `+`, `-` | soma, subtração |
| `<`, `<=`, `>`, `>=` | comparação |
| `==`, `!=` | igualdade |
| `&&` | e lógico (com curto-circuito) |
| `\|\|` | ou lógico (com curto-circuito) |

Regras de tipo (checadas antes de executar):

| Operação | Resultado | Exemplo |
|---|---|---|
| `int` com `int` (`+ - * / %`) | `int` | `7 / 2` é `3` (descarta a parte decimal) |
| `int` com `float` (`+ - * /`) | `float` | `7 / 2.0` é `3.5` |
| `string + string` | `string` | `"dó" + " ré"` |
| `nota + int`, `nota - int` | `nota` | `C4 + 7` é `G4` (transpõe em semitons) |
| `nota - nota` | `int` | `G4 - C4` é `7` (intervalo em semitons) |
| números ou notas com `< <= > >=` | `bool` | `C4 < D4` |
| mesmo tipo (ou números) com `== !=` | `bool` | `grau == 2` |
| `bool && bool`, `bool \|\| bool`, `!bool` | `bool` | `x > 0 && x < 10` |

Combinações fora da tabela são **erro semântico**: `"Faixa " + 1`, `C4 + E4`, `5.0 % 2`,
`int x = 2.5;`. Para mostrar texto e números juntos, separe por vírgula: `mostrar "x = ", x;`.

### Controle de fluxo

```text
if grau == 1 {
    raiz = C4;
} else if grau == 2 {
    raiz = G3;
} else {
    raiz = F3;
}

while tentativas < 3 {           // laço com condição
    tentativas = tentativas + 1;
}

repetir 4 {                      // laço com contagem (int)
    tocar C4, 0.5;
}
```

As condições de `if` e `while` precisam ser comparações. As chaves são obrigatórias.

### Comandos musicais

| Comando | Argumentos | O que faz |
|---|---|---|
| `bpm 120;` | número entre 20 e 400 | andamento em batidas por minuto (padrão 120) |
| `instrumento "piano";` | `"seno"`, `"quadrada"`, `"triangular"`, `"serra"`, `"piano"`, `"orgao"` | timbre dos próximos sons (padrão `"piano"`) |
| `volume 0.8;` | número entre 0 e 1 | volume dos próximos sons (padrão 0.8) |
| `tocar C4, 1;` | nota, duração em tempos | toca uma nota |
| `acorde [C4, E4, G4], 2;` | lista de notas, duração em tempos | toca várias notas juntas |
| `pausa 1;` | duração em tempos | silêncio |
| `mostrar "x = ", x;` | um ou mais valores | escreve no terminal |

A duração é medida em **tempos** (batidas): `1` é um tempo, `0.5` meio tempo, `2` dois tempos.
Com `bpm 120`, um tempo dura 0,5 s. O `bpm` pode mudar no meio da música.

Notas usam a notação americana: `C D E F G A B` = dó ré mi fá sol lá si. `C4` é o dó central
(MIDI 60, 261,63 Hz) e `A4` é o lá de 440 Hz. A faixa aceita vai de `C0` a `B8`.

### Comentários

`//` até o fim da linha.

## Gramática

A gramática completa está em
[`src/main/antlr4/melodia/parser/Melodia.g4`](src/main/antlr4/melodia/parser/Melodia.g4).

### Regras léxicas (tokens)

| Token | Definição | Exemplos |
|---|---|---|
| palavras-chave | `int float string nota if else while repetir bpm instrumento volume tocar acorde pausa mostrar` | |
| `NOTA` | `[A-G] ('#' \| 'b')? [0-8]` | `C4`, `F#3`, `Bb2` |
| `REAL` | `[0-9]+ '.' [0-9]+` | `0.5`, `120.0` |
| `INTEIRO` | `[0-9]+` | `0`, `42` |
| `TEXTO` | `'"' ~["\r\n]* '"'` | `"piano"` |
| `ID` | `[\p{L}_] [\p{L}\p{N}_]*` | `grau`, `duração`, `_x1` |
| operadores | `== != <= >= < > && \|\| ! = + - * / %` | |
| pontuação | `( ) { } [ ] , ;` | |
| `COMENTARIO` | `'//' ~[\r\n]*` (ignorado) | `// texto` |
| `ESPACO` | `[ \t\r\n]+` (ignorado) | |
| `TEXTO_ABERTO` | `'"' ~["\r\n]*` (erro léxico) | `"sem fim` |
| `ERRO` | qualquer outro caractere (erro léxico) | `@`, `$`, `&` sozinho |

`NOTA` vem antes de `ID` na gramática, então `C4` é uma nota, enquanto `C4x` e `H2` são nomes.
Palavras-chave têm prioridade sobre `ID`.

### Regras sintáticas

```antlr
programa    : instrucao* EOF ;

instrucao   : declaracao | atribuicao | condicional | enquanto | repeticao | comando ;

declaracao  : tipo ID '=' expr ';' ;
tipo        : 'int' | 'float' | 'string' | 'nota' ;
atribuicao  : ID '=' expr ';' ;
condicional : 'if' expr bloco ('else' (bloco | condicional))? ;
enquanto    : 'while' expr bloco ;
repeticao   : 'repetir' expr bloco ;
bloco       : '{' instrucao* '}' ;

comando     : 'bpm' expr ';'
            | 'instrumento' expr ';'
            | 'volume' expr ';'
            | 'tocar' expr ',' expr ';'
            | 'acorde' '[' expr (',' expr)* ']' ',' expr ';'
            | 'pausa' expr ';'
            | 'mostrar' expr (',' expr)* ';' ;

expr        : '(' expr ')'
            | ('-' | '!') expr
            | expr ('*' | '/' | '%') expr
            | expr ('+' | '-') expr
            | expr ('<' | '<=' | '>' | '>=') expr
            | expr ('==' | '!=') expr
            | expr '&&' expr
            | expr '||' expr
            | INTEIRO | REAL | TEXTO | NOTA | ID ;
```

A precedência dos operadores vem da ordem das alternativas de `expr`: o ANTLR trata as regras
recursivas à esquerda e dá prioridade às alternativas que aparecem primeiro. Os operadores
binários associam à esquerda (`10 - 4 - 3` é `(10 - 4) - 3`).

## Como o compilador funciona

```text
programa.mel
   │
   ├─ 1. AnalisadorLexico      texto → tokens               erros léxicos
   ├─ 2. AnalisadorSintatico   tokens → parse tree (ANTLR)  erros sintáticos
   ├─ 3. ConstrutorAst         parse tree → AST própria
   ├─ 4. AnalisadorSemantico   AST → tabela de símbolos     erros semânticos e avisos
   ├─ 5. Interpretador         AST → partitura (sons)       erros de execução
   ├─ 6. Sintetizador          partitura → amostras de áudio
   └─ 7. SaidaAudio            amostras → arquivo .wav (ou caixas de som)
```

Cada fase só roda se a anterior não encontrou erros. Todas reportam **todos** os erros que
acharem, não só o primeiro.

1. **Léxica** (`lexico/AnalisadorLexico`): o lexer gerado pelo ANTLR quebra o texto em tokens. A
   gramática tem tokens de erro (`ERRO`, `TEXTO_ABERTO`) que casam com qualquer coisa inválida.
   Esta fase percorre os tokens antes do parser e transforma cada um deles em **erro léxico**
   com linha e coluna, juntando caracteres inválidos vizinhos e dando dicas (`&` → use `&&`).
2. **Sintática** (`sintatico/AnalisadorSintatico`): o parser do ANTLR valida a estrutura. Um
   ouvinte de erros traduz as mensagens para português. Ele aponta o `;` esquecido na linha
   certa e reporta um erro por linha, para evitar cascata. Também dá dicas para palavra-chave
   digitada errado (`toca` → `tocar`), vírgula decimal (`0,5`), `=` no lugar de `==` e bloco
   sem chaves.
3. **AST** (`sintatico/ConstrutorAst`, `ast/`): a parse tree é convertida numa **árvore
   sintática abstrata própria**, feita de `record`s Java (`Programa`, `Instr`, `Expr`). Ela
   descarta parênteses, `;` e chaves, e guarda só o significado e a posição de cada nó. As fases
   seguintes não usam mais nada do ANTLR. A opção `--ast` desenha essa árvore.
4. **Semântica** (`semantico/`): percorre a AST inteira **antes de executar**, inclusive os dois
   lados de cada `if` e o corpo dos laços. Usa uma **tabela de símbolos com pilha de escopos**.
5. **Interpretador** (`execucao/`): executa a AST. Os comandos musicais acrescentam eventos
   (início e duração em segundos, notas, timbre e volume) a uma **partitura**, que é a
   representação intermediária entre a execução e o áudio.
6. **Áudio** (`audio/`): síntese aditiva. Cada nota vira uma onda na frequência da nota, com
   envelope de ataque e soltura. O resultado é normalizado e gravado em WAV PCM 16 bits /
   44,1 kHz, usando só o `javax.sound` do JDK.

### O que cada fase detecta

| Fase | Erros | Exemplo |
|---|---|---|
| Léxica | caractere inválido, texto sem fechar, inteiro grande demais | `tocar C4 @ 1;` |
| Sintática | `;` faltando, símbolo inesperado, bloco sem `{ }`, palavra-chave errada | `toca C4, 1;` |
| Semântica | variável não declarada (com sugestão de nome parecido), uso fora do escopo, redeclaração, tipos incompatíveis, condição que não é comparação, argumento de comando com tipo errado, instrumento inexistente, `bpm`/`volume` fora da faixa, duração ≤ 0, nota fora de C0–B8, divisão por zero literal | `string s = "a" + 1;` |
| Semântica (avisos) | variável nunca lida, variável que esconde outra, `while` com condição constante, `repetir` que nunca executa, acorde de uma nota só, programa sem som | `int sobra = 1;` |
| Execução | nota calculada fora da faixa, divisão por zero, estouro de `int`, laço infinito (mais de 100 000 voltas), música com mais de 10 minutos, valores calculados fora da faixa | `tocar B8 + 1, 1;` |

### Formato das mensagens

```text
erro semântico [linha 7, coluna 7]: a variável 'n' não existe neste ponto (está fora do escopo)
    7 | tocar n, 1;
      |       ^
      dica: ela foi declarada na linha 4 dentro de um bloco { } e só existe lá dentro; declare-a antes do bloco para usá-la aqui
```

```text
erro semântico [linha 5, coluna 11]: a variável 'inico' não foi declarada
    5 |     tocar inico, 1;
      |           ^^^^^
      dica: você quis dizer 'inicio'?
```

```text
erro de execução [linha 4, coluna 1]: o while passou de 100000 repetições; parece um laço infinito
    4 | while i < 10 {
      | ^^^^^
      dica: confira se a condição em algum momento fica falsa
```

## Exemplos

Programas válidos em [`exemplos/validos`](exemplos/validos):

| Arquivo | Mostra |
|---|---|
| `escala.mel` | escala de dó maior subindo e descendo com `while`, `if/else` e `nota + int` |
| `brilha_estrelinha.mel` | melodia tradicional na forma A-B-B-A com `float`, `while`, `if` e `repetir` |
| `progressao_acordes.mel` | progressão I-V-vi-IV com `else if`, `%`, acordes calculados e crescendo |
| `ritmo.mel` | batida com acento a cada 4 tempos, troca de timbre e de volume, `string` e `mostrar` |

Programas inválidos em [`exemplos/invalidos`](exemplos/invalidos). A primeira linha de cada um
diz o erro esperado (`// espera: semantico linha 4`), e o `ExemplosTest` confere isso:

| Fase | Arquivos |
|---|---|
| Léxica | `lexico_caractere_invalido`, `lexico_texto_sem_fechar` |
| Sintática | `sintatico_falta_ponto_e_virgula`, `sintatico_comando_digitado_errado`, `sintatico_bloco_sem_chaves` |
| Semântica | `semantico_variavel_nao_declarada`, `semantico_string_mais_int`, `semantico_fora_do_escopo`, `semantico_erro_em_ramo_nao_executado`, `semantico_instrumento_desconhecido`, `semantico_redeclaracao`, `semantico_int_recebe_float` |
| Execução | `execucao_nota_fora_da_faixa`, `execucao_laco_infinito`, `execucao_divisao_por_zero` |

## Testes

```powershell
.\mvnw.cmd test
```

| Classe | O que testa |
|---|---|
| `LexicoTest` | tokens, notas × nomes, comentários, erros léxicos com posição, formato com `^` |
| `SintaticoTest` | precedência e associatividade na AST, `else if`, comandos, mensagens e dicas sintáticas |
| `SemanticoTest` | escopos, tipos, regras musicais, sugestões, avisos, erros em ramos não executados |
| `InterpretadorTest` | tempo e bpm, acordes, laços, divisão inteira, notas, escopos, erros de execução |
| `AudioTest` | frequência (A4 = 440 Hz), silêncio, volume, saturação, formato do WAV |
| `ExemplosTest` | roda todos os programas de `exemplos/` |
| `LinhaDeComandoTest` | a linha de comando de ponta a ponta: códigos de saída e arquivos gerados |

## Estrutura do projeto

```text
src/main/antlr4/melodia/parser/Melodia.g4   gramática (lexer + parser)
src/main/java/melodia/
├── Main.java                 linha de comando
├── Compilador.java           encadeia as fases de análise
├── fonte/                    código-fonte e posições (linha, coluna)
├── erros/                    diagnósticos, formatação com ^ e sugestões (Levenshtein)
├── lexico/                   fase léxica
├── sintatico/                fase sintática e construção da AST
├── ast/                      nós da AST, tipos e impressão da árvore
├── semantico/                tabela de símbolos, escopos, regras de tipo, análise semântica
├── execucao/                 interpretador, valores, ambiente, partitura
├── musica/                   notas (MIDI, frequência), timbres, limites
└── audio/                    sintetizador e gravação/reprodução de WAV
src/test/java/melodia/        testes JUnit 5
exemplos/validos/             programas que funcionam
exemplos/invalidos/           programas com erro de cada fase
ETAPAS.md                     roteiro de construção, etapa por etapa
```

O projeto foi construído em etapas, uma por commit. O roteiro está em [ETAPAS.md](ETAPAS.md).

## Limitações

- Uma voz por vez: sons em sequência ou acordes; não há duas melodias independentes simultâneas.
- Não há funções definidas pelo usuário, vetores nem variáveis `bool`.
- Textos não têm sequências de escape (`\"`, `\n`).
- Limites de segurança: 100 000 voltas por laço, 100 000 sons e 10 minutos de música.
