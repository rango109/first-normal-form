import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

/**
 * Normalize と Denormalize の両方で使う、TSVの入出力と検証の共通処理。
 */
public final class TsvUtil {

    /** 列の区切り文字(タブ)。 */
    public static final String COLUMN_SEPARATOR = "\t";

    /** 1つのセルに複数の値を入れるときの区切り文字(半角コロン)。 */
    public static final String VALUE_SEPARATOR = ":";

    /** 出力の改行文字。OSによらず同じ出力になるよう LF に固定する。 */
    public static final String LINE_SEPARATOR = "\n";

    /** ASCII印字可能文字の範囲(0x20-0x7e)の下限。 */
    private static final char MIN_PRINTABLE = 0x20;

    /** ASCII印字可能文字の範囲(0x20-0x7e)の上限。 */
    private static final char MAX_PRINTABLE = 0x7e;

    /**
     * インスタンスを作らせないためのコンストラクタ。
     * このクラスは static メソッドだけを提供する。
     */
    private TsvUtil() {
    }

    /**
     * 標準入力を1行ずつ読むためのリーダーを開く。
     *
     * 文字コードに ISO-8859-1 を指定しているのは、1バイトをそのまま1文字として
     * 読むためである。ASCII以外のバイトが文字化けせずに届くので、
     * validateCell で「範囲外の文字」として正しく検出できる。
     *
     * @return 標準入力のリーダー
     */
    public static BufferedReader openStdin() {
        return new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.ISO_8859_1));
    }

    /**
     * 標準出力へ書くためのライターを開く。
     *
     * System.out を使わず、標準出力のファイル記述子を直接開いている。
     * System.out (PrintStream) は書き込みの失敗を例外にせず内部に隠すため、
     * 出力先が閉じられた場合やディスクに空きがない場合でも、呼び出し側が失敗に
     * 気づけない。直接開けば、失敗が IOException として呼び出し側に届く。
     *
     * 出力する文字は検証済みのASCII文字だけなので、文字コードは US-ASCII とする。
     *
     * @return 標準出力のライター
     */
    public static BufferedWriter openStdout() {
        return new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(FileDescriptor.out),
                        StandardCharsets.US_ASCII));
    }

    /**
     * 1行をタブで区切ってセルの配列にする。
     *
     * split の第2引数に -1 を渡しているのは、行末の空のセルを捨てさせないため
     * である。(指定しないと "a\t" が1列として扱われてしまう。)
     *
     * @param line 改行を含まない1行
     * @return セルの配列。空行の場合は空文字のセル1つになる
     */
    public static String[] splitColumns(String line) {
        return line.split(COLUMN_SEPARATOR, -1);
    }

    /**
     * セルの文字数と文字の種類が仕様の範囲内であることを確認する。
     *
     * @param cell       確認するセルの内容
     * @param maxLength  セルに許される最大の文字数
     * @param lineNumber セルがある行の番号(エラーメッセージ用)
     * @throws TsvFormatException 文字数が上限を超える場合、
     *                            またはASCII印字可能文字以外を含む場合
     */
    public static void validateCell(String cell, int maxLength, int lineNumber)
            throws TsvFormatException {
        // セルの文字数が上限を超えている場合はエラーとする。
        if (cell.length() > maxLength) {
            throw new TsvFormatException(lineNumber,
                    "cell has " + cell.length() + " characters (max " + maxLength + ")");
        }

        // セルの全ての文字が、ASCII印字可能文字(0x20-0x7e)であることを確認する。
        for (int i = 0; i < cell.length(); i++) {
            char c = cell.charAt(i);

            // 範囲外の文字が1つでもあればエラーとし、その文字コードを知らせる。
            if (c < MIN_PRINTABLE || c > MAX_PRINTABLE) {
                throw new TsvFormatException(lineNumber,
                        "cell contains a non-printable or non-ASCII character (0x"
                                + Integer.toHexString(c) + ")");
            }
        }
    }
}
