package com.shimaniwa.game

import android.app.Activity
import android.os.Bundle

class MainActivity : Activity() {
    private lateinit var island: IslandView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        island = IslandView(this)
        setContentView(island)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!island.back()) super.onBackPressed()
    }
}
