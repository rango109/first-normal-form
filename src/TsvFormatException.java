/**
 * 入力されたTSVデータが仕様の制限に違反していることを表す例外。
 *
 * 入出力そのものの失敗(IOException)と区別するために専用の例外を用意している。
 * メッセージには、違反が見つかった行番号と理由を含める。
 */
public class TsvFormatException extends Exception {

    /** 例外クラスに付ける決まりのバージョン番号(コンパイル時の警告を避けるため)。 */
    private static final long serialVersionUID = 1L;

    /**
     * 例外を作成する。
     *
     * @param lineNumber 違反が見つかった行の番号(1始まり)
     * @param reason     違反の理由
     */
    public TsvFormatException(int lineNumber, String reason) {
        super("line " + lineNumber + ": " + reason);
    }
}
