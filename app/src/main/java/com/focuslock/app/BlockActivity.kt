package com.focuslock.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import android.widget.LinearLayout
import android.view.Gravity
import android.graphics.Color

/** Full-screen "blocked" wall. No unlock button on purpose. */
class BlockActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0B132B"))
            setPadding(60, 60, 60, 60)
        }
        root.addView(TextView(this).apply {
            text = "🔒"
            textSize = 64f
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Blocked by FocusLock"
            setTextColor(Color.WHITE)
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 10)
        })
        root.addView(TextView(this).apply {
            text = "You set this. Go do the thing that matters."
            setTextColor(Color.parseColor("#9DB4D0"))
            textSize = 16f
            gravity = Gravity.CENTER
        })
        setContentView(root)
    }

    // Back button just goes home; it does not dismiss into the blocked app.
    override fun onBackPressed() {
        val home = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_HOME)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(home)
        finish()
    }
}
