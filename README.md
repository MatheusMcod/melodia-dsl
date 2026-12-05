# Melodia

Melodia é uma DSL para compor músicas com código. O compilador, escrito em Java com ANTLR4,
analisa o programa (léxico, sintático e semântico) e o executa, gerando um arquivo `.wav`.

> Projeto em construção. O roteiro está em [ETAPAS.md](ETAPAS.md).

## Requisitos

- Java 21 ou superior no `PATH`.
- Não é preciso instalar o Maven: o projeto usa o Maven Wrapper (`mvnw` / `mvnw.cmd`).

## Como compilar

```powershell
.\mvnw.cmd clean package
```
