package com.example.chattrigger;

public class TriggerRule {
    public boolean enabled = true;
    public String text = "";
    public double delaySeconds = 1.0;
    public int hotbarSlot = 1;           // 1〜9
    public String action = "RIGHT";      // "RIGHT" / "LEFT" / "KEY"

    public double holdSeconds = 0.0;     // 0以下=単発 / 0より大=長押し秒数
    public boolean restoreSlot = false;  // true=実行後に元のホットバーへ戻す

    // 旧互換用（表示フォールバック）
    public String keyName = "";

    // 自動認識したキーバインド情報
    public String keyInputType = "KEYSYM"; // "KEYSYM" / "MOUSE"
    public int keyCode = -1;               // GLFWキーコード または マウスボタン番号

    public transient long lastTriggeredMs = 0L;
}
