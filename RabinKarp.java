package alor;

public class RabinKarp {

    public static int search(String text, String pattern) {
        int n = text.length();
        int m = pattern.length();

        if (m > n)
            return -1;

        int prime = 101;
        int d = 256;

        int patternHash = 0;
        int textHash = 0;
        int h = 1;

        for (int i = 0; i < m - 1; i++)
            h = (h * d) % prime;

        for (int i = 0; i < m; i++) {
            patternHash = (d * patternHash + pattern.charAt(i)) % prime;
            textHash = (d * textHash + text.charAt(i)) % prime;
        }

        for (int i = 0; i <= n - m; i++) {
            if (patternHash == textHash) {
                int j;

                for (j = 0; j < m; j++) {
                    if (text.charAt(i + j) != pattern.charAt(j))
                        break;
                }

                if (j == m)
                    return i;
            }

            if (i < n - m) {
                textHash = (d * (textHash - text.charAt(i) * h)
                            + text.charAt(i + m)) % prime;

                if (textHash < 0)
                    textHash += prime;
            }
        }

        return -1;
    }
}