package persistencia;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;

/**
 * Backup completo: todos os arquivos (dados e índices) da pasta de dados são
 * concatenados e compactados com LZW em um único arquivo.
 *
 * Formato: MAGIC | int n | n x (UTF caminho relativo, long tamanho) | long total | long crc32 | fluxo LZW.
 * Os arquivos devem estar fechados (sem escrita pendente) durante a operação.
 */
public final class Backup {
    private static final byte[] MAGIC = "AED3BKP1".getBytes(StandardCharsets.US_ASCII);

    private Backup() { }

    public static final class Resultado {
        public final int arquivos;
        public final long tamanhoOriginal;
        public final long tamanhoCompactado;

        Resultado(int arquivos, long tamanhoOriginal, long tamanhoCompactado) {
            this.arquivos = arquivos;
            this.tamanhoOriginal = tamanhoOriginal;
            this.tamanhoCompactado = tamanhoCompactado;
        }

        /** Taxa de compressão (economia) em %: 1 - compactado/original. */
        public double taxaCompressao() {
            return tamanhoOriginal == 0 ? 0 : (1.0 - (double) tamanhoCompactado / tamanhoOriginal) * 100.0;
        }

        /** Razão original/compactado. */
        public double razao() {
            return tamanhoCompactado == 0 ? 0 : (double) tamanhoOriginal / tamanhoCompactado;
        }

        public String descricao() {
            return String.format("%d arquivo(s)%nTamanho original: %d bytes%nTamanho compactado: %d bytes%n"
                + "Taxa de compressão: %.2f%% (razão %.2f:1)",
                arquivos, tamanhoOriginal, tamanhoCompactado, taxaCompressao(), razao());
        }
    }

    public static Resultado compactar(Path pastaDados, Path destino) throws IOException {
        Path pasta = pastaDados.toAbsolutePath().normalize();
        Path alvo = destino.toAbsolutePath().normalize();
        List<Path> arquivos;
        try (Stream<Path> s = Files.walk(pasta)) {
            arquivos = s.filter(Files::isRegularFile)
                .filter(p -> !p.toAbsolutePath().normalize().equals(alvo))
                .sorted().collect(Collectors.toList());
        }
        ByteArrayOutputStream cabecalho = new ByteArrayOutputStream();
        DataOutputStream cab = new DataOutputStream(cabecalho);
        ByteArrayOutputStream conteudo = new ByteArrayOutputStream();
        cab.write(MAGIC);
        cab.writeInt(arquivos.size());
        for (Path arquivo : arquivos) {
            byte[] bytes = Files.readAllBytes(arquivo);
            cab.writeUTF(pasta.relativize(arquivo).toString().replace('\\', '/'));
            cab.writeLong(bytes.length);
            conteudo.write(bytes);
        }
        byte[] total = conteudo.toByteArray();
        CRC32 crc = new CRC32();
        crc.update(total);
        cab.writeLong(total.length);
        cab.writeLong(crc.getValue());
        cab.write(LZW.comprimir(total));
        cab.flush();
        byte[] saida = cabecalho.toByteArray();
        Path pai = alvo.getParent();
        if (pai != null) Files.createDirectories(pai);
        Files.write(alvo, saida);
        return new Resultado(arquivos.size(), total.length, saida.length);
    }

    /**
     * Restaura os arquivos do backup em {@code pastaDados}. O backup é lido e validado por inteiro
     * (formato, caminhos e CRC) antes de qualquer arquivo existente ser alterado.
     */
    public static Resultado restaurar(Path origem, Path pastaDados) throws IOException {
        byte[] bytes = Files.readAllBytes(origem);
        Path pasta = pastaDados.toAbsolutePath().normalize();
        List<String> nomes = new ArrayList<>();
        List<Long> tamanhos = new ArrayList<>();
        byte[] total;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            byte[] magic = new byte[MAGIC.length];
            in.readFully(magic);
            if (!Arrays.equals(magic, MAGIC)) throw new IOException("Arquivo de backup inválido.");
            int n = in.readInt();
            if (n < 0 || n > 100000) throw new IOException("Arquivo de backup inválido.");
            for (int i = 0; i < n; i++) {
                String nome = in.readUTF();
                long tamanho = in.readLong();
                if (tamanho < 0) throw new IOException("Arquivo de backup inválido.");
                nomes.add(nome);
                tamanhos.add(tamanho);
            }
            long tamanhoTotal = in.readLong();
            long crcEsperado = in.readLong();
            if (tamanhoTotal < 0 || tamanhoTotal > Integer.MAX_VALUE) throw new IOException("Arquivo de backup inválido.");
            int inicioLzw = bytes.length - in.available();
            total = LZW.descomprimir(bytes, inicioLzw, (int) tamanhoTotal);
            CRC32 crc = new CRC32();
            crc.update(total);
            if (crc.getValue() != crcEsperado) throw new IOException("Backup corrompido (CRC não confere).");
        }
        long soma = 0;
        List<Path> destinos = new ArrayList<>();
        for (int i = 0; i < nomes.size(); i++) {
            Path d = pasta.resolve(nomes.get(i)).normalize();
            if (nomes.get(i).isEmpty() || !d.startsWith(pasta) || d.equals(pasta))
                throw new IOException("Caminho inválido no backup: " + nomes.get(i));
            destinos.add(d);
            soma += tamanhos.get(i);
        }
        if (soma != total.length) throw new IOException("Backup inconsistente.");

        // Validação concluída: substitui integralmente o conteúdo atual da pasta de dados.
        if (Files.isDirectory(pasta)) {
            List<Path> existentes;
            try (Stream<Path> s = Files.walk(pasta)) {
                existentes = s.filter(Files::isRegularFile).collect(Collectors.toList());
            }
            for (Path p : existentes) Files.delete(p);
        }
        int posicao = 0;
        for (int i = 0; i < destinos.size(); i++) {
            int tam = (int) (long) tamanhos.get(i);
            Files.createDirectories(destinos.get(i).getParent());
            Files.write(destinos.get(i), Arrays.copyOfRange(total, posicao, posicao + tam));
            posicao += tam;
        }
        return new Resultado(destinos.size(), total.length, bytes.length);
    }
}
