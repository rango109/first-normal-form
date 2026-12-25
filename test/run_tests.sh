#!/bin/sh
# 2つのプログラムの動作を確認するスクリプト。
# 課題の入出力例、逆変換 → 第1正規化の往復、制限の境界値、エラー時の終了コードを
# 確認する。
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

# テストの入力と出力を置く作業用ディレクトリ。スクリプトの終了時に削除する。
WORK_DIR=$(mktemp -d) || exit 1
trap 'rm -rf "$WORK_DIR"' EXIT

# 課題1のプログラムを実行する。(標準入力と標準出力はそのまま渡す。)
normalize() {
    java -cp "$CLASSPATH_DIR" Normalize
}

# 課題2のプログラムを実行する。(標準入力と標準出力はそのまま渡す。)
denormalize() {
    java -cp "$CLASSPATH_DIR" Denormalize
}

# テストの結果を1行で表示し、失敗した場合はそのことを覚えておく。
#   $1 = テストの名前
#   $2 = 成功なら 0、失敗ならそれ以外
report() {
    if [ "$2" -eq 0 ]; then
        echo "OK   $1"
    else
        echo "FAIL $1"
        failed=1
    fi
}

# 実際の出力のファイルと期待する出力のファイルが、末尾の改行も含めて
# 完全に同じであることを確認する。
#   $1 = テストの名前
#   $2 = 実際の出力が入ったファイル
#   $3 = 期待する出力が入ったファイル
check_output() {
    cmp -s "$2" "$3"
    report "$1" $?
}

# プログラムの終了コードが期待どおりであることを確認する。
#   $1 = テストの名前
#   $2 = 期待する終了コード
#   $3 = 実際の終了コード
check_exit() {
    [ "$2" -eq "$3" ]
    report "$1 (exit $2)" $?
}

# 「同じキーの行」を指定した数だけ出力する。(1つのキーの値の数の境界値用)
#   $1 = 行数
same_key_lines() {
    awk -v n="$1" 'BEGIN { for (i = 1; i <= n; i++) printf "key\t%d\n", i }'
}

# 「全て違うキーの行」を指定した数だけ出力する。(行数の境界値用)
#   $1 = 行数
distinct_key_lines() {
    awk -v n="$1" 'BEGIN { for (i = 1; i <= n; i++) printf "key%d\tvalue\n", i }'
}

# コロン区切りの値を指定した数だけ持つ、1セルだけの行を出力する。
#   $1 = 値の数
values_in_one_cell() {
    awk -v n="$1" 'BEGIN { for (i = 1; i <= n; i++) printf "%s%d", (i > 1 ? ":" : ""), i; print "" }'
}

# ---- 課題の入出力例 ----

normalize < normalize_input.tsv > "$WORK_DIR/actual.tsv"
check_output "normalize: example" "$WORK_DIR/actual.tsv" normalize_expected.tsv

denormalize < denormalize_input.tsv > "$WORK_DIR/actual.tsv"
check_output "denormalize: example" "$WORK_DIR/actual.tsv" denormalize_expected.tsv

# 逆変換の出力を第1正規化に通すと、元の行が(キーの辞書順で)戻ること。
denormalize < denormalize_input.tsv | normalize > "$WORK_DIR/actual.tsv"
check_output "round trip" "$WORK_DIR/actual.tsv" roundtrip_expected.tsv

# ---- 課題1: 仕様の解釈 ----

# 複数の値を持つセルが2つある行は、全ての組み合わせを出力すること。
printf 'a:b\tc:d\n' | normalize > "$WORK_DIR/actual.tsv"
printf 'a\tc\na\td\nb\tc\nb\td\n' > "$WORK_DIR/expected.tsv"
check_output "normalize: all combinations" "$WORK_DIR/actual.tsv" "$WORK_DIR/expected.tsv"

# 改行が CRLF の入力を受け付け、LF で出力すること。
printf 'a:b\tc\r\n' | normalize > "$WORK_DIR/actual.tsv"
printf 'a\tc\nb\tc\n' > "$WORK_DIR/expected.tsv"
check_output "normalize: CRLF input" "$WORK_DIR/actual.tsv" "$WORK_DIR/expected.tsv"

# ---- 課題1: 制限の境界値とエラー ----

values_in_one_cell 10 | normalize > /dev/null 2>&1
check_exit "normalize: 10 values in a cell" 0 $?

values_in_one_cell 11 | normalize > /dev/null 2>&1
check_exit "normalize: 11 values in a cell" 1 $?

printf 'a\tb\tc\td\te\n' | normalize > /dev/null 2>&1
check_exit "normalize: 5 columns" 0 $?

printf 'a\tb\tc\td\te\tf\n' | normalize > /dev/null 2>&1
check_exit "normalize: 6 columns" 1 $?

printf 'a\tb\nc\n' | normalize > /dev/null 2>&1
check_exit "normalize: column count mismatch" 1 $?

printf 'caf\351\tb\n' | normalize > /dev/null 2>&1
check_exit "normalize: non-ASCII character" 1 $?

# ---- 課題2: 制限の境界値とエラー ----

same_key_lines 10 | denormalize > /dev/null 2>&1
check_exit "denormalize: 10 values for a key" 0 $?

same_key_lines 11 | denormalize > /dev/null 2>&1
check_exit "denormalize: 11 values for a key" 1 $?

distinct_key_lines 1000 | denormalize > /dev/null 2>&1
check_exit "denormalize: 1000 lines" 0 $?

distinct_key_lines 1001 | denormalize > /dev/null 2>&1
check_exit "denormalize: 1001 lines" 1 $?

printf 'key\t10:30\n' | denormalize > /dev/null 2>&1
check_exit "denormalize: colon in a value" 1 $?

printf 'a\tb\tc\n' | denormalize > /dev/null 2>&1
check_exit "denormalize: 3 columns" 1 $?

printf 'key\tvalue\n\n' | denormalize > /dev/null 2>&1
check_exit "denormalize: trailing blank line" 1 $?

# ---- 出力の失敗 ----

# 書き込みが必ず失敗する出力先(/dev/full)を使い、失敗が終了コード2になること。
# /dev/full は Linux にしかないため、ない環境ではこのテストを飛ばす。
if [ -e /dev/full ]; then
    normalize < normalize_input.tsv > /dev/full 2> /dev/null
    check_exit "normalize: write failure" 2 $?

    denormalize < denormalize_input.tsv > /dev/full 2> /dev/null
    check_exit "denormalize: write failure" 2 $?
else
    echo "SKIP write failure (no /dev/full on this OS)"
fi

exit $failed
