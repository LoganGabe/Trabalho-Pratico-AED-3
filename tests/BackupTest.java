import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import persistencia.Backup;
import persistencia.KMP;
import persistencia.LZW;

/** Testa LZW, KMP e o ciclo backup/restauração usando apenas pastas temporárias. */
public class BackupTest {
    private static void verificar(boolean valor, String mensagem) {
        if (!valor) throw new AssertionError(mensagem);
    }

    private static void lzw(byte[] dados) throws Exception {
        byte[] comprimido = LZW.comprimir(dados);
        verificar(Arrays.equals(dados, LZW.descomprimir(comprimido, 0, dados.length)), "LZW ida e volta");
    }

    public static void main(String[] args) throws Exception {
        lzw(new byte[0]);
        lzw(new byte[]{7});
        lzw("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa".getBytes(StandardCharsets.UTF_8));
        lzw("TOBEORNOTTOBEORTOBEORNOT".getBytes(StandardCharsets.UTF_8));
        byte[] aleatorio = new byte[50000];
        new Random(42).nextBytes(aleatorio);
        lzw(aleatorio); // força o dicionário a encher
        byte[] repetitivo = new byte[100000];
        for (int i = 0; i < repetitivo.length; i++) repetitivo[i] = (byte) (i % 37);
        lzw(repetitivo);
        verificar(LZW.comprimir(repetitivo).length < repetitivo.length / 4, "LZW deve compactar dados repetitivos");

        verificar(KMP.buscar("abababab", "abab").equals(Arrays.asList(0, 2, 4)), "KMP ocorrências sobrepostas");
        verificar(KMP.buscar("abc", "d").isEmpty(), "KMP sem ocorrência");
        verificar(KMP.contem("The Witcher 3", "Witcher"), "KMP contem");
        verificar(KMP.contemIgnorandoCaixa("Pokémon Azul", "POKEMON"), "KMP ignora caixa e acento");
        verificar(!KMP.contemIgnorandoCaixa("Zelda", "link"), "KMP não encontra");

        Path base = Files.createTempDirectory("aed3-backup");
        Path dados = base.resolve("dados");
        Files.createDirectories(dados.resolve("indices"));
        Files.write(dados.resolve("a.db"), "conteúdo do arquivo A".getBytes(StandardCharsets.UTF_8));
        Files.write(dados.resolve("indices/b.bkt"), aleatorio);
        Files.write(dados.resolve("indices/vazio.dir"), new byte[0]);
        Path arquivoBackup = base.resolve("backup.lzw");
        Backup.Resultado r = Backup.compactar(dados, arquivoBackup);
        verificar(r.arquivos == 3, "Número de arquivos no backup");
        Files.write(dados.resolve("a.db"), "alterado".getBytes(StandardCharsets.UTF_8));
        Files.delete(dados.resolve("indices/b.bkt"));
        Files.write(dados.resolve("lixo.db"), new byte[]{1});
        Backup.restaurar(arquivoBackup, dados);
        verificar(Arrays.equals(Files.readAllBytes(dados.resolve("a.db")), "conteúdo do arquivo A".getBytes(StandardCharsets.UTF_8)), "Restaurar a.db");
        verificar(Arrays.equals(Files.readAllBytes(dados.resolve("indices/b.bkt")), aleatorio), "Restaurar b.bkt");
        verificar(Files.size(dados.resolve("indices/vazio.dir")) == 0, "Restaurar arquivo vazio");
        verificar(!Files.exists(dados.resolve("lixo.db")), "Restauração remove arquivos que não estão no backup");

        byte[] corrompido = Files.readAllBytes(arquivoBackup);
        corrompido[corrompido.length - 1] ^= 0x55;
        Files.write(base.resolve("ruim.lzw"), corrompido);
        try { Backup.restaurar(base.resolve("ruim.lzw"), dados); throw new AssertionError("Backup corrompido aceito"); }
        catch (java.io.IOException esperado) { }
        verificar(Files.exists(dados.resolve("a.db")), "Dados preservados quando o backup é inválido");
        System.out.println("PASS BackupTest: LZW, KMP e backup/restauração");
    }
}
