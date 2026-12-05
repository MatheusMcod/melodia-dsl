# Etapas do projeto Melodia

Roteiro de construção do compilador, dividido em etapas pequenas. Cada etapa termina com o
projeto compilando e os testes passando (`mvnw.cmd clean package`), e corresponde a um commit
no histórico do repositório.

| Etapa | Entrega | Pacotes / arquivos | Como verificar |
|---|---|---|---|
| 0 | Estrutura do projeto | `pom.xml`, Maven Wrapper, `melodia.cmd` | `mvnw.cmd package` gera `target/melodia.jar` |
| 1 | Gramática e análise léxica | `Melodia.g4`, `lexico/`, `erros/` | `melodia arquivo.mel --tokens`; caractere inválido vira **erro léxico** com linha e coluna |
| 2 | Análise sintática e AST própria | `sintatico/`, `ast/` | `melodia arquivo.mel --ast` imprime a árvore; erros sintáticos em português |
| 3 | Análise semântica | `semantico/` | `melodia arquivo.mel --check`; tabela de símbolos, escopos, tipos, checagens de domínio, avisos |
| 4 | Interpretador | `execucao/` | `melodia arquivo.mel --partitura` lista as notas geradas; erros de execução com linha |
| 5 | Backend de áudio | `audio/` | `melodia arquivo.mel` gera o `.wav`; `--tocar` toca nas caixas de som |
| 6 | Exemplos, testes dos exemplos e README | `exemplos/`, `README.md` | `ExemplosTest` roda todos os `.mel` válidos e inválidos |

## Checklist

- [x] **Etapa 0 — Estrutura**
  - [x] Projeto Maven com Java 21 e ANTLR 4.13.2 (`antlr4-maven-plugin`)
  - [x] Maven Wrapper (`mvnw`, `mvnw.cmd`) para não depender de Maven instalado
  - [x] Jar executável `target/melodia.jar` e atalhos `melodia.cmd` / `melodia`
- [ ] **Etapa 1 — Léxico**
  - [ ] Tokens: palavras-chave, `NOTA` (`C4`, `F#3`, `Bb2`), `INTEIRO`, `REAL`, `TEXTO`, `ID`, operadores
  - [ ] Comentários `//` e `/* */`
  - [ ] Tokens de erro (`ERRO`, `TEXTO_ABERTO`) tratados por uma fase léxica própria
  - [ ] Todos os erros léxicos do arquivo de uma vez, com linha, coluna e trecho marcado com `^`
- [ ] **Etapa 2 — Sintático + AST**
  - [ ] Listener de erros que traduz as mensagens do ANTLR para português
  - [ ] `;` esquecido apontado na linha certa (a do comando, não a seguinte)
  - [ ] Dica para palavra-chave digitada errado (`toca` → `tocar`)
  - [ ] AST própria com `record`s (`Expr`, `Instr`, `Programa`), independente da parse tree
  - [ ] Impressão da AST (`--ast`)
- [ ] **Etapa 3 — Semântico**
  - [ ] Tabela de símbolos com pilha de escopos
  - [ ] Variável não declarada (com sugestão de nome parecido), redeclaração, uso fora do escopo
  - [ ] Checagem de tipos (`string + int`, `int = 2.5`, condição não booleana, argumentos dos comandos)
  - [ ] Regras do domínio: `nota + int` transpõe, `nota - nota` dá o intervalo, instrumento válido, faixas de `bpm` e `volume`
  - [ ] Ramos que não executam também são verificados
  - [ ] Avisos: variável não usada, variável que esconde outra, programa sem som
- [ ] **Etapa 4 — Interpretador**
  - [ ] Execução da AST com ambiente de variáveis por escopo
  - [ ] Comandos do domínio geram uma partitura (lista de eventos com tempo em segundos)
  - [ ] Erros de execução com linha: nota fora da faixa, divisão por zero, laço infinito, música longa demais
- [ ] **Etapa 5 — Áudio**
  - [ ] Sintetizador com 6 timbres (`seno`, `quadrada`, `triangular`, `serra`, `piano`, `orgao`)
  - [ ] Envelope de ataque/soltura para evitar estalos; normalização contra saturação
  - [ ] Escrita de WAV (16 bits, 44,1 kHz) e reprodução direta (`--tocar`), só com o JDK
- [ ] **Etapa 6 — Exemplos e documentação**
  - [ ] Exemplos válidos demonstrando a linguagem
  - [ ] Exemplos inválidos para cada fase, com o erro esperado anotado na primeira linha
  - [ ] Teste automático que roda todos os exemplos
  - [ ] README com instruções de uso e a gramática detalhada

## Ideias para depois da entrega

- Transpilar para outro formato (MIDI ou partitura em texto ABC).
- Vozes simultâneas (`voz baixo { ... }`) mixadas no mesmo arquivo.
- Funções definidas pelo usuário (`motivo refrao() { ... }`).
