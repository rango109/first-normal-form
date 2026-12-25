import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;

/**
 * 課題1: 第1正規化を行うプログラム。
 *
 * 標準入力からTSVデータを読み込み、1つのセルに半角コロン(:)区切りで入っている
 * 複数の値を、1行につき1つの値になるように展開して、標準出力へTSVで出力する。
 *
 * 使い方:
 *   java -cp out Normalize < input.tsv > output.tsv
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
public class Normalize {

    /** 列の最大数。 */
    private static final int MAX_COLUMNS = 5;

    /** 1つのセルに含まれる値の最大数。 */
    private static final int MAX_VALUES_PER_CELL = 10;

    /** 1つのセルの最大文字数(区切り文字の半角コロンを含む)。 */
    private static final int MAX_CELL_LENGTH = 10000;

    /**
     * プログラムの入口。標準入力を第1正規化して標準出力へ書く。
     *
     * @param args コマンドライン引数(使用しない)
     */
    public static void main(String[] args) {
        // try-with-resources により、正常時もエラー時も出力が確実にフラッシュされる。
        try (BufferedReader reader = TsvUtil.openStdin();
             BufferedWriter writer = TsvUtil.openStdout()) {
            normalize(reader, writer);
        } catch (TsvFormatException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        } catch (IOException e) {
            System.err.println("I/O error: " + e.getMessage());
            System.exit(2);
        }
    }

    /**
     * TSVデータを1行ずつ読み、第1正規化した結果を書き出す。
     *
     * 行数に上限がないため、全体をメモリに読み込まず、1行読むごとに
     * その行の結果を出力する。(メモリの使用量が入力の行数に比例しない。)
     *
     * @param reader 入力のTSVデータ
     * @param writer 出力先
     * @throws TsvFormatException 入力が仕様の制限に違反している場合
     * @throws IOException        読み書きに失敗した場合
     */
    static void normalize(BufferedReader reader, BufferedWriter writer)
            throws TsvFormatException, IOException {
        // 1行目の列数。2行目以降がこれと同じ列数であることを確認するために覚えておく。
        // まだ1行も読んでいない間は -1 とする。
        int expectedColumns = -1;
        int lineNumber = 0;
        String line;

        // 入力の終わりまで、1行ずつ「検証 → 値の分割 → 展開して出力」を行う。
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            String[] cells = TsvUtil.splitColumns(line);

            if (expectedColumns == -1) {
                // 1行目: 列数が上限以内であることを確認し、基準の列数として覚える。
                if (cells.length > MAX_COLUMNS) {
                    throw new TsvFormatException(lineNumber,
                            "has " + cells.length + " columns (max " + MAX_COLUMNS + ")");
                }
                expectedColumns = cells.length;
            } else if (cells.length != expectedColumns) {
                // 2行目以降: 列数が1行目と違う場合はエラーとする。
                throw new TsvFormatException(lineNumber,
                        "has " + cells.length + " columns (expected " + expectedColumns + ")");
            }

            String[][] valuesPerColumn = splitCellsIntoValues(cells, lineNumber);
            String[] currentRow = new String[cells.length];
            writeAllCombinations(valuesPerColumn, 0, currentRow, writer);
        }
    }

    /**
     * 1行分の各セルを検証し、半角コロンで区切って値の配列にする。
     *
     * 例: セルが ["banana:cherry", "fruit"] の場合、
     *     [["banana", "cherry"], ["fruit"]] を返す。
     *
     * 空のセルは「空文字の値が1つ」として扱う。(課題の例の3行目に合わせた。)
     *
     * @param cells      1行分のセル
     * @param lineNumber 行の番号(エラーメッセージ用)
     * @return 列ごとの値の配列
     * @throws TsvFormatException セルが仕様の制限に違反している場合
     */
    private static String[][] splitCellsIntoValues(String[] cells, int lineNumber)
            throws TsvFormatException {
        String[][] valuesPerColumn = new String[cells.length][];

        // 列ごとに、セルを検証してから値に分割する。
        for (int column = 0; column < cells.length; column++) {
            TsvUtil.validateCell(cells[column], MAX_CELL_LENGTH, lineNumber);

            // -1 を指定して、"a:" のような末尾の空の値を捨てさせない。
            String[] values = cells[column].split(TsvUtil.VALUE_SEPARATOR, -1);

            // 1つのセルの値の数が上限を超えている場合はエラーとする。
            if (values.length > MAX_VALUES_PER_CELL) {
                throw new TsvFormatException(lineNumber,
                        "cell has " + values.length + " values (max "
                                + MAX_VALUES_PER_CELL + ")");
            }
            valuesPerColumn[column] = values;
        }
        return valuesPerColumn;
    }

    /**
     * 列ごとの値の全ての組み合わせを、1行ずつ出力する。
     *
     * 例: [["a", "b"], ["c", "d"]] の場合、次の4行を出力する。
     *     a c / a d / b c / b d
     *
     * 左の列から順に値を1つ選んで currentRow に入れ、次の列の処理を再帰で呼ぶ。
     * 全ての列の値が決まったら1行として出力する。
     * 再帰の深さは列数(最大5)までなので、スタックが不足する心配はない。
     *
     * @param valuesPerColumn 列ごとの値の配列
     * @param column          これから値を選ぶ列の番号(0始まり)
     * @param currentRow      選んだ値を入れておく作業用の配列(列数と同じ長さ)
     * @param writer          出力先
     * @throws IOException 書き込みに失敗した場合
     */
    private static void writeAllCombinations(String[][] valuesPerColumn, int column,
            String[] currentRow, BufferedWriter writer) throws IOException {
        // 全ての列の値が決まったので、1行として出力して戻る。
        if (column == valuesPerColumn.length) {
            writer.write(String.join(TsvUtil.COLUMN_SEPARATOR, currentRow));
            writer.write(TsvUtil.LINE_SEPARATOR);
            return;
        }

        // この列の値を1つずつ選び、それぞれについて残りの列の組み合わせを出力する。
        for (String value : valuesPerColumn[column]) {
            currentRow[column] = value;
            writeAllCombinations(valuesPerColumn, column + 1, currentRow, writer);
        }
    }
}
