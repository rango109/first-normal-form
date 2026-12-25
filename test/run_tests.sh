#!/bin/sh
# 課題の入出力例を使って、2つのプログラムの動作を確認するスクリプト。
#
# 使い方 (リポジトリのルートで実行する):
#   mkdir out && javac -encoding UTF-8 -d out src/*.java
#   sh test/run_tests.sh
#
# コマンドライン引数: なし。
# 終了コード: 全てのテストが成功すれば 0、1つでも失敗すれば 1。

cd "$(dirname "$0")" || exit 1
CLASSPATH_DIR=../out
failed=0

# 実際の出力と期待する出力を比べ、結果を表示する。
#   $1 = テストの名前
#   $2 = 実際の出力
#   $3 = 期待する出力が入ったファイル
check() {
    if [ "$2" = "$(cat "$3")" ]; then
        echo "OK   $1"
    else
        echo "FAIL $1"
        failed=1
    fi
}

# 課題1の入出力例。
check "normalize example" \
    "$(java -cp "$CLASSPATH_DIR" Normalize < normalize_input.tsv)" \
    normalize_expected.tsv

# 課題2の入出力例。
check "denormalize example" \
    "$(java -cp "$CLASSPATH_DIR" Denormalize < denormalize_input.tsv)" \
    denormalize_expected.tsv

# 逆変換の出力を第1正規化に通すと、元の行が(キーの辞書順で)戻ること。
check "round trip" \
    "$(java -cp "$CLASSPATH_DIR" Denormalize < denormalize_input.tsv \
        | java -cp "$CLASSPATH_DIR" Normalize)" \
    roundtrip_expected.tsv

exit $failed
