package persistencia;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Compactação LZW (Lempel-Ziv-Welch) sobre bytes, com códigos de 12 bits.
 * O dicionário começa com as 256 sequências de um byte e cresce até 4096 entradas;
 * depois de cheio, deixa de receber novas sequências (encoder e decoder seguem a mesma regra).
 * Os códigos são gravados em sequência de bits, sem desperdício de espaço.
 */
public final class LZW {
    private static final int BITS = 12;
    private static final int MAX_CODIGOS = 1 << BITS;

    private LZW() { }

    public static byte[] comprimir(byte[] entrada) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Map<Integer, Integer> dicionario = new HashMap<>();
        int proximo = 256;
        long acumulador = 0;
        int bits = 0;
        int atual = -1; // código da maior sequência já reconhecida

        for (byte b : entrada) {
            int simbolo = b & 0xFF;
            if (atual == -1) { atual = simbolo; continue; }
            int chave = (atual << 8) | simbolo;
            Integer codigo = dicionario.get(chave);
            if (codigo != null) {
                atual = codigo;
            } else {
                acumulador = (acumulador << BITS) | atual;
                bits += BITS;
                while (bits >= 8) {
                    saida.write((int) ((acumulador >> (bits - 8)) & 0xFF));
                    bits -= 8;
                }
                acumulador &= (1L << bits) - 1;
                if (proximo < MAX_CODIGOS) dicionario.put(chave, proximo++);
                atual = simbolo;
            }
        }
        if (atual != -1) {
            acumulador = (acumulador << BITS) | atual;
            bits += BITS;
            while (bits >= 8) {
                saida.write((int) ((acumulador >> (bits - 8)) & 0xFF));
                bits -= 8;
            }
            acumulador &= (1L << bits) - 1;
        }
        if (bits > 0) saida.write((int) ((acumulador << (8 - bits)) & 0xFF));
        return saida.toByteArray();
    }

    /** Descomprime {@code tamanhoOriginal} bytes a partir de {@code entrada[inicio..]}. */
    public static byte[] descomprimir(byte[] entrada, int inicio, int tamanhoOriginal) throws IOException {
        byte[] resultado = new byte[tamanhoOriginal];
        if (tamanhoOriginal == 0) return resultado;
        byte[][] tabela = new byte[MAX_CODIGOS][];
        for (int i = 0; i < 256; i++) tabela[i] = new byte[]{(byte) i};
        int proximo = 256;
        int posicao = inicio;
        long acumulador = 0;
        int bits = 0;
        int escritos = 0;
        byte[] anterior = null;

        while (escritos < tamanhoOriginal) {
            while (bits < BITS && posicao < entrada.length) {
                acumulador = (acumulador << 8) | (entrada[posicao++] & 0xFF);
                bits += 8;
            }
            if (bits < BITS) throw new IOException("Dados LZW truncados.");
            int codigo = (int) ((acumulador >> (bits - BITS)) & (MAX_CODIGOS - 1));
            bits -= BITS;
            acumulador &= (1L << bits) - 1;

            byte[] entradaTabela;
            if (anterior == null) {
                if (codigo >= 256) throw new IOException("Dados LZW corrompidos.");
                entradaTabela = tabela[codigo];
            } else if (codigo < proximo) {
                entradaTabela = tabela[codigo];
            } else if (codigo == proximo && proximo < MAX_CODIGOS) {
                // Caso especial: sequência ainda não registrada = anterior + primeiro byte de anterior.
                entradaTabela = new byte[anterior.length + 1];
                System.arraycopy(anterior, 0, entradaTabela, 0, anterior.length);
                entradaTabela[anterior.length] = anterior[0];
            } else {
                throw new IOException("Dados LZW corrompidos.");
            }
            if (escritos + entradaTabela.length > tamanhoOriginal) throw new IOException("Dados LZW corrompidos.");
            System.arraycopy(entradaTabela, 0, resultado, escritos, entradaTabela.length);
            escritos += entradaTabela.length;

            if (anterior != null && proximo < MAX_CODIGOS) {
                byte[] nova = new byte[anterior.length + 1];
                System.arraycopy(anterior, 0, nova, 0, anterior.length);
                nova[anterior.length] = entradaTabela[0];
                tabela[proximo++] = nova;
            }
            anterior = entradaTabela;
        }
        return resultado;
    }
}
