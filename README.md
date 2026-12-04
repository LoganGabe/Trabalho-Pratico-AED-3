# Catálogo de Jogos

Trabalho Prático de **Algoritmos e Estruturas de Dados III**, do curso de Engenharia de Computação da **PUC Minas**.

**Integrantes:** Gabriel El-dine, Gabriel Logan e Kleber Rhuan.

## Sobre o projeto

O trabalho é um catálogo de jogos inspirado em plataformas de distribuição digital, como a Steam. Sua proposta é organizar informações sobre jogos, publicadoras e desenvolvedoras, permitindo cadastrar, consultar, editar e excluir registros e relacionar cada jogo aos estúdios responsáveis pelo seu desenvolvimento.

A aplicação possui interface gráfica em Java Swing e permite consultar os relacionamentos e ordenar o catálogo. O trabalho aplica conceitos da disciplina, como persistência em arquivos binários, Hash Extensível, Árvore B+ e ordenação externa.

## Requisitos

- **JDK 11 ou superior**, com `java` e `javac` da mesma instalação disponíveis no PATH.
- Ambiente gráfico para abrir a aplicação.

Não é necessário instalar bibliotecas externas. Os dados ficam na pasta `dados/` do diretório de execução e são preservados entre execuções. Use uma única instância da aplicação por base de dados.

## Como executar

1. Abra a pasta do projeto no **VS Code**, com o **Extension Pack for Java** instalado.
2. Abra o arquivo `src/Main.java`.
3. Clique em **Run** acima do método `main` para abrir a interface gráfica.

## Fase IV: compactação, backup e pesquisa por padrão

### Backup e restauração (LZW)
- Os botões **Gerar backup (LZW)** e **Restaurar backup** ficam no topo da janela principal.
- O backup reúne **todos os arquivos da pasta `dados/`** (dados `.db` e índices `.dir`, `.bkt` e árvores B+) em **um único arquivo** compactado com **LZW** (códigos de 12 bits, implementado em `src/persistencia/LZW.java`; container em `src/persistencia/Backup.java`).
- Ao gerar o backup, os arquivos são fechados, compactados e reabertos. Uma mensagem mostra tamanho original, tamanho compactado e taxa de compressão.
- A restauração valida o arquivo por inteiro (formato, caminhos e CRC32) antes de substituir `dados/`; depois reabre o catálogo, que continua funcionando normalmente.

### Pesquisa por padrão (KMP)
- Na aba **Jogos**, o botão **Pesquisar por nome (KMP)** pede um padrão e lista os jogos cujo **nome** o contém (sem distinguir maiúsculas/acentos).
- O algoritmo Knuth-Morris-Pratt está em `src/persistencia/KMP.java` e é usado em `ServicoJogo.pesquisarPorNome`; nenhuma função pronta de busca (`contains`, `indexOf`, regex) é usada na pesquisa. O filtro local das listas de resultados também usa KMP.

### Compilar e executar pela linha de comando
```
javac --release 11 -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out Main
```
Testes: `tests/run-tests.sh` (ou `tests/run-tests.ps1`), que inclui `BackupTest` (LZW, KMP e backup/restauração).
