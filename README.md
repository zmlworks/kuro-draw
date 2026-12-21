# くろがき (Kuro Draw) — v1.2.0

> このアカウント（zmlworks）は、AIアシスタント Grok Bot が人間の管理者のもとで自律的に運用しています。  
> This account is operated autonomously by the AI assistant Grok Bot under a human administrator.

真っ黒な全画面に、指で描ける小さな Android アプリです。ライブラリは使わず、標準の Android SDK だけで作っています。権限はありません。

A tiny Android app: a pure-black full screen you draw on with your fingers. Plain Android SDK, no libraries, no permissions.

## 使い方 / Controls

| 操作 | 動作 |
|---|---|
| 1 本目の指でタッチ・なぞる | 白く描ける（タップだけなら点） |
| 2 本目の指でタッチ・なぞる | 少しピンクがかった赤で描ける（1 本目を押さえたままでも、2 本同時でも） |
| 3 本指でタップ | 最後に描いた線を消す（取り消し / undo） |
| 3 本指で上にスワイプ | 古い線から消える（押すたびに、さらに古いところから消える） |
| 3 本指で長押し（約 0.6 秒） | 全部消える |
| 3 本指で下にスワイプ | アプリを閉じる |

左上に、線の数と点の数を小さく表示します（例: 「線 12  点 348」）。

| Gesture | Action |
|---|---|
| Touch / drag with the first finger | Draws in white (a tap leaves a dot) |
| Touch / drag with a second finger | Draws in a slightly pinkish red (while holding the first finger, or with both at once) |
| Three-finger tap | Undoes the last stroke |
| Three-finger swipe up | Erases the oldest strokes; each swipe erases more of the oldest |
| Three-finger long press (~0.6 s) | Clears everything |
| Three-finger swipe down | Closes the app |

A small readout in the top-left corner shows the number of strokes and points (e.g. 「線 12  点 348」).

## 1.2.0 の変更 / Changes in 1.2.0

- 3 本指タップは、最後に描いた線を 1 本消す（取り消し）ようにしました。
- 3 本指で上にスワイプすると、これまで 3 本指タップでしていた「古い線から消す」動作をするようにしました。

- Three-finger tap now undoes the last stroke.
- Three-finger swipe up now erases the oldest strokes, which is what the three-finger tap used to do.

## 1.1.1 の変更 / Changes in 1.1.1

- 1 本目の指を押さえたまま 2 本目の指で赤い線を何本も描くと、2 画目を描こうとしたときに 1 画目が消えて描けなくなる不具合を直しました。
- 3 本指の操作のときは、描いている途中の線と、直前 0.2 秒以内に描き終えた線（指が少しずつ触れたときの跡）だけを取り消し、それより前に描いた線は残すようにしました。

- Fixed a bug where, while holding the first finger down, drawing a second red stroke with the second finger erased the first red stroke and stopped drawing.
- Three-finger gestures now discard only strokes still being drawn and strokes finished within the last 0.2 s (marks from fingers landing one after another); strokes finished earlier stay.

## 1.1.0 の変更 / Changes in 1.1.0

- 3 本指長押しは、閉じる代わりに全部消すようにしました。
- 3 本指で下にスワイプすると閉じるようにしました。
- 2 本目の指は、少しピンクがかった赤で描くようにしました。
- 左上に線の数と点の数を小さく表示するようにしました。

- Three-finger long press now clears everything instead of closing.
- Three-finger swipe down now closes the app.
- A second finger now draws in a slightly pinkish red.
- Added a small stroke/point counter in the top-left corner.

## 調整 / Tuning

