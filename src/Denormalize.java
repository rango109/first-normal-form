import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 課題2: 第1正規化の逆変換を行うプログラム。
 *
 * 標準入力から「キー」と「値」の2列のTSVデータを読み込み、同じキーを持つ値を
 * 半角コロン(:)で連結して、標準出力へTSVで出力する。
 *
 * 使い方:
 *   java -cp out Denormalize < input.tsv > output.tsv
 *
 * コマンドライン引数:
 *   なし。(入力は標準入力、出力は標準出力を使う。)
 *
 * 終了コード:
 *   0 = 正常終了
 *   1 = 入力が仕様の制限に違反している(理由を標準エラー出力に表示する)
 *   2 = 入出力に失敗した
 *
 * 仕様の解釈と、仕様から逸脱している点は README.md にまとめている。
 */
public class Denormalize {

    /** 列数(1列目がキー、2列目が値)。 */
    private static final int COLUMNS = 2;

    /** 行の最大数。 */
    private static final int MAX_LINES = 1000;

    /** 1つのキーにグループ化される値の最大数。 */
    private static final int MAX_VALUES_PER_KEY = 10;

    /** 1つのセルの最大文字数。 */
    private static final int MAX_CELL_LENGTH = 100;

    /**
     * プログラムの入口。標準入力を逆変換して標準出力へ書く。
     *
     * @param args コマンドライン引数(使用しない)
     */
    public static void main(String[] args) {
        // try-with-resources により、正常時もエラー時も出力が確実にフラッシュされる。
        try (BufferedReader reader = TsvUtil.openStdin();
             BufferedWriter writer = TsvUtil.openStdout()) {
            Map<String, List<String>> valuesByKey = readAndGroup(reader);
            writeGroups(valuesByKey, writer);
        } catch (TsvFormatException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        } catch (IOException e) {
            System.err.println("I/O error: " + e.getMessage());
            System.exit(2);
        }
    }

    /**
     * TSVデータを全て読み、キーごとに値をまとめる。
     *
     * 同じキーの値は入力の最後まで読まないと揃わないため、全体をメモリに持つ。
     * (行数の上限が1000行なので、メモリの使用量は問題にならない。)
     *
     * 戻り値に TreeMap を使っているのは、キーを辞書順(文字コード順)に並べて
     * 出力するためである。課題の出力例がキーの辞書順になっていることに合わせた。
     * 値は入力に出てきた順のまま List に追加し、重複も取り除かない。
     *
     * @param reader 入力のTSVデータ
     * @return キーから値のリストへの対応(キーの辞書順)
     * @throws TsvFormatException 入力が仕様の制限に違反している場合
     * @throws IOException        読み込みに失敗した場合
     */
    static Map<String, List<String>> readAndGroup(BufferedReader reader)
            throws TsvFormatException, IOException {
        Map<String, List<String>> valuesByKey = new TreeMap<>();
        int lineNumber = 0;
        String line;

        // 入力の終わりまで、1行ずつ「検証 → キーのグループに値を追加」を行う。
        while ((line = reader.readLine()) != null) {
            lineNumber++;

            // 行数が上限を超えた時点でエラーとする。(残りの行は読まない。)
            if (lineNumber > MAX_LINES) {
                throw new TsvFormatException(lineNumber,
                        "too many lines (max " + MAX_LINES + ")");
            }

            // 列数が2(キーと値)でない行はエラーとする。
            String[] cells = TsvUtil.splitColumns(line);
            if (cells.length != COLUMNS) {
                throw new TsvFormatException(lineNumber,
                        "has " + cells.length + " columns (expected " + COLUMNS + ")");
            }

            String key = cells[0];
            String value = cells[1];
            validateCell(key, lineNumber);
            validateCell(value, lineNumber);

            // このキーの値のリストを取り出す。初めて出てきたキーなら空のリストを作る。
            List<String> values = valuesByKey.get(key);
            if (values == null) {
                values = new ArrayList<>();
                valuesByKey.put(key, values);
            }

            // すでに上限の数の値があるキーに、さらに値を追加しようとした場合は
            // エラーとする。
            if (values.size() == MAX_VALUES_PER_KEY) {
                throw new TsvFormatException(lineNumber,
                        "key \"" + key + "\" has more than "
                                + MAX_VALUES_PER_KEY + " values");
            }
            values.add(value);
        }
        return valuesByKey;
    }

    /**
     * キーまたは値のセルが、仕様の制限と、このプログラム独自の制限を満たすことを
     * 確認する。
     *
     * 【仕様からの逸脱】半角コロンを含むセルはエラーとする。
     * 仕様上は半角コロンもセルに使える文字だが、そのまま出力すると、
     * 第1正規化のプログラムに通したときに余計に分割されてしまい、
     * 「元のデータが出力される」という要件を満たせなくなるためである。
     *
     * @param cell       確認するセルの内容
     * @param lineNumber セルがある行の番号(エラーメッセージ用)
     * @throws TsvFormatException セルが制限に違反している場合
     */
    private static void validateCell(String cell, int lineNumber)
            throws TsvFormatException {
        TsvUtil.validateCell(cell, MAX_CELL_LENGTH, lineNumber);

        // 半角コロンを含むセルはエラーとする。(理由は上の【仕様からの逸脱】を参照。)
        if (cell.contains(TsvUtil.VALUE_SEPARATOR)) {
            throw new TsvFormatException(lineNumber,
                    "cell contains ':' which cannot be restored by Normalize");
        }
    }

    /**
     * キーごとにまとめた値を、「キー<TAB>値1:値2:...」の形で1行ずつ出力する。
     *
     * @param valuesByKey キーから値のリストへの対応
     * @param writer      出力先
     * @throws IOException 書き込みに失敗した場合
     */
    private static void writeGroups(Map<String, List<String>> valuesByKey,
            BufferedWriter writer) throws IOException {
        // マップの並び順(キーの辞書順)に、1つのキーにつき1行を出力する。
        for (Map.Entry<String, List<String>> entry : valuesByKey.entrySet()) {
            writer.write(entry.getKey());
            writer.write(TsvUtil.COLUMN_SEPARATOR);
            writer.write(String.join(TsvUtil.VALUE_SEPARATOR, entry.getValue()));
            writer.write(TsvUtil.LINE_SEPARATOR);
        }
    }
}
