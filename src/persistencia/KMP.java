package persistencia;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Casamento de padrões Knuth-Morris-Pratt, implementado manualmente
 * (não usa String.contains/indexOf/regex para a busca).
 */
public final class KMP {
    private KMP() { }

    /** Tabela de prefixos: tabela[i] = tamanho do maior prefixo que também é sufixo de padrao[0..i]. */
    public static int[] tabelaPrefixos(String padrao) {
        int[] pi = new int[padrao.length()];
        int k = 0;
        for (int i = 1; i < padrao.length(); i++) {
            while (k > 0 && padrao.charAt(i) != padrao.charAt(k)) k = pi[k - 1];
            if (padrao.charAt(i) == padrao.charAt(k)) k++;
            pi[i] = k;
        }
        return pi;
    }

    /** Posições iniciais de todas as ocorrências (inclusive sobrepostas) do padrão no texto. */
    public static List<Integer> buscar(String texto, String padrao) {
        List<Integer> posicoes = new ArrayList<>();
        int m = padrao.length();
        if (m == 0 || texto.length() < m) return posicoes;
        int[] pi = tabelaPrefixos(padrao);
        int k = 0;
        for (int i = 0; i < texto.length(); i++) {
            while (k > 0 && texto.charAt(i) != padrao.charAt(k)) k = pi[k - 1];
            if (texto.charAt(i) == padrao.charAt(k)) k++;
            if (k == m) {
                posicoes.add(i - m + 1);
                k = pi[k - 1];
            }
        }
        return posicoes;
    }

    /** Verdadeiro se o padrão ocorre no texto (padrão vazio casa com tudo). */
    public static boolean contem(String texto, String padrao) {
        int m = padrao.length();
        if (m == 0) return true;
        if (texto.length() < m) return false;
        int[] pi = tabelaPrefixos(padrao);
        int k = 0;
        for (int i = 0; i < texto.length(); i++) {
            while (k > 0 && texto.charAt(i) != padrao.charAt(k)) k = pi[k - 1];
            if (texto.charAt(i) == padrao.charAt(k)) k++;
            if (k == m) return true;
        }
        return false;
    }

    /** Minúsculas e sem acentos, para a pesquisa ignorar caixa e acentuação. */
    public static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** Pesquisa sem distinção de caixa/acentos usando KMP. */
    public static boolean contemIgnorandoCaixa(String texto, String padrao) {
        return contem(normalizar(texto), normalizar(padrao));
    }
}