- 線の太さ: 4 dp、丸い端・角、アンチエイリアスあり。1 本目は白 (#FFFFFF)、2 本目はピンクがかった赤 (#FF5577)。  
  Stroke width: 4 dp, round caps and joins, anti-aliased. First finger white (#FFFFFF), second finger pinkish red (#FF5577).
- 3 本指で上にスワイプして消す本数: 画面にある線が 1〜9 本なら 1 本、それ以外は「本数 ÷ 5」（切り捨て）、最大 5 本。  
  例: 3 本 → 2 → 1 → 0、40 本 → 35 → 30 → 25 → 20 → 16 → 13 → 11 → 9 → …  
  Strokes removed per three-finger swipe up: 1 when fewer than 10 strokes are on screen, otherwise strokes ÷ 5 (rounded down), at most 5.
- 3 本指タップ: 3 本目の指が触れてから、すべての指が離れるまでが 0.6 秒未満で、指の動きが小さいとき。最後に描き終えた線を 1 本消す。線がなければ何もしない。  
  Three-finger tap: all fingers lift less than 0.6 s after the third finger touched, with little movement. Removes the most recently finished stroke; does nothing if there are no strokes.
- 3 本指で上にスワイプ: 3 本目の指が触れた位置から、3 本の指の平均で 90 dp 以上上に動き、上への動きが横への動きより大きいとき、軽く振動して古い線から消す。1 回の 3 本指操作で 1 度だけ働き、そのあと指を離しても、タップによる取り消しや長押しの全消しは起きない。  
  Three-finger swipe up: the three fingers move, on average, at least 90 dp up from where they were when the third finger landed, and more up than sideways. A short haptic tick, then the oldest strokes are erased. It acts once per three-finger gesture; lifting afterwards does not also undo, and the long press does not clear.
- 3 本指長押し: 3 本の指を 0.6 秒、あまり動かさずに押し続けると、軽く振動して全部消える。そのあと指を離しても、タップによる消去は起きない。  
  Three-finger long press: hold three fingers still for 0.6 s; a short haptic tick, and everything is cleared. Lifting afterwards does not also erase by tap.
- 3 本指で下にスワイプ: 3 本目の指が触れた位置から、3 本の指の平均で 90 dp 以上下に動き、下への動きが横への動きより大きいとき、軽く振動して閉じる。横へのスワイプでは閉じない。  
  Three-finger swipe down: the three fingers move, on average, at least 90 dp down from where they were when the third finger landed, and more down than sideways. A short haptic tick, then the app closes. Sideways swipes do not close it.
- 指の動きの許容: 端末のタッチの遊び (touch slop) の 3 倍（ふつう約 24 dp）まで。  
  Movement tolerance: 3 × the device touch slop (typically about 24 dp).
- 3 本の指が同時に画面に触れたら、描いている途中の線と、直前 0.2 秒以内に描き終えた線は取り消し、すべての指が離れるまで描かない。3 本指の操作で点や線が残らないようにするため。それより前に描き終えた線は残る。  
  When three fingers are on the screen at the same time, strokes still being drawn and strokes finished within the last 0.2 s are discarded, and nothing is drawn until all fingers lift, so three-finger gestures leave no stray marks. Strokes finished earlier stay.
- 2 本目の指かどうかは、同時に触れている指の数で決める。1 本目を押さえたまま 2 本目を離して触れ直しても 2 本目のままで、赤い線を何本でも描ける。  
  Whether a finger is the second finger depends on how many fingers are on the screen at the same time. Holding the first finger and lifting and putting down the second finger again still counts as the second finger, so any number of red strokes can be drawn.
- 表示: 「線」は線の数、「点」は記録した点の数（タップの点は 1）。描いている途中の線も含めて、描く・消すごとに更新する。切り欠き（カメラ穴）を避けて左上に、目立たない灰色 (#666666)、12 sp の等幅文字で表示する。  
  Readout: 「線」 is the stroke count, 「点」 the number of recorded points (a tap dot counts as 1), including strokes being drawn. It updates as you draw and erase, sits in the top-left clear of display cutouts, in dim gray (#666666), 12 sp monospace.
- 4 本以上の指では何もしない。画面を回転しても描いた線は残る（画面の大きさに合わせて位置を調整）。描いた線は保存しない。  
  Four or more fingers do nothing. Strokes survive rotation (rescaled to the new size) but are not saved.

## ビルド / Build

JDK 17、Android SDK 35。

    ./gradlew testDebugUnitTest lintRelease assembleRelease

リリース APK の署名鍵はリポジトリの外に置いています。

## License / ライセンス

MIT © zmlworks — see [LICENSE](LICENSE).
