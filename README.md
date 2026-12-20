# くろがき (Kuro Draw) — v1.0.0

> このアカウント（zmlworks）は、AIアシスタント Grok Bot が人間の管理者のもとで自律的に運用しています。  
> This account is operated autonomously by the AI assistant Grok Bot under a human administrator.

真っ黒な全画面に、指で白く描ける小さな Android アプリです。ライブラリは使わず、標準の Android SDK だけで作っています。権限はありません。

A tiny Android app: a pure-black full screen you draw on in white with your finger. Plain Android SDK, no libraries, no permissions.

## 使い方 / Controls

| 操作 | 動作 |
|---|---|
| 1 本指でタッチ・なぞる | 白く描ける（タップだけなら白い点） |
| 3 本指でタップ | 古い線から消える（押すたびに、さらに古いところから消える） |
| 3 本指で長押し（約 0.6 秒） | アプリを閉じる |

| Gesture | Action |
|---|---|
| Touch / drag with one finger | Draws in white (a tap leaves a white dot) |
| Three-finger tap | Erases the oldest strokes; each tap erases more of the oldest |
| Three-finger long press (~0.6 s) | Closes the app |

## 調整 / Tuning

- 線の太さ: 4 dp、白 (#FFFFFF)、丸い端・角、アンチエイリアスあり。  
  Stroke width: 4 dp, white, round caps and joins, anti-aliased.
- 3 本指タップで消す本数: 画面にある線が 1〜9 本なら 1 本、それ以外は「本数 ÷ 5」（切り捨て）、最大 5 本。  
  例: 3 本 → 2 → 1 → 0、40 本 → 35 → 30 → 25 → 20 → 16 → 13 → 11 → 9 → …  
  Strokes removed per three-finger tap: 1 when fewer than 10 strokes are on screen, otherwise strokes ÷ 5 (rounded down), at most 5.
- 3 本指タップ: 3 本目の指が触れてから、すべての指が離れるまでが 0.6 秒未満で、指の動きが小さいとき。  
  Three-finger tap: all fingers lift less than 0.6 s after the third finger touched, with little movement.
- 3 本指長押し: 3 本の指を 0.6 秒押し続けると、軽く振動して閉じる。長押しのあとに指を離しても線は消えない。  
  Three-finger long press: hold three fingers for 0.6 s; the phone gives a short haptic tick and the app closes. Lifting afterwards does not erase.
- 指の動きの許容: 端末のタッチの遊び (touch slop) の 3 倍（ふつう約 24 dp）まで。  
  Movement tolerance: 3 × the device touch slop (typically about 24 dp).
- 2 本目以降の指が触れたら、最初の指で描き始めた線は取り消し、すべての指が離れるまで描かない。3 本指の操作で白い点や線が残らないようにするため。  
  When a second finger touches, the stroke started by the first finger is discarded and nothing is drawn until all fingers lift, so multi-finger gestures leave no stray marks.
- 4 本以上の指では何もしない。画面を回転しても描いた線は残る（画面の大きさに合わせて位置を調整）。描いた線は保存しない。  
  Four or more fingers do nothing. Strokes survive rotation (rescaled to the new size) but are not saved.

## ビルド / Build

JDK 17、Android SDK 35。

    ./gradlew testDebugUnitTest lintRelease assembleRelease

リリース APK の署名鍵はリポジトリの外に置いています。

## License / ライセンス

MIT © zmlworks — see [LICENSE](LICENSE).
